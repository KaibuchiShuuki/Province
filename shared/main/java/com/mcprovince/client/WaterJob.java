package com.mcprovince.client;

import com.mcprovince.core.*;
import com.mcprovince.data.ProvinceNbt;
import com.mcprovince.edit.EditSession;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** All Minecraft/Xaero reads stay on the client thread. Only detached geometry enters the worker. */
public final class WaterJob {
    interface MapSource {
        boolean ready(int rx, int rz);
        boolean read(int cx, int cz, byte[] pixels);
    }

    private final ProvinceStore original, copy;
    private final Object world;
    private final int id;
    public final int threshold;
    private final EditSession session;
    private final int editingId;
    private final long editRevision;
    private final byte[] pixels = new byte[256];
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private MapSource source;
    private List<WaterScan.Tile> tiles;
    private int index, chunk;
    private boolean ready;
    private CompletableFuture<List<WaterScan.Tile>> planning;
    private CompletableFuture<Prepared> computing;
    private volatile boolean cancelled;
    private volatile int progress;
    private long unknown;
    private Prepared result;
    private String error;

    private record Prepared(WaterScan.Result water, CompoundTag before, CompoundTag after, EditSession editor) {}

    public WaterJob(int id) {
        this.id = id;
        this.threshold = ProvinceSettings.get().waterThreshold;
        this.original = ProvinceEditor.store();
        this.world = Minecraft.getInstance().level;
        this.session = ProvinceEditor.session();
        this.editingId = session == null ? Province.NO_PARENT : session.targetId();
        this.editRevision = session == null ? 0 : session.working().revision();
        if (session != null && session.hasPendingEdits()) {
            copy = null;
            error = "province.water.pending";
            return;
        }
        copy = original.detached();
        if (world == null || copy.byId(id) == null || copy.byId(id).shape().isEmpty()) {
            error = "province.water.empty";
            return;
        }
        try { source = XaeroWater.open(); } catch (LinkageError | RuntimeException optional) { source = null; }
        planning = CompletableFuture.supplyAsync(() -> WaterScan.plan(copy.byId(id).shape(), () -> cancelled));
    }

    public int progress() { return progress; }
    public boolean done() { return result != null || error != null; }
    public boolean canApply() { return result != null && result.water.area() > 0 && !cancelled; }
    public long unknown() { return unknown; }
    public String status() {
        if (error != null) return Lang.t(error);
        if (result != null) return Lang.t("province.water.result", result.water.lakes(), result.water.area());
        return Lang.t(progress >= 80 ? "province.water.join" : "province.water.scan", progress);
    }

    public void cancel() {
        cancelled = true;
        if (planning != null) planning.cancel(false);
        if (computing != null) computing.cancel(false);
    }

    private boolean current() {
        return !cancelled && world == Minecraft.getInstance().level && original == ProvinceEditor.store()
                && original.byId(id) != null && ProvinceEditor.session() == session
                && (session == null || session.working().revision() == editRevision);
    }

    public void advance() {
        if (cancelled || done()) return;
        try {
            if (!current()) throw new IllegalStateException("stale scan");
            if (computing != null) {
                if (computing.isDone()) {
                    result = computing.join();
                    progress = 100;
                    tiles = null;
                }
                return;
            }
            if (tiles == null) {
                if (!planning.isDone()) return;
                tiles = planning.join();
                planning = null;
            }
            // Limit work per rendered frame, including when the integrated server is paused.
            long start = System.nanoTime();
            while (index < tiles.size()) {
                WaterScan.Tile tile = tiles.get(index);
                if (!ready && source != null) {
                    try { ready = source.ready(tile.x >> 9, tile.z >> 9); }
                    catch (LinkageError unavailable) { source = null; ready = true; }
                    if (!ready) return;
                }
                readChunk(tile, chunk & 31, chunk >> 5);
                if (++chunk == 1024) { chunk = 0; index++; ready = false; }
                progress = (int) (80L * (index * 1024L + chunk) / (tiles.size() * 1024L));
                if (System.nanoTime() - start > 2_000_000L) return;
            }
            progress = 80;
            computing = CompletableFuture.supplyAsync(this::prepare);
        } catch (RuntimeException | LinkageError failed) {
            error = "province.water.failed";
            cancel();
        }
    }

    static boolean water(BlockState s) {
        var b = s.getBlock();
        return b == Blocks.WATER || b == Blocks.BUBBLE_COLUMN || b == Blocks.KELP || b == Blocks.KELP_PLANT
                || b == Blocks.SEAGRASS || b == Blocks.TALL_SEAGRASS;
    }

    private void readChunk(WaterScan.Tile tile, int u, int v) {
        int start = v * 16 * 512 + u * 16;
        boolean wanted = false;
        for (int row = start; row < start + 16 * 512; row += 512) {
            int bit = tile.mask.nextSetBit(row);
            if (bit >= row && bit < row + 16) { wanted = true; break; }
        }
        if (!wanted) return;
        int cx = (tile.x >> 4) + u, cz = (tile.z >> 4) + v;
        Arrays.fill(pixels, (byte) 0);
        var level = Minecraft.getInstance().level;
        var loaded = level.getChunkSource().getChunkNow(cx, cz);
        if (loaded != null) {
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                if (!tile.mask.get(start + z*512 + x)) continue;
                int y = loaded.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                var state = loaded.getBlockState(pos.set(cx*16+x, y, cz*16+z));
                pixels[z*16+x] = (byte) (water(state) ? 2 : 1);
            }
        } else if (source != null) {
            try { source.read(cx, cz, pixels); }
            catch (LinkageError | RuntimeException stale) { Arrays.fill(pixels, (byte) 0); }
        }
        for (int z = 0; z < 16; z++) {
            int row = start + z * 512;
            for (int x = 0; x < 16; x++) {
                if (!tile.mask.get(row + x)) continue;
                byte sample = pixels[z * 16 + x];
                if (sample == 0) unknown++;
                if (sample != 2) tile.mask.clear(row + x);
            }
        }
    }

    private Prepared prepare() {
        WaterScan.Result water = WaterScan.resolve(tiles, threshold, () -> cancelled, p -> progress = p);
        if (water.area() == 0) return new Prepared(water, null, null, null);
        if (cancelled) throw new java.util.concurrent.CancellationException();
        CompoundTag before = ProvinceNbt.write(copy);
        progress = 95;
        double[] delta = copy.applyDelta(copy.byId(id), null, water.cut());
        if (Math.round(delta[1]) != water.area()) throw new IllegalStateException("inconsistent mask");
        progress = 98;
        EditSession fresh = null;
        if (editingId != Province.NO_PARENT) {
            fresh = new EditSession(copy);
            fresh.beginEdit(editingId);
        }
        return new Prepared(water, before, ProvinceNbt.write(copy), fresh);
    }

    public boolean apply() {
        if (!canApply() || !current() || !copy.basedOn(original)) return false;
        ProvinceEditor.acceptWater(copy, result.before, result.after, result.editor, id);
        cancelled = true;
        return true;
    }
}
