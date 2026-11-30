package android.graphics;

import java.util.ArrayList;

/**
 * Lengths, positions and segments along a path, one contour at a time. Curves are measured as
 * the polyline of many short chords (16 per curve), close enough for animations and dashes.
 */
public class PathMeasure {
    public static final int POSITION_MATRIX_FLAG = 1;
    public static final int TANGENT_MATRIX_FLAG = 2;

    private final ArrayList<float[]> mContours = new ArrayList<>();  // x,y polylines
    private final ArrayList<Boolean> mClosed = new ArrayList<>();
    private int mContour = -1;
    private float[] mCum;  // cumulative lengths of the current contour

    public PathMeasure() {}

    public PathMeasure(Path path, boolean forceClosed) {
        setPath(path, forceClosed);
    }

    public void setPath(Path path, boolean forceClosed) {
        mContours.clear();
        mClosed.clear();
        mContour = -1;
        if (path != null) flatten(path, forceClosed);
        nextContour();
    }

    private void flatten(Path path, boolean forceClosed) {
        FloatList cur = null;
        float sx = 0, sy = 0, x = 0, y = 0;
        boolean closed = false;
        for (int i = 0, p = 0; i < path.verbCount; i++) {
            int v = path.verbs[i];
            float[] pts = path.points;
            switch (v) {
                case Path.VERB_MOVE:
                    if (cur != null && cur.size > 2) add(cur, closed || forceClosed, sx, sy);
                    cur = new FloatList();
                    closed = false;
                    x = sx = pts[p];
                    y = sy = pts[p + 1];
                    cur.add(x, y);
                    break;
                case Path.VERB_LINE:
                    x = pts[p];
                    y = pts[p + 1];
                    cur.add(x, y);
                    break;
                case Path.VERB_QUAD:
                    for (int k = 1; k <= 16; k++) {
                        float t = k / 16f, u = 1 - t;
                        cur.add(u * u * x + 2 * u * t * pts[p] + t * t * pts[p + 2],
                                u * u * y + 2 * u * t * pts[p + 1] + t * t * pts[p + 3]);
                    }
                    x = pts[p + 2];
                    y = pts[p + 3];
                    break;
                case Path.VERB_CUBIC:
                    for (int k = 1; k <= 16; k++) {
                        float t = k / 16f, u = 1 - t;
                        cur.add(u * u * u * x + 3 * u * u * t * pts[p] + 3 * u * t * t * pts[p + 2] + t * t * t * pts[p + 4],
                                u * u * u * y + 3 * u * u * t * pts[p + 1] + 3 * u * t * t * pts[p + 3] + t * t * t * pts[p + 5]);
                    }
                    x = pts[p + 4];
                    y = pts[p + 5];
                    break;
                case Path.VERB_CLOSE:
                    closed = true;
                    x = sx;
                    y = sy;
                    break;
                default:
                    break;
            }
            p += Path.pointsFor(v);
        }
        if (cur != null && cur.size > 2) add(cur, closed || forceClosed, sx, sy);
    }

    private void add(FloatList pts, boolean closed, float sx, float sy) {
        if (closed) pts.add(sx, sy);
        mContours.add(java.util.Arrays.copyOf(pts.data, pts.size));
        mClosed.add(closed);
    }

    public boolean nextContour() {
        if (mContour + 1 >= mContours.size()) {
            mContour = mContours.size();
            mCum = new float[] {0};
            return false;
        }
        mContour++;
        float[] c = mContours.get(mContour);
        int n = c.length / 2;
        mCum = new float[n];
        for (int i = 1; i < n; i++) {
            mCum[i] = mCum[i - 1] + (float) Math.hypot(c[2 * i] - c[2 * i - 2], c[2 * i + 1] - c[2 * i - 1]);
        }
        return true;
    }

    public float getLength() { return mCum[mCum.length - 1]; }

    public boolean isClosed() { return mContour >= 0 && mContour < mClosed.size() && mClosed.get(mContour); }

    private float[] current() { return mContour >= 0 && mContour < mContours.size() ? mContours.get(mContour) : null; }

    /** Index i with mCum[i] <= d < mCum[i+1]. */
    private int seg(float d) {
        int lo = 0, hi = mCum.length - 2;
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (mCum[mid] <= d) lo = mid;
            else hi = mid - 1;
        }
        return Math.max(0, lo);
    }

    public boolean getPosTan(float distance, float[] pos, float[] tan) {
        float[] c = current();
        if (c == null || c.length < 4) return false;
        float d = Math.max(0, Math.min(getLength(), distance));
        int i = seg(d);
        float len = mCum[i + 1] - mCum[i], t = len > 0 ? (d - mCum[i]) / len : 0;
        float dx = c[2 * i + 2] - c[2 * i], dy = c[2 * i + 3] - c[2 * i + 1];
        if (pos != null) {
            pos[0] = c[2 * i] + dx * t;
            pos[1] = c[2 * i + 1] + dy * t;
        }
        if (tan != null) {
            float l = (float) Math.hypot(dx, dy);
            tan[0] = l > 0 ? dx / l : 1;
            tan[1] = l > 0 ? dy / l : 0;
        }
        return true;
    }

    public boolean getMatrix(float distance, Matrix matrix, int flags) {
        float[] pos = new float[2], tan = new float[2];
        if (!getPosTan(distance, pos, tan)) return false;
        matrix.reset();
        if ((flags & TANGENT_MATRIX_FLAG) != 0) matrix.setSinCos(tan[1], tan[0]);
        if ((flags & POSITION_MATRIX_FLAG) != 0) matrix.postTranslate(pos[0], pos[1]);
        return true;
    }

    /** Appends the stretch of the contour from startD to stopD to dst (as lines). */
    public boolean getSegment(float startD, float stopD, Path dst, boolean startWithMoveTo) {
        float[] c = current();
        float length = getLength();
        startD = Math.max(0, startD);
        stopD = Math.min(length, stopD);
        if (c == null || startD >= stopD) return false;
        float[] p = new float[2];
        getPosTan(startD, p, null);
        if (startWithMoveTo) dst.moveTo(p[0], p[1]);
        else dst.lineTo(p[0], p[1]);
        for (int i = seg(startD) + 1; i < mCum.length && mCum[i] < stopD; i++) dst.lineTo(c[2 * i], c[2 * i + 1]);
        getPosTan(stopD, p, null);
        dst.lineTo(p[0], p[1]);
        return true;
    }

    private static final class FloatList {
        float[] data = new float[64];
        int size;

        void add(float x, float y) {
            if (size + 2 > data.length) data = java.util.Arrays.copyOf(data, data.length * 2);
            data[size++] = x;
            data[size++] = y;
        }
    }
}
