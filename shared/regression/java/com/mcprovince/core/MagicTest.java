package com.mcprovince.core;

import com.mcprovince.edit.EditSession;
import com.mcprovince.edit.EditTool;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/** Regression tests drive the same brush, release and wand path as the editor, without saving. */
public final class MagicTest {
    private static void check(boolean value, String why) {
        if (!value) throw new AssertionError(why);
    }

    private static Province add(ProvinceStore store, int parent, VectorShape shape) {
        return store.create(parent, shape, "区划", "Region", "province", 0x993311);
    }

    private static EditSession edit(ProvinceStore store, Province target) {
        EditSession e = new EditSession(store);
        check(e.beginEdit(target.id()), "beginEdit");
        e.setBrushWidth(1);
        return e;
    }

    private static void brush(EditSession e, int... xy) {
        e.setTool(EditTool.SELECT_BRUSH);
        e.onPress(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) e.onDrag(xy[i], xy[i + 1]);
        e.onRelease();
        e.setTool(EditTool.MAGIC);
    }

    // 7,501 edges, with the shared side well past the old per-outline cutoff.
    private static VectorShape coast() {
        Path2D.Double path = new Path2D.Double();
        for (int i = 0; i < 2500; i++) {
            path.append(new Rectangle2D.Double(-100 - i % 2, i, 100 + i % 2, 1), false);
        }
        return VectorShape.of(path);
    }

    private static void beside(boolean parent, boolean self, int gap, int width) {
        ProvinceStore store = new ProvinceStore();
        int p = parent ? add(store, Province.NO_PARENT, VectorShape.ofRect(-200,-200,1000,2700)).id()
                : Province.NO_PARENT;
        Province land = add(store, p, coast());
        check(land.shape().segments().size() > 4000, "fixture too simple");
        Province target = self ? land : add(store, p, VectorShape.empty());
        EditSession e = edit(store, target);
        e.setBrushWidth(width);
        brush(e, gap,1500, 100,1500, 100,1550, gap,1550);
        double before = e.working().measure();
        double n = e.applyMagic(30,1520);
        String which = "parent=" + parent + " self=" + self + " gap=" + gap + " width=" + width + " delta=" + n;
        if (gap > 2 && width == 1) {
            check(n < 0 && before == e.working().measure(), "open stroke flooded " + which);
            return;
        }
        int r = BlockSnap.radiusOf(width);
        double expected = (100 - r) * (49 - 2 * r) + gap;
        check(n == expected, "expected " + expected + " " + which);
        check(!e.working().contains(210,1520) && e.working().contains(0.5,1520.5), "exterior or seam " + which);
        check(e.working().contains(-5,1520) == self, "lost or stole land");
        check(e.applyMagic(30,1520) == 0, "second click changed the selection");
        check(self || target.shape().isEmpty(), "wand committed the selection");
    }

    private static void manyEnds() {
        ProvinceStore store = new ProvinceStore();
        add(store, Province.NO_PARENT, VectorShape.ofRect(-50,0,0,200));
        EditSession e = edit(store, add(store, Province.NO_PARENT, VectorShape.empty()));
        for (int i = 0; i < 55; i++) brush(e, 200 + i * 40,0, 200 + i * 40,40);
        brush(e, 1,100, 100,100, 100,150, 1,150);
        check(e.applyMagic(50,125) == 4901, "one-block gaps after 110 endpoints");
        check(!e.working().contains(120,125), "escaped after 110 endpoints");
    }

    private static void guides() {
        ProvinceStore store = new ProvinceStore();
        EditSession e = edit(store, add(store, Province.NO_PARENT, VectorShape.empty()));
        brush(e, -200,-100, -100,-100, -100,-20, -200,-20, -200,-95);
        e.clearSelection();
        check(e.applyMagic(-150,-50) == 8000, "retained guides with a short gap at negative coordinates");
        check(e.applyMagic(-50,-50) < 0, "unbounded exterior");
        e.resetToOriginal();
        brush(e, 0,0, 100,0, 0,100, 0,0);
        e.clearSelection();
        double n = e.applyMagic(30,30);
        check(Math.abs(n - 5000) < 120, "diagonal guide triangle " + n);
        e.resetToOriginal();
        brush(e, 0,0, 100,0, 100,100, 0,100, 0,0);
        brush(e, 50,0, 50,100);
        check(e.applyMagic(25,25) == 49 * 99 && !e.working().contains(75,25), "two adjacent rooms");
    }

    private static void parentEdge() {
        ProvinceStore store = new ProvinceStore();
        Province parent = add(store, Province.NO_PARENT, coast());
        EditSession e = edit(store, add(store, parent.id(), VectorShape.empty()));
        brush(e, -1,1500, -80,1500, -80,1550, -1,1550);
        check(e.applyMagic(-30,1520) == 79 * 49, "long parent boundary");
        check(!e.working().contains(-90,1520), "escaped inside parent");
        e.resetToOriginal();
        brush(e, -50,0, -50,2499);
        check(e.applyMagic(-20,1000) == 49 * 2500, "parent split by a line");
        check(!e.working().contains(-60,1000), "wrong half of the parent");
    }

    private static void islands() {
        ProvinceStore store = new ProvinceStore();
        Province parent = add(store, Province.NO_PARENT, VectorShape.ofRect(0,0,200,200));
        VectorShape ring = VectorShape.ofRect(20,20,180,180);
        ring.subtract(VectorShape.ofRect(30,30,170,170));
        add(store, parent.id(), ring);
        EditSession e = edit(store, add(store, parent.id(), VectorShape.empty()));
        check(e.applyMagic(2,2) == 40000 - 25600, "outer fill reached an island inside a ring");
        check(!e.working().contains(50,50), "inner island");
        check(e.applyMagic(50,50) == 140 * 140, "inner fill");
        check(!e.working().contains(25,25), "occupied ring");
    }

    private static void longSession() {
        ProvinceStore store = new ProvinceStore();
        EditSession e = edit(store, add(store, Province.NO_PARENT, VectorShape.empty()));
        for (int i = 0; i < 301; i++) {
            int x = -20000 + 40 * i;
            brush(e, x,0, x+30,0, x+30,30, x,30, x,0);
            e.clearSelection();
        }
        brush(e, 0,0, 60,0, 60,60, 0,60, 0,0);
        e.clearSelection();
        check(e.guideCount() > 1200 && e.applyMagic(30,30) == 3600, "newest guides lost");
        e.resetToOriginal();
        for (int i = 0; i < 260; i++) {
            brush(e, i,0, i,260);
            e.clearSelection();
            brush(e, 0,i, 260,i);
            e.clearSelection();
        }
        check(e.applyMagic(10,10) < 0 && e.working().isEmpty(), "intersection limit must fail closed");
    }

    public static void main(String... args) {
        for (boolean parent : new boolean[]{false,true}) {
            for (boolean self : new boolean[]{false,true}) {
                beside(parent, self, 0, 1);
                beside(parent, self, 1, 1);
                beside(parent, self, 5, 1);
                beside(parent, self, 0, 12);
            }
        }
        manyEnds();
        guides();
        parentEdge();
        islands();
        longSession();
        System.out.println("MagicTest PASS");
    }
}
