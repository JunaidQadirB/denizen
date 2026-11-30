package android.graphics;

import java.util.Arrays;

/**
 * A geometric path: moves, lines, quadratic and cubic curves, closed
 * subpaths, rectangles, ovals and round rects. Kept as verbs and points in
 * Java; the launcher builds a CGPath from them when the path is drawn.
 */
public class Path {
    /** How the inside of a self-crossing path is decided. */
    public enum FillType { WINDING, EVEN_ODD, INVERSE_WINDING, INVERSE_EVEN_ODD }

    /** Winding direction for added shapes (ignored for fills). */
    public enum Direction { CW, CCW }

    static final int VERB_MOVE = 0;
    static final int VERB_LINE = 1;
    static final int VERB_QUAD = 2;
    static final int VERB_CUBIC = 3;
    static final int VERB_CLOSE = 4;

    int[] verbs = new int[16];
    float[] points = new float[64];
    int verbCount;
    int pointCount;  // floats used
    private FillType fillType = FillType.WINDING;
    private float lastX;
    private float lastY;
    private float startX;
    private float startY;

    public Path() {}

    public Path(Path src) {
        set(src);
    }

    public void set(Path src) {
        verbs = Arrays.copyOf(src.verbs, Math.max(16, src.verbCount));
        points = Arrays.copyOf(src.points, Math.max(64, src.pointCount));
        verbCount = src.verbCount;
        pointCount = src.pointCount;
        fillType = src.fillType;
        lastX = src.lastX;
        lastY = src.lastY;
        startX = src.startX;
        startY = src.startY;
    }

    public void reset() {
        verbCount = 0;
        pointCount = 0;
        lastX = lastY = startX = startY = 0;
    }

    public void rewind() { reset(); }
    public boolean isEmpty() { return verbCount == 0; }
    public FillType getFillType() { return fillType; }
    public void setFillType(FillType ft) { fillType = ft; }
    public boolean isInverseFillType() { return fillType.ordinal() >= 2; }

    private void verb(int v, float... p) {
        if (verbCount == verbs.length) verbs = Arrays.copyOf(verbs, verbCount * 2);
        verbs[verbCount++] = v;
        if (pointCount + p.length > points.length) {
            points = Arrays.copyOf(points, Math.max(points.length * 2, pointCount + p.length));
        }
        System.arraycopy(p, 0, points, pointCount, p.length);
        pointCount += p.length;
        if (p.length >= 2) {
            lastX = p[p.length - 2];
            lastY = p[p.length - 1];
        }
    }

    private void ensureStarted() {
        if (verbCount == 0) moveTo(0, 0);
    }

    public void moveTo(float x, float y) {
        verb(VERB_MOVE, x, y);
        startX = x;
        startY = y;
    }

    public void rMoveTo(float dx, float dy) { moveTo(lastX + dx, lastY + dy); }

    public void lineTo(float x, float y) {
        ensureStarted();
        verb(VERB_LINE, x, y);
    }

    public void rLineTo(float dx, float dy) { lineTo(lastX + dx, lastY + dy); }

    public void quadTo(float x1, float y1, float x2, float y2) {
        ensureStarted();
        verb(VERB_QUAD, x1, y1, x2, y2);
    }

    public void rQuadTo(float dx1, float dy1, float dx2, float dy2) {
        quadTo(lastX + dx1, lastY + dy1, lastX + dx2, lastY + dy2);
    }

    public void cubicTo(float x1, float y1, float x2, float y2, float x3, float y3) {
        ensureStarted();
        verb(VERB_CUBIC, x1, y1, x2, y2, x3, y3);
    }

    public void rCubicTo(float x1, float y1, float x2, float y2, float x3, float y3) {
        cubicTo(lastX + x1, lastY + y1, lastX + x2, lastY + y2, lastX + x3, lastY + y3);
    }

    public void close() {
        if (verbCount == 0) return;
        verb(VERB_CLOSE);
        lastX = startX;
        lastY = startY;
    }

    public void addRect(float left, float top, float right, float bottom, Direction dir) {
        moveTo(left, top);
        lineTo(right, top);
        lineTo(right, bottom);
        lineTo(left, bottom);
        close();
    }

    public void addRect(RectF rect, Direction dir) {
        addRect(rect.left, rect.top, rect.right, rect.bottom, dir);
    }

    /** An ellipse as four cubic arcs (kappa = 0.5523). */
    public void addOval(float left, float top, float right, float bottom, Direction dir) {
        float cx = (left + right) / 2;
        float cy = (top + bottom) / 2;
        float rx = (right - left) / 2;
        float ry = (bottom - top) / 2;
        float kx = rx * 0.5522848f;
        float ky = ry * 0.5522848f;
        moveTo(cx + rx, cy);
        cubicTo(cx + rx, cy + ky, cx + kx, cy + ry, cx, cy + ry);
        cubicTo(cx - kx, cy + ry, cx - rx, cy + ky, cx - rx, cy);
        cubicTo(cx - rx, cy - ky, cx - kx, cy - ry, cx, cy - ry);
        cubicTo(cx + kx, cy - ry, cx + rx, cy - ky, cx + rx, cy);
        close();
    }

    public void addOval(RectF oval, Direction dir) {
        addOval(oval.left, oval.top, oval.right, oval.bottom, dir);
    }

    public void addCircle(float x, float y, float radius, Direction dir) {
        addOval(x - radius, y - radius, x + radius, y + radius, dir);
    }

    public void addRoundRect(float left, float top, float right, float bottom, float rx, float ry,
            Direction dir) {
        rx = Math.min(rx, (right - left) / 2);
        ry = Math.min(ry, (bottom - top) / 2);
        if (rx <= 0 || ry <= 0) {
            addRect(left, top, right, bottom, dir);
            return;
        }
        float kx = rx * (1 - 0.5522848f);
        float ky = ry * (1 - 0.5522848f);
        moveTo(left + rx, top);
        lineTo(right - rx, top);
        cubicTo(right - kx, top, right, top + ky, right, top + ry);
        lineTo(right, bottom - ry);
        cubicTo(right, bottom - ky, right - kx, bottom, right - rx, bottom);
        lineTo(left + rx, bottom);
        cubicTo(left + kx, bottom, left, bottom - ky, left, bottom - ry);
        lineTo(left, top + ry);
        cubicTo(left, top + ky, left + kx, top, left + rx, top);
        close();
    }

    public void addRoundRect(RectF rect, float rx, float ry, Direction dir) {
        addRoundRect(rect.left, rect.top, rect.right, rect.bottom, rx, ry, dir);
    }

    /**
     * A rect with its own radii per corner: radii holds x,y pairs for top-left, top-right,
     * bottom-right, bottom-left (Compose's RoundedCornerShape draws through this).
     */
    public void addRoundRect(float left, float top, float right, float bottom, float[] radii, Direction dir) {
        if (radii == null || radii.length < 8) throw new ArrayIndexOutOfBoundsException("radii[] needs 8 values");
        float w = right - left, h = bottom - top;
        if (w <= 0 || h <= 0) return;
        // Scale all radii down together when adjacent corners would overlap, as Skia does.
        float scale = 1f;
        scale = Math.min(scale, fit(w, radii[0] + radii[2]));
        scale = Math.min(scale, fit(w, radii[4] + radii[6]));
        scale = Math.min(scale, fit(h, radii[1] + radii[7]));
        scale = Math.min(scale, fit(h, radii[3] + radii[5]));
        float[] r = new float[8];
        for (int i = 0; i < 8; i++) r[i] = Math.max(0f, radii[i] * scale);
        final float k = 1 - 0.5522848f;
        moveTo(left + r[0], top);
        lineTo(right - r[2], top);
        if (r[2] > 0 && r[3] > 0) cubicTo(right - r[2] * k, top, right, top + r[3] * k, right, top + r[3]);
        lineTo(right, bottom - r[5]);
        if (r[4] > 0 && r[5] > 0) cubicTo(right, bottom - r[5] * k, right - r[4] * k, bottom, right - r[4], bottom);
        lineTo(left + r[6], bottom);
        if (r[6] > 0 && r[7] > 0) cubicTo(left + r[6] * k, bottom, left, bottom - r[7] * k, left, bottom - r[7]);
        lineTo(left, top + r[1]);
        if (r[0] > 0 && r[1] > 0) cubicTo(left, top + r[1] * k, left + r[0] * k, top, left + r[0], top);
        close();
    }

    private static float fit(float side, float sum) { return sum > side && sum > 0 ? side / sum : 1f; }

    public void addRoundRect(RectF rect, float[] radii, Direction dir) {
        addRoundRect(rect.left, rect.top, rect.right, rect.bottom, radii, dir);
    }

    /**
     * An elliptical arc of the oval, startAngle and sweepAngle in degrees (0 at 3 o'clock,
     * clockwise in Android's y-down coordinates). Starts a new contour when forceMoveTo or
     * the path is empty; otherwise a line joins the current point to the arc's start.
     */
    public void arcTo(float left, float top, float right, float bottom, float startAngle, float sweepAngle,
            boolean forceMoveTo) {
        float cx = (left + right) / 2, cy = (top + bottom) / 2, rx = (right - left) / 2, ry = (bottom - top) / 2;
        if (sweepAngle >= 360f) sweepAngle = 360f;
        if (sweepAngle <= -360f) sweepAngle = -360f;
        double a0 = Math.toRadians(startAngle);
        float sx = cx + rx * (float) Math.cos(a0), sy = cy + ry * (float) Math.sin(a0);
        if (forceMoveTo || verbCount == 0) moveTo(sx, sy);
        else if (sx != lastX || sy != lastY) lineTo(sx, sy);
        if (sweepAngle == 0) return;
        // Split into segments of at most 90 degrees, each one cubic.
        int n = (int) Math.ceil(Math.abs(sweepAngle) / 90f);
        double step = Math.toRadians(sweepAngle) / n;
        double kappa = 4.0 / 3.0 * Math.tan(step / 4);
        double a = a0;
        for (int i = 0; i < n; i++) {
            double b = a + step;
            double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
            cubicTo((float) (cx + rx * (ca - kappa * sa)), (float) (cy + ry * (sa + kappa * ca)),
                    (float) (cx + rx * (cb + kappa * sb)), (float) (cy + ry * (sb - kappa * cb)),
                    (float) (cx + rx * cb), (float) (cy + ry * sb));
            a = b;
        }
    }

    public void arcTo(RectF oval, float startAngle, float sweepAngle, boolean forceMoveTo) {
        arcTo(oval.left, oval.top, oval.right, oval.bottom, startAngle, sweepAngle, forceMoveTo);
    }

    public void arcTo(RectF oval, float startAngle, float sweepAngle) {
        arcTo(oval, startAngle, sweepAngle, false);
    }

    public void addArc(float left, float top, float right, float bottom, float startAngle, float sweepAngle) {
        arcTo(left, top, right, bottom, startAngle, sweepAngle, true);
    }

    public void addArc(RectF oval, float startAngle, float sweepAngle) {
        addArc(oval.left, oval.top, oval.right, oval.bottom, startAngle, sweepAngle);
    }

    public void incReserve(int extraPtCount) {}

    public void setLastPoint(float dx, float dy) {
        if (pointCount >= 2) {
            points[pointCount - 2] = dx;
            points[pointCount - 1] = dy;
        }
        lastX = dx;
        lastY = dy;
    }

    public boolean isRect(RectF rect) { return false; }

    /** True for a single closed contour whose turns all go one way (lines only are judged exactly). */
    public boolean isConvex() {
        int moves = 0;
        for (int i = 0; i < verbCount; i++) if (verbs[i] == VERB_MOVE) moves++;
        if (moves > 1) return false;
        float sign = 0;
        int n = pointCount / 2;
        for (int i = 0; i < n; i++) {
            float x0 = points[2 * i], y0 = points[2 * i + 1];
            float x1 = points[2 * ((i + 1) % n)], y1 = points[2 * ((i + 1) % n) + 1];
            float x2 = points[2 * ((i + 2) % n)], y2 = points[2 * ((i + 2) % n) + 1];
            float cross = (x1 - x0) * (y2 - y1) - (y1 - y0) * (x2 - x1);
            if (cross != 0) {
                if (sign != 0 && Math.signum(cross) != sign) return false;
                sign = Math.signum(cross);
            }
        }
        return true;
    }

    /** Boolean operations between paths. */
    public enum Op { DIFFERENCE, INTERSECT, UNION, XOR, REVERSE_DIFFERENCE }

    /**
     * Combines this path with another, as exact geometry (Core Graphics' boolean path
     * operations). The result is stored in this path; either argument may be this path.
     */
    public boolean op(Path path, Op op) { return op(this, path, op); }

    public boolean op(Path path1, Path path2, Op op) {
        boolean evenOdd = path1.fillType == FillType.EVEN_ODD || path1.fillType == FillType.INVERSE_EVEN_ODD;
        float[] r = nativeOp(path1.verbArray(), path1.pointArray(), path2.verbArray(), path2.pointArray(), evenOdd,
                op.ordinal());
        if (r == null) return false;
        FillType keep = path1.fillType;
        reset();
        for (int i = 0; i < r.length; ) {
            int verb = (int) r[i++];
            int n = pointsFor(verb);
            if (i + n > r.length) break;
            switch (verb) {
                case VERB_MOVE: moveTo(r[i], r[i + 1]); break;
                case VERB_LINE: lineTo(r[i], r[i + 1]); break;
                case VERB_QUAD: quadTo(r[i], r[i + 1], r[i + 2], r[i + 3]); break;
                case VERB_CUBIC: cubicTo(r[i], r[i + 1], r[i + 2], r[i + 3], r[i + 4], r[i + 5]); break;
                case VERB_CLOSE: close(); break;
                default: break;
            }
            i += n;
        }
        fillType = keep == FillType.INVERSE_WINDING || keep == FillType.INVERSE_EVEN_ODD ? FillType.WINDING : keep;
        return true;
    }

    private static native float[] nativeOp(int[] verbs1, float[] points1, int[] verbs2, float[] points2,
            boolean evenOdd, int op);

    public void addPath(Path src) {
        for (int i = 0, p = 0; i < src.verbCount; i++) {
            int n = pointsFor(src.verbs[i]);
            float[] pts = Arrays.copyOfRange(src.points, p, p + n);
            p += n;
            if (src.verbs[i] == VERB_MOVE) moveTo(pts[0], pts[1]);
            else verb(src.verbs[i], pts);
        }
    }

    public void addPath(Path src, Matrix matrix) {
        Path copy = new Path(src);
        if (matrix != null) copy.transform(matrix);
        addPath(copy);
    }

    public void addPath(Path src, float dx, float dy) {
        Path copy = new Path(src);
        copy.offset(dx, dy);
        addPath(copy);
    }

    static int pointsFor(int verb) {
        switch (verb) {
            case VERB_MOVE:
            case VERB_LINE: return 2;
            case VERB_QUAD: return 4;
            case VERB_CUBIC: return 6;
            default: return 0;
        }
    }

    public void offset(float dx, float dy) {
        for (int i = 0; i < pointCount; i += 2) {
            points[i] += dx;
            points[i + 1] += dy;
        }
        lastX += dx;
        lastY += dy;
        startX += dx;
        startY += dy;
    }

    /** This path moved by (dx, dy) into dst (or into this path when dst is null). */
    public void offset(float dx, float dy, Path dst) {
        if (dst == null || dst == this) {
            offset(dx, dy);
            return;
        }
        dst.set(this);
        dst.offset(dx, dy);
    }

    public void transform(Matrix matrix) {
        matrix.mapPoints(points, 0, points, 0, pointCount / 2);
    }

    public void transform(Matrix matrix, Path dst) {
        if (dst != this) dst.set(this);
        dst.transform(matrix);
    }

    /** Bounds of the control points (Android's computeBounds with exact=false). */
    public void computeBounds(RectF bounds, boolean exact) {
        if (pointCount == 0) {
            bounds.set(0, 0, 0, 0);
            return;
        }
        float l = Float.MAX_VALUE, t = Float.MAX_VALUE, r = -Float.MAX_VALUE, b = -Float.MAX_VALUE;
        for (int i = 0; i < pointCount; i += 2) {
            l = Math.min(l, points[i]);
            r = Math.max(r, points[i]);
            t = Math.min(t, points[i + 1]);
            b = Math.max(b, points[i + 1]);
        }
        bounds.set(l, t, r, b);
    }

    /** @hide The verbs in use, for the launcher. */
    int[] verbArray() { return verbCount == verbs.length ? verbs : Arrays.copyOf(verbs, verbCount); }

    /** @hide The points in use, for the launcher. */
    float[] pointArray() { return pointCount == points.length ? points : Arrays.copyOf(points, pointCount); }
}
