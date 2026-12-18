package com.mcprovince.core;

import java.awt.geom.Path2D;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Input is a block-aligned region. Unknown columns are excluded, never inferred from neighbours. */
public final class WaterScan {
    private WaterScan() {}

    // Bit masks use 1 bit per eligible block and are overwritten with the water result in place.
    public static final class Tile {
        public final int x, z;
        public final BitSet mask = new BitSet(512 * 512);
        private Tile(int x, int z) { this.x = x; this.z = z; }
    }

    private record Event(int x, int delta) {}
    private static void check(BooleanSupplier cancelled) {
        if (cancelled.getAsBoolean()) throw new java.util.concurrent.CancellationException();
    }

    /** Sweep vertical edges. Empty space between far-apart islands costs no tiles. */
    public static List<Tile> plan(VectorShape shape, BooleanSupplier cancelled) {
        TreeMap<Integer, List<Event>> events = new TreeMap<>();
        for (double[] edge : shape.segments()) {
            if (edge[1] == edge[3]) continue;
            if (edge[0] != edge[2]) throw new IllegalArgumentException("expected grid contour");
            int a = (int) Math.min(edge[1], edge[3]), b = (int) Math.max(edge[1], edge[3]);
            events.computeIfAbsent(a, k -> new ArrayList<>()).add(new Event((int) edge[0], 1));
            events.computeIfAbsent(b, k -> new ArrayList<>()).add(new Event((int) edge[0], -1));
        }
        TreeMap<Long, Tile> tiles = new TreeMap<>();
        TreeSet<Integer> active = new TreeSet<>();
        int last = 0;
        long memory = Runtime.getRuntime().maxMemory() / 8;
        for (var row : events.entrySet()) {
            check(cancelled);
            Iterator<Integer> xs = active.iterator();
            while (xs.hasNext()) {
                int start = xs.next(), end = xs.next();
                for (int z = last; z < row.getKey();) {
                    int bottom = Math.min(row.getKey(), (z & ~511) + 512);
                    for (int x = start; x < end;) {
                        check(cancelled);
                        int left = x & ~511, top = z & ~511;
                        int right = Math.min(end, left + 512);
                        long key = ((long) top << 32) | ((left ^ Integer.MIN_VALUE) & 0xffffffffL);
                        Tile tile = tiles.computeIfAbsent(key, k -> new Tile(left, top));
                        if (tiles.size() * 32768L > memory) throw new IllegalStateException("water mask budget");
                        for (int y = z; y < bottom; y++) {
                            int base = (y - top) * 512 - left;
                            tile.mask.set(base + x, base + right);
                        }
                        x = right;
                    }
                    z = bottom;
                }
            }
            for (Event e : row.getValue()) if (e.delta < 0) active.remove(e.x);
            for (Event e : row.getValue()) if (e.delta > 0) active.add(e.x);
            last = row.getKey();
        }
        return new ArrayList<>(tiles.values());
    }

    private static final class Run {
        final int x, z;
        int end, bottom;
        long count;
        Run parent = this;
        Run(int x, int z, int end) {
            this.x = x; this.z = z; this.end = end; bottom = z+1; count = end-x;
        }
        Run root() {
            Run r = this;
            while (r != r.parent) {
                r.parent = r.parent.parent;
                r = r.parent;
            }
            return r;
        }
        void join(Run other) {
            Run a = root(), b = other.root();
            if (a == b) return;
            if (a.count < b.count) { Run temp = a; a = b; b = temp; }
            b.parent = a;
            a.count += b.count;
        }
    }

    public record Result(VectorShape cut, int lakes, long area) {}

    /** Union runs sharing an edge. Diagonal contact alone does not join two bodies of water. */
    public static Result resolve(List<Tile> tiles, int threshold, BooleanSupplier cancelled, IntConsumer progress) {
        List<Run> all = new ArrayList<>(), prev = new ArrayList<>(), next = new ArrayList<>();
        int previousZ = Integer.MIN_VALUE;
        long maxRuns = Runtime.getRuntime().maxMemory() / 512;
        for (int i = 0; i < tiles.size();) {
            int top = tiles.get(i).z, limit = i+1;
            while (limit < tiles.size() && tiles.get(limit).z == top) limit++;
            for (int dz = 0; dz < 512; dz++) {
                check(cancelled);
                int z = top + dz;
                if (z != previousZ+1) prev.clear();
                previousZ = z;
                int offset = dz * 512;
                next.clear();
                Run tail = null;
                for (int t = i; t < limit; t++) {
                    Tile tile = tiles.get(t);
                    for (int bit = tile.mask.nextSetBit(offset); bit >= 0 && bit < offset + 512;) {
                        int end = Math.min(offset + 512, tile.mask.nextClearBit(bit));
                        int x = tile.x + bit - offset, right = tile.x + end - offset;
                        if (tail != null && tail.end == x) {
                            tail.count += right - x;
                            tail.end = right;
                        } else {
                            tail = new Run(x, z, right);
                            next.add(tail);
                        }
                        bit = tile.mask.nextSetBit(end);
                    }
                }
                int p = 0;
                for (int k = 0; k < next.size(); k++) {
                    Run r = next.get(k);
                    while (p < prev.size() && prev.get(p).end <= r.x) p++;
                    if (p < prev.size() && prev.get(p).x == r.x && prev.get(p).end == r.end) {
                        Run above = prev.get(p);
                        above.bottom++;
                        above.root().count += r.count;
                        next.set(k, above);
                    } else {
                        for (int j = p; j < prev.size() && prev.get(j).x < r.end; j++) r.join(prev.get(j));
                        all.add(r);
                        if (all.size() > maxRuns) throw new IllegalStateException("water run budget");
                    }
                }
                List<Run> swap = prev; prev = next; next = swap;
            }
            i = limit;
            progress.accept(80 + 10 * i / tiles.size());
        }
        Path2D.Double path = new Path2D.Double(Path2D.WIND_NON_ZERO);
        long area = 0;
        int lakes = 0;
        for (Run r : all) {
            check(cancelled);
            Run component = r.root();
            if (component.count <= threshold) continue;
            if (component == r) { lakes++; area += component.count; }
            path.moveTo(r.x, r.z);
            path.lineTo(r.end, r.z);
            path.lineTo(r.end, r.bottom);
            path.lineTo(r.x, r.bottom);
            path.closePath();
        }
        progress.accept(92);
        return new Result(VectorShape.of(path), lakes, area);
    }
}
