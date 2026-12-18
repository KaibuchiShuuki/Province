package com.mcprovince.edit;

import com.mcprovince.client.ProvinceSettings;
import com.mcprovince.core.AreaFormat;
import com.mcprovince.core.BlockSnap;
import com.mcprovince.core.FenceFaces;
import com.mcprovince.core.Province;
import com.mcprovince.core.ProvinceStore;
import com.mcprovince.core.VectorShape;

import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Set;

/**
 * 一次编辑过程的状态：正在把哪一档区划画成什么样子。
 *
 * <p>这里没有「边框」了。所有工具都在直接修改同一块选区，画出来的东西本身就是面积：</p>
 * <ul>
 *   <li>{@code working}：真正会被提交的选区，一开始是目标区划原来的形状。</li>
 *   <li>{@code preview}：正在拖的那一笔，松手前不并入。</li>
 *   <li>{@code guides}：用户这一路画下来的【中线与轮廓】，只喂给魔棒做平面图找面用。
 *       清空选区时保留，重置编辑时清除。</li>
 *   <li>{@code limit}：本级能画到哪儿（父区划的形状），{@code null} 表示没有外边界。</li>
 *   <li>{@code blocked}：同级邻居已经占掉的部分，{@code null} 表示同级没有别人。</li>
 * </ul>
 *
 * <p>坐标一律是方块格点：鼠标点进来先 floor，笔画沿整数阶梯走，落笔的形状由
 * {@link BlockSnap} 拼成整块方块。所以边界永远贴着方块格线，笔迹最细也留得下一格。</p>
 */
public final class EditSession {

    /** 选区笔的笔迹宽度（方块）。宽度由界面按屏幕像素换算后喂进来，不再是用户调的参数。 */
    public static final double MIN_BRUSH_WIDTH = 0.05;
    public static final double MAX_BRUSH_WIDTH = 4096.0;
    public static final double DEFAULT_BRUSH_WIDTH = 12.0;

    /** 自由画笔一次落笔最多采样多少个点；拖太久会攒出几万个点，布尔运算会卡。 */
    public static final int MAX_STROKE_POINTS = 8192;

    /** 一条辅助线最多留多少个点。 */
    private static final int GUIDE_MAX_POINTS = 320;

    /** 从一条路径里最多收多少个原始点。 */
    private static final int MAX_RAW_GUIDE_POINTS = 40_000;

    /** 一笔画完时首尾离得多近就算「这是想闭合一个圈」，自动补一条闭合边给魔棒用。 */
    private static final double CLOSE_GAP_MAX = 24.0;

    /** 一次拖拽最多跨多少格；地图缩到很小时一拉就是几百万格，布尔运算和屏幕坐标都会崩掉。 */
    public static final int MAX_DRAG_SPAN = 4096;

    private final ProvinceStore store;

    private int targetId = Province.NO_PARENT;
    private int tier = Province.MIN_TIER;
    private int parentId = Province.NO_PARENT;

    private final VectorShape working = VectorShape.empty();

    /** 外边界：本级区划最多画到父区划内部。{@code null} 表示第 1 级，没有外边界。 */
    private VectorShape limit;

    /** 内边界：同级邻居已经占掉的部分要避开。{@code null} 表示同级没有别人。 */
    private VectorShape blocked;

    private VectorShape preview;

    /** 魔棒的素材：用户画过的中线与轮廓，扁平化成线段。 */
    private record Guide(double[] edge, int radius) {}
    private final List<Guide> guides = new ArrayList<>();

    private EditTool tool = EditTool.SELECT_BRUSH;
    /** 拖拽时按住 Shift：直线走横竖、矩形与圆形补成等边。 */
    private boolean constrain;
    private boolean previewConstrain;
    private double brushWidth = DEFAULT_BRUSH_WIDTH;

    private boolean dragging;
    private double strokeStartX;
    private double strokeStartZ;
    private double lastX;
    private double lastZ;
    private final List<double[]> stroke = new ArrayList<>();

    public EditSession(ProvinceStore store) {
        this.store = store;
    }

    // ——— 会话生命周期 ———

    /**
     * 开始编辑一档区划。区划必须已经存在——新建是先创建一块空区划再来画，不再「画完才建」。
     *
     * @return 目标是否存在
     */
    public boolean beginEdit(int provinceId) {
        Province province = this.store.byId(provinceId);
        if (province == null) {
            return false;
        }
        this.targetId = provinceId;
        this.tier = province.tier();
        this.parentId = province.parentId();
        this.limit = this.store.parentBound(this.parentId);
        this.blocked = this.store.siblingUnion(this.tier, provinceId);
        this.working.copyFrom(province.shape());
        applyMask();
        cleanRevision = working.revision();
        this.preview = null;
        this.guides.clear();
        this.dragging = false;
        this.stroke.clear();
        return true;
    }

    public int targetId() {
        return this.targetId;
    }

    public Province target() {
        return this.targetId == Province.NO_PARENT ? null : this.store.byId(this.targetId);
    }

    public Province parentProvince() {
        return this.parentId == Province.NO_PARENT ? null : this.store.byId(this.parentId);
    }

    public int tier() {
        return this.tier;
    }

    public int parentId() {
        return this.parentId;
    }

    // ——— 画布 ———

    public VectorShape working() {
        return this.working;
    }

    public VectorShape preview() {
        return this.preview;
    }

    public EditTool tool() {
        return this.tool;
    }

    public void setTool(EditTool tool) {
        if (this.tool == tool) {
            return;
        }
        this.tool = tool;
        this.preview = null;
        this.dragging = false;
        this.stroke.clear();
    }

    public double brushWidth() {
        return this.brushWidth;
    }

    public void setBrushWidth(double value) {
        this.brushWidth = Math.max(MIN_BRUSH_WIDTH, Math.min(MAX_BRUSH_WIDTH, value));
    }

    public void clearSelection() {
        this.working.clear();
        this.preview = null;
    }

    public int guideCount() {
        return this.guides.size();
    }

    /** 把选区裁回「本级允许占用的空间」。选区一变就得调一次，边界才真的管用。 */
    private void applyMask() {
        if (this.limit != null) {
            this.working.intersect(this.limit);
        }
        if (this.blocked != null) {
            this.working.subtract(this.blocked);
        }
    }

    /** 撤销到「目标区划原本的样子」。 */
    public void resetToOriginal() {
        Province target = this.target();
        if (target == null) {
            this.working.clear();
        } else {
            this.working.copyFrom(target.shape());
        }
        this.preview = null;
        this.guides.clear();
        this.dragging = false;
        this.stroke.clear();
        applyMask();
    }

    // ——— 鼠标事件 ———

    /** 这一笔是往选区里加还是减。 */
    private boolean removing() {
        return this.tool.isErasing();
    }

    /** 鼠标按下。传进来的是地图上的连续坐标，这里先吸附到方块格点。 */
    public void onPress(double x, double z) {
        if (this.tool.isClickOnly()) {
            // 魔棒按下即生效，不走拖拽。
            return;
        }
        double gx = Math.floor(x);
        double gz = Math.floor(z);
        this.dragging = true;
        this.strokeStartX = gx;
        this.strokeStartZ = gz;
        this.lastX = gx;
        this.lastZ = gz;
        this.stroke.clear();
        this.stroke.add(new double[] { gx, gz });
        this.preview = VectorShape.empty();
        if (this.tool.isDragShape()) {
            if (this.preview != null && !this.preview.isEmpty() && this.previewConstrain == this.constrain
                    && gx == this.lastX && gz == this.lastZ) return;
            this.previewConstrain = this.constrain;
            this.rebuildShape(gx, gz);
        } else {
            this.paintSegment(gx, gz);
        }
    }

    /** 鼠标拖拽。 */
    public void onDrag(double x, double z) {
        if (!this.dragging) {
            return;
        }
        double gx = Math.floor(x);
        double gz = Math.floor(z);
        if (this.tool.isDragShape()) {
            if (this.preview != null && !this.preview.isEmpty() && this.previewConstrain == this.constrain
                    && gx == this.lastX && gz == this.lastZ) return;
            this.previewConstrain = this.constrain;
            this.rebuildShape(gx, gz);
        } else {
            this.paintSegment(gx, gz);
        }
        this.lastX = gx;
        this.lastZ = gz;
    }

    private static double clampSpan(double from, double to) {
        double delta = to - from;
        if (delta > MAX_DRAG_SPAN) {
            return from + MAX_DRAG_SPAN;
        }
        return delta < -MAX_DRAG_SPAN ? from - MAX_DRAG_SPAN : to;
    }

    /** 鼠标松开，把预览并进选区，并留下这一笔的辅助线。 */
    public void onRelease() {
        if (!this.dragging) {
            return;
        }
        this.dragging = false;
        if (this.preview != null && !this.preview.isEmpty()) {
            if (removing()) {
                this.working.subtract(this.preview);
            } else {
                this.working.add(this.preview);
            }
            recordGuides();
            applyMask();
        }
        this.preview = null;
        this.stroke.clear();
    }

    /**
     * 自由画笔 / 选区擦：把这一小段并进当前笔迹。
     *
     * <p>笔迹交给 {@link BlockSnap#brushStroke}：它沿整数阶梯铺方块，笔再细也留得下一格，
     * 不会出现「细线吸附之后整条消失」。采样点本来就是格点，同一格里的抖动直接丢掉。</p>
     */
    private void paintSegment(double x, double z) {
        if (!this.preview.isEmpty() && x == this.lastX && z == this.lastZ) return;
        if (this.stroke.size() >= MAX_STROKE_POINTS) return;
        if (this.dragging) {
            double[] tail = this.stroke.get(this.stroke.size() - 1);
            if (x != tail[0] || z != tail[1]) {
                this.stroke.add(new double[] { x, z });
            }
        }
        int n = this.stroke.size();
        if (n == 1) {
            this.preview = BlockSnap.brushStroke(this.stroke, this.brushWidth);
        } else {
            this.preview.add(BlockSnap.brushStroke(this.stroke.subList(n - 2, n), this.brushWidth));
        }
    }

    /** 直线 / 矩形 / 圆形：全部实心，拖出来的就是一整块面积，而且一律吸附成整块方块。 */
    private void rebuildShape(double x, double z) {
        double startX = this.strokeStartX;
        double startZ = this.strokeStartZ;
        double[] end = constrainedEnd(x, z);
        double ex = end[0];
        double ez = end[1];
        this.preview = switch (this.tool) {
            // 直线也是笔迹：沿阶梯铺方块，细笔不会因为「没有方块中心落在线上」整条不见。
            case SELECT_LINE -> BlockSnap.brushStroke(
                    List.of(new double[] { startX, startZ }, new double[] { ex, ez }), this.brushWidth);
            case SELECT_RECT -> BlockSnap.snap(VectorShape.ofRect(startX, startZ, ex, ez));
            case SELECT_ELLIPSE -> BlockSnap.snap(VectorShape.ofEllipse(startX, startZ, ex, ez));
            default -> VectorShape.empty();
        };
    }

    /** 按住 Shift 就吸成正形；平时原样返回。 */
    public void setConstrain(boolean value) {
        this.constrain = value;
    }

    /**
     * 拖拽终点。按住 Shift 时吸成正形：直线只走水平或垂直，矩形与圆形补成等边。
     *
     * <p>吸的是终点，起点（锚点）不动 —— 往哪边拖、哪边的分量说了算，和画图软件里一个手感。</p>
     */
    private double[] constrainedEnd(double x, double z) {
        double startX = this.strokeStartX;
        double startZ = this.strokeStartZ;
        double ex = clampSpan(startX, x);
        double ez = clampSpan(startZ, z);
        if (!this.constrain) {
            return new double[] { ex, ez };
        }
        double dx = ex - startX;
        double dz = ez - startZ;
        return switch (this.tool) {
            case SELECT_LINE -> Math.abs(dx) >= Math.abs(dz)
                    ? new double[] { ex, startZ }
                    : new double[] { startX, ez };
            case SELECT_RECT, SELECT_ELLIPSE -> {
                double side = Math.max(Math.abs(dx), Math.abs(dz));
                yield new double[] { startX + Math.copySign(side, dx), startZ + Math.copySign(side, dz) };
            }
            default -> new double[] { ex, ez };
        };
    }

    // ——— 辅助线（只给魔棒用） ———

    /** 把刚画完的这一笔的中线 / 轮廓记下来。 */
    private void recordGuides() {
        switch (this.tool) {
            // 笔迹直接按整数格点折线喂进去。原来这里走 smoothPath 做 Catmull-Rom 平滑，
            // 控制点落在格子中间、急转弯处还会过冲，跟已经吸附好的方块轮廓叠在同一个平面图
            // 里就会切出一堆细缝，魔棒常常选中那条缝，而不是玩家真正要填的那一块。
            case SELECT_BRUSH, ERASER -> appendGuides(polyline(this.stroke));
            case SELECT_LINE -> {
                double[] end = constrainedEnd(this.lastX, this.lastZ);
                Path2D.Double path = new Path2D.Double();
                path.moveTo(this.strokeStartX, this.strokeStartZ);
                path.lineTo(end[0], end[1]);
                appendGuides(path);
            }
            case SELECT_RECT -> {
                double[] end = constrainedEnd(this.lastX, this.lastZ);
                double ex = end[0];
                double ez = end[1];
                Path2D.Double path = new Path2D.Double();
                path.moveTo(this.strokeStartX, this.strokeStartZ);
                path.lineTo(ex, this.strokeStartZ);
                path.lineTo(ex, ez);
                path.lineTo(this.strokeStartX, ez);
                path.closePath();
                appendGuides(path);
            }
            case SELECT_ELLIPSE -> {
                double[] end = constrainedEnd(this.lastX, this.lastZ);
                double sx = this.strokeStartX;
                double sz = this.strokeStartZ;
                double ex = end[0];
                double ez = end[1];
                double a = Math.min(sx, ex);
                double b = Math.max(sx, ex);
                double c = Math.min(sz, ez);
                double d = Math.max(sz, ez);
                if (b - a > 1.0E-3 && d - c > 1.0E-3) {
                    appendGuides(new java.awt.geom.Ellipse2D.Double(a, c, b - a, d - c));
                }
            }
            default -> {
            }
        }
    }

    /**
     * 把一条路径拆成线段塞进 {@code guides}。
     *
     * <p>这里故意不走 {@link VectorShape} 的线段表——它内部是 {@code Area}，会把每条开放
     * 子路径偷偷连回起点，凭空多出一堵墙；平面图要的是用户真正画下的那些线。</p>
     */
    private void appendGuides(Shape shape) {
        if (shape == null) {
            return;
        }
        PathIterator it = shape.getPathIterator(null, 0.35);
        double[] coords = new double[6];
        List<double[]> points = new ArrayList<>();
        boolean closed = false;
        while (!it.isDone() && points.size() < MAX_RAW_GUIDE_POINTS) {
            int type = it.currentSegment(coords);
            if (type == PathIterator.SEG_MOVETO || type == PathIterator.SEG_LINETO) {
                points.add(new double[] { coords[0], coords[1] });
            } else if (type == PathIterator.SEG_CLOSE) {
                closed = true;
            }
            it.next();
        }
        if (points.size() < 2) {
            return;
        }
        // 仅对单笔辅助线等距抽样，保留首尾端点，避免密集采样产生大量交点。
        // 选区、父级和同级的实际方块轮廓不经过此处。
        List<double[]> thin = decimate(points, GUIDE_MAX_POINTS);
        for (int i = 1; i < thin.size(); i++) {
            addGuideLine(thin.get(i - 1), thin.get(i));
        }
        if (closed) {
            addGuideLine(thin.get(thin.size() - 1), thin.get(0));
        }
    }

    /** 把一串格点连成一条**不闭合**的折线路径。 */
    private static Shape polyline(List<double[]> points) {
        Path2D.Double path = new Path2D.Double();
        if (points.isEmpty()) {
            return path;
        }
        path.moveTo(points.get(0)[0], points.get(0)[1]);
        for (int i = 1; i < points.size(); i++) {
            path.lineTo(points.get(i)[0], points.get(i)[1]);
        }
        return path;
    }

    /**
     * 往围栏里加一条中线：端点取整对齐到方块边界，连线本身保持原样。
     *
     * <p>取整是为了跟轮廓那圈墙对得上；但**不**把斜线拆成横平竖直两段——玩家拿直线
     * 工具画的对角线，一拆就会正好压在另外两条线上，围出来的三角形整个瘪掉，魔棒
     * 点进去什么都找不到。墙允许是斜的，它本来就是玩家亲手画的那条线。</p>
     */
    private void addGuideLine(double[] a, double[] b) {
        double x0 = Math.round(a[0]);
        double z0 = Math.round(a[1]);
        double x1 = Math.round(b[0]);
        double z1 = Math.round(b[1]);
        if (x0 == x1 && z0 == z1) {
            return;
        }
        int radius = this.tool == EditTool.SELECT_LINE || this.tool == EditTool.SELECT_BRUSH
                ? BlockSnap.radiusOf(this.brushWidth) : 0;
        this.guides.add(new Guide(new double[] { x0, z0, x1, z1 }, radius));
    }

    /** 等距抽稀到最多 {@code max} 个点，首尾一定保留。 */
    private static List<double[]> decimate(List<double[]> points, int max) {
        if (points.size() <= max) {
            return points;
        }
        double total = 0.0;
        for (int i = 1; i < points.size(); i++) {
            total += Math.hypot(points.get(i)[0] - points.get(i - 1)[0], points.get(i)[1] - points.get(i - 1)[1]);
        }
        double step = total / (max - 1);
        if (!(step > 0.0)) {
            return points;
        }
        List<double[]> out = new ArrayList<>(max);
        out.add(points.get(0));
        double acc = 0.0;
        double next = step;
        for (int i = 1; i < points.size() - 1 && out.size() < max - 1; i++) {
            acc += Math.hypot(points.get(i)[0] - points.get(i - 1)[0], points.get(i)[1] - points.get(i - 1)[1]);
            if (acc >= next) {
                out.add(points.get(i));
                next += step;
            }
        }
        out.add(points.get(points.size() - 1));
        return out;
    }

    // ——— 魔棒 ———

    /**
     * 取格心所在的面。先合并真实墙，再用辅助线切分。未闭合时保留原选区。
     * @return 实际变化的方块数，找不到封闭区域时为 -1
     */
    public double applyMagic(double x, double z) {
        double px = Math.floor(x) + 0.5;
        double pz = Math.floor(z) + 0.5;
        this.preview = null;
        boolean inside = this.working.contains(px, pz);
        if (inside != removing()) return 0.0;
        if ((this.blocked != null && this.blocked.contains(px, pz))
                || (this.limit != null && !this.limit.contains(px, pz))) return -1.0;

        // Area 消去共边并保留孔洞。顶级区划没有外墙，不给它搭可被误选的临时方框。
        VectorShape walls;
        if (inside) {
            walls = this.working.copy();
        } else if (this.limit != null) {
            walls = this.limit.copy();
            walls.subtract(this.blocked);
            walls.subtract(this.working);
        } else {
            walls = this.working.copy();
            walls.add(this.blocked);
        }

        VectorShape fill;
        if (this.guides.isEmpty() && (inside || this.limit != null)) {
            fill = componentAt(walls, px, pz);
        } else {
            fill = FenceFaces.faceAt(guidesWithClosure(), walls, px, pz);
            if (fill == null) return -1.0;
            // 面的外环可能还套着别的区划。先扣掉完整的墙，再只取格心所在的连通块。
            if (inside || this.limit != null) fill.intersect(walls);
            else fill.subtract(walls);
            if (!onGrid(fill)) fill = BlockSnap.snap(fill);
            fill = componentAt(fill, px, pz);
            if (fill != null && !inside && this.limit != null && !this.guides.isEmpty()) {
                // 如果笔迹没有分隔出第二块可填的空地，不能把整个父级余地当作新画的圈。
                VectorShape before = componentAt(this.limit, px, pz);
                if (before == null) return -1.0;
                before.intersect(walls);
                // 不把另一处与当前点击点隔开的洞中岛当作笔迹分割成功的证据。
                for (VectorShape outer : fill.labelParts()) before.subtract(outer);
                if (before.isEmpty()) return -1.0;
            }
        }
        if (fill == null || fill.isEmpty()) return -1.0;
        fill = this.store.clipFor(this.parentId, this.tier, this.targetId, fill);
        double before = this.working.measure();
        if (removing()) this.working.subtract(fill);
        else this.working.add(fill);
        applyMask();
        double delta = Math.abs(this.working.measure() - before);
        return delta < 1.0E-6 ? 0.0 : delta;
    }

    /** 大区划已经沿格线闭合，无须对每一行重复吸附。 */
    private static boolean onGrid(VectorShape shape) {
        for (double[] edge : shape.segments()) {
            if (edge[0] != Math.rint(edge[0]) || edge[1] != Math.rint(edge[1])
                    || (edge[0] != edge[2] && edge[1] != edge[3])) return false;
        }
        return true;
    }

    /** 外环可能套着洞中岛。取最内层外环，保留孔洞，并排除与它不相连的内岛。 */
    private static VectorShape componentAt(VectorShape shape, double x, double z) {
        if (!shape.contains(x, z)) return null;
        VectorShape best = null;
        List<VectorShape> parts = shape.labelParts();
        for (VectorShape part : parts) {
            if (part.contains(x, z) && (best == null || part.measure() < best.measure())) best = part;
        }
        if (best == null) return null;
        VectorShape result = shape.copy();
        if (parts.size() > 1) {
            result.intersect(best);
            for (VectorShape other : parts) {
                if (other != best && other.measure() < best.measure()
                        && best.bounds().contains(other.bounds().minX(), other.bounds().minZ())) {
                    result.subtract(other);
                }
            }
        }
        return result;
    }

    private record End(int x, int z) {
        long cell(int dx, int dz) {
            long cx = Math.floorDiv(x, 32) + dx;
            long cz = Math.floorDiv(z, 32) + dz;
            return (cx << 32) ^ (cz & 0xFFFFFFFFL);
        }
    }

    private record Edge(End a, End b) {}

    /**
     * 辅助线端点在整数格上。所有自由端都参与，按 32 格分桶，只需查本桶和相邻八桶。
     * 先检查借用的实墙，避免把靠墙的两个端点彼此连成一条捷径。
     */
    private List<double[]> guidesWithClosure() {
        if (this.guides.isEmpty()) return List.of();
        // 只出现一次的端点保留落笔时的半径，多条线共用的端点记为 -1。
        Map<End, Integer> tips = new LinkedHashMap<>();
        Set<Edge> seen = new HashSet<>();
        List<double[]> out = new ArrayList<>(this.guides.size());
        for (Guide guide : this.guides) {
            double[] s = guide.edge();
            End a = new End((int) s[0], (int) s[1]), b = new End((int) s[2], (int) s[3]);
            if (!seen.add(a.x < b.x || (a.x == b.x && a.z < b.z) ? new Edge(a, b) : new Edge(b, a))) continue;
            out.add(s);
            tips.merge(a, guide.radius(), (i, j) -> -1);
            tips.merge(b, guide.radius(), (i, j) -> -1);
        }
        VectorShape original = target() == null ? VectorShape.empty() : target().shape().copy();
        original.intersect(this.working);
        Map<Long, List<End>> buckets = new HashMap<>();
        List<End> free = new ArrayList<>();
        for (var entry : tips.entrySet()) {
            End p = entry.getKey();
            if (entry.getValue() < 0 || closeToWall(p, entry.getValue(), original, out)) continue;
            free.add(p);
            buckets.computeIfAbsent(p.cell(0, 0), k -> new ArrayList<>()).add(p);
        }
        double limit = Math.min(Math.max(CLOSE_GAP_MAX, this.brushWidth), 32.0);
        Set<End> used = new HashSet<>();
        for (End p : free) {
            if (!used.add(p)) continue;
            End best = null;
            double distance = limit * limit;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (End q : buckets.getOrDefault(p.cell(dx, dz), List.of())) {
                        if (used.contains(q)) continue;
                        double gap = (double) (q.x - p.x) * (q.x - p.x) + (double) (q.z - p.z) * (q.z - p.z);
                        if (gap <= distance) {
                            distance = gap;
                            best = q;
                        }
                    }
                }
            }
            if (best != null) {
                used.add(best);
                out.add(new double[]{p.x, p.z, best.x, best.z});
            }
        }
        return out;
    }

    private boolean realWall(VectorShape original, double x, double z) {
        return (this.limit != null && !this.limit.contains(x, z))
                || (this.blocked != null && this.blocked.contains(x, z)) || original.contains(x, z);
    }

    /** 只补笔尖与已有边界间的一格。沿格线延长辅助线，不改笔迹和相邻区划。 */
    private boolean closeToWall(End p, int radius, VectorShape original, List<double[]> out) {
        if (realWall(original, p.x + 0.5, p.z + 0.5)) return true;
        if (!this.working.contains(p.x + 0.5, p.z + 0.5)) radius = 0;
        for (int d = radius + 1; d <= radius + 2; d++) {
            for (int[] dir : DIRECTIONS) {
                int x = p.x + d * dir[0], z = p.z + d * dir[1];
                if (!realWall(original, x + 0.5, z + 0.5)) continue;
                int farX = x + (dir[0] < 0 ? 1 : 0);
                int farZ = z + (dir[1] < 0 ? 1 : 0);
                if (farX != p.x || farZ != p.z) out.add(new double[]{p.x, p.z, farX, farZ});
                return true;
            }
        }
        return false;
    }

    private static final int[][] DIRECTIONS = {{-1,0}, {1,0}, {0,-1}, {0,1}};

    // ——— 提交 ———

    /** 当前这一笔要提交的形状——就是选区本身，没有任何边框成分。 */
    public VectorShape currentShape() {
        return this.working.copy();
    }

    /** 相对原状新增的部分。 */
    public VectorShape addedSinceOriginal() {
        VectorShape out = this.currentShape();
        Province target = this.target();
        if (target != null) {
            out.subtract(target.shape());
        }
        return out;
    }

    /** 相对原状被删掉的部分。 */
    public VectorShape removedSinceOriginal() {
        VectorShape out = VectorShape.empty();
        Province target = this.target();
        if (target != null) {
            out.copyFrom(target.shape());
            out.subtract(this.currentShape());
        }
        return out;
    }

    private long cleanRevision;

    public boolean hasPendingEdits() {
        return dragging || (working.revision() != cleanRevision && hasChanges());
    }

    public boolean hasChanges() {
        Province target = this.target();
        if (target == null) {
            return !this.currentShape().isEmpty();
        }
        return !addedSinceOriginal().isEmpty() || !removedSinceOriginal().isEmpty();
    }

    /** 供界面显示的一行状态。 */
    public String statusLine() {
        Province target = this.target();
        String what = target == null
                ? com.mcprovince.core.Lang.t("province.session.tier", this.tier)
                : target.displayName(ProvinceSettings.get().nameFormat);
        return com.mcprovince.core.Lang.t("province.session.line", what,
                AreaFormat.format(this.working.measure(), ProvinceSettings.get().areaInKilo));
    }
}
