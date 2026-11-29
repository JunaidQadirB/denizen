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

    public void addPath(Path src) {
        for (int i = 0, p = 0; i < src.verbCount; i++) {
            int n = pointsFor(src.verbs[i]);
            float[] pts = Arrays.copyOfRange(src.points, p, p + n);
            p += n;
            if (src.verbs[i] == VERB_MOVE) moveTo(pts[0], pts[1]);
            else verb(src.verbs[i], pts);
        }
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
