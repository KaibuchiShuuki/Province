package com.mcprovince.client.render;

import com.mcprovince.core.VectorShape;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

/** Render-thread cache. The source geometry, hit tests and export data never get simplified. */
final class RenderPaths {
    private static final int GROUP = 32;
    private static final WeakHashMap<VectorShape, RenderPaths> CACHE = new WeakHashMap<>();
    private final long revision;
    private final int grid;
    private final List<double[]> path;
    private final double[] boxes;

    static List<double[]> visible(VectorShape shape, ProvinceRenderer.Projection projection, int grid,
                                  double x0, double y0, double x1, double y1, boolean fill) {
        List<double[]> raw = shape.segments();
        if (raw.size() < 128) return raw;
        RenderPaths cached = CACHE.get(shape);
        if (cached == null || cached.revision != shape.revision() || cached.grid != grid) {
            cached = new RenderPaths(raw, shape.revision(), grid);
            CACHE.put(shape, cached);
        }
        // For parity filling keep BOTH offscreen edges that cross a visible scanline.
        // A rotated projection needs the entire strip, not the inverse of a finite viewport.
        if (!(projection instanceof XaeroMapProjection)) return cached.path;
        double minX = fill ? Double.NEGATIVE_INFINITY : projection.worldX(x0 - 2, y0);
        double maxX = fill ? Double.POSITIVE_INFINITY : projection.worldX(x1 + 2, y0);
        double minZ = projection.worldZ(x0, y0 - 2);
        double maxZ = projection.worldZ(x0, y1 + 2);
        return cached.query(minX, minZ, maxX, maxZ);
    }

    private RenderPaths(List<double[]> source, long revision, int grid) {
        this.revision = revision;
        this.grid = grid;
        if (grid == 1) path = source;
        else {
            path = new ArrayList<>();
            for (double[] s : source) {
                double a = Math.round(s[0] / grid) * (double) grid;
                double b = Math.round(s[1] / grid) * (double) grid;
                double c = Math.round(s[2] / grid) * (double) grid;
                double d = Math.round(s[3] / grid) * (double) grid;
                if (a != c || b != d) path.add(new double[] {a,b,c,d});
            }
        }
        boxes = new double[((path.size() + GROUP - 1) / GROUP) * 4];
        for (int i = 0; i < path.size(); i++) {
            int k = (i / GROUP) * 4;
            double[] s = path.get(i);
            if (i % GROUP == 0) {
                boxes[k] = boxes[k+2] = s[0];
                boxes[k+1] = boxes[k+3] = s[1];
            }
            boxes[k] = Math.min(boxes[k], Math.min(s[0], s[2]));
            boxes[k+1] = Math.min(boxes[k+1], Math.min(s[1], s[3]));
            boxes[k+2] = Math.max(boxes[k+2], Math.max(s[0], s[2]));
            boxes[k+3] = Math.max(boxes[k+3], Math.max(s[1], s[3]));
        }
    }

    private List<double[]> query(double minX, double minZ, double maxX, double maxZ) {
        ArrayList<double[]> result = null;
        int start = 0;
        for (int k = 0; k < boxes.length; k += 4) {
            if (boxes[k] <= maxX && boxes[k+1] <= maxZ && boxes[k+2] >= minX && boxes[k+3] >= minZ) continue;
            if (result == null) result = new ArrayList<>();
            int end = (k / 4) * GROUP;
            for (int i = start; i < end; i++) result.add(path.get(i));
            start = end + GROUP;
        }
        if (result == null) return path;
        for (int i = start; i < path.size(); i++) result.add(path.get(i));
        return result;
    }
}
