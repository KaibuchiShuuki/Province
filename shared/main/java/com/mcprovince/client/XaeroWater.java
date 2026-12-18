package com.mcprovince.client;

import xaero.map.WorldMapSession;
import xaero.map.MapProcessor;
import xaero.map.region.MapBlock;
import xaero.map.region.MapRegion;
import xaero.map.region.MapTile;
import xaero.map.region.Overlay;

/** Keep optional Xaero classes outside WaterJob so the standalone canvas still works. */
final class XaeroWater implements WaterJob.MapSource {
    private static final int SURFACE = Integer.MAX_VALUE;
    private final MapProcessor processor;
    private final Object dimension;
    private MapRegion pending;
    private long requested;

    static WaterJob.MapSource open() {
        WorldMapSession s = WorldMapSession.getCurrentSession();
        if (s == null || !s.isUsable() || s.getMapProcessor() == null) return null;
        MapProcessor p = s.getMapProcessor();
        if (p.getMapWorld() == null || p.getMapWorld().getCurrentDimension() == null) return null;
        return new XaeroWater(p);
    }

    private XaeroWater(MapProcessor p) {
        processor = p;
        dimension = p.getMapWorld().getCurrentDimension();
    }

    @Override public boolean ready(int rx, int rz) {
        if (processor.getMapWorld().getCurrentDimension() != dimension) throw new IllegalStateException("dimension");
        MapRegion region = processor.getLeafMapRegion(SURFACE, rx, rz, false);
        if (region == null && processor.regionDetectionExists(SURFACE, rx, rz))
            region = processor.getLeafMapRegion(SURFACE, rx, rz, true);
        if (region == null || region.isLoaded()) return true;
        if (region != pending) {
            pending = region;
            requested = System.nanoTime();
            processor.getMapSaveLoad().requestLoad(region, "Province water");
        }
        return System.nanoTime() - requested > 3_000_000_000L;
    }

    @Override public boolean read(int cx, int cz, byte[] pixels) {
        MapTile tile = processor.getMapTile(SURFACE, cx, cz);
        if (tile == null || !tile.isLoaded()) return false;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            MapBlock block = tile.getBlock(x, z);
            if (block == null || block.getState() == null) continue;
            boolean wet = WaterJob.water(block.getState());
            var layers = block.getOverlays();
            if (layers != null) for (int j = 0; j < layers.size(); j++) {
                Overlay layer = layers.get(j);
                if (layer != null && layer.isWater()) { wet = true; break; }
            }
            pixels[z * 16 + x] = (byte) (wet ? 2 : 1);
        }
        return true;
    }
}
