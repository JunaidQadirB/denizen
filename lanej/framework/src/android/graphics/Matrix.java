package android.graphics;

import java.util.Arrays;

/**
 * A 3x3 transform, as Android's Matrix (values in MSCALE_X..MPERSP_2 order).
 * Canvas.concat applies its affine part; perspective is kept but not drawn.
 */
public class Matrix {
    public static final int MSCALE_X = 0;
    public static final int MSKEW_X = 1;
    public static final int MTRANS_X = 2;
    public static final int MSKEW_Y = 3;
    public static final int MSCALE_Y = 4;
    public static final int MTRANS_Y = 5;
    public static final int MPERSP_0 = 6;
    public static final int MPERSP_1 = 7;
    public static final int MPERSP_2 = 8;

    /** How setRectToRect fits one rectangle into another. */
    public enum ScaleToFit { FILL, START, CENTER, END }

    public static final Matrix IDENTITY_MATRIX = new Matrix();

    final float[] v = {1, 0, 0, 0, 1, 0, 0, 0, 1};

    public Matrix() {}

    public Matrix(Matrix src) {
        set(src);
    }

    public void set(Matrix src) {
        if (src == null) reset();
        else System.arraycopy(src.v, 0, v, 0, 9);
    }

    public void reset() {
        Arrays.fill(v, 0);
        v[0] = v[4] = v[8] = 1;
    }

    public boolean isIdentity() {
        return v[0] == 1 && v[1] == 0 && v[2] == 0 && v[3] == 0 && v[4] == 1 && v[5] == 0
                && v[6] == 0 && v[7] == 0 && v[8] == 1;
    }

    public boolean isAffine() { return v[6] == 0 && v[7] == 0 && v[8] == 1; }

    public void getValues(float[] values) { System.arraycopy(v, 0, values, 0, 9); }
    public void setValues(float[] values) { System.arraycopy(values, 0, v, 0, 9); }

    public void setTranslate(float dx, float dy) {
        reset();
        v[2] = dx;
        v[5] = dy;
    }

    public void setScale(float sx, float sy) {
        reset();
        v[0] = sx;
        v[4] = sy;
    }

    public void setScale(float sx, float sy, float px, float py) {
        setScale(sx, sy);
        v[2] = px - sx * px;
        v[5] = py - sy * py;
    }

    public void setRotate(float degrees) {
        reset();
        double r = Math.toRadians(degrees);
        float c = (float) Math.cos(r);
        float s = (float) Math.sin(r);
        v[0] = c;
        v[1] = -s;
        v[3] = s;
        v[4] = c;
    }

    public void setRotate(float degrees, float px, float py) {
        setRotate(degrees);
        v[2] = px - v[0] * px - v[1] * py;
        v[5] = py - v[3] * px - v[4] * py;
    }

    /** A rotation given by its sine and cosine. */
    public void setSinCos(float sinValue, float cosValue) {
        reset();
        v[0] = cosValue;
        v[1] = -sinValue;
        v[3] = sinValue;
        v[4] = cosValue;
    }

    public void setSinCos(float sinValue, float cosValue, float px, float py) {
        setSinCos(sinValue, cosValue);
        v[2] = px - v[0] * px - v[1] * py;
        v[5] = py - v[3] * px - v[4] * py;
    }

    public void setSkew(float kx, float ky) {
        reset();
        v[1] = kx;
        v[3] = ky;
    }

    public void setConcat(Matrix a, Matrix b) {
        float[] r = multiply(a.v, b.v);
        System.arraycopy(r, 0, v, 0, 9);
    }

    private static float[] multiply(float[] a, float[] b) {
        float[] r = new float[9];
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                r[row * 3 + col] = a[row * 3] * b[col] + a[row * 3 + 1] * b[3 + col] + a[row * 3 + 2] * b[6 + col];
            }
        }
        return r;
    }

    private boolean pre(Matrix m) {
        System.arraycopy(multiply(v, m.v), 0, v, 0, 9);
        return true;
    }

    private boolean post(Matrix m) {
        System.arraycopy(multiply(m.v, v), 0, v, 0, 9);
        return true;
    }

    private static Matrix translate(float dx, float dy) { Matrix m = new Matrix(); m.setTranslate(dx, dy); return m; }
    private static Matrix scale(float sx, float sy) { Matrix m = new Matrix(); m.setScale(sx, sy); return m; }
    private static Matrix scale(float sx, float sy, float px, float py) { Matrix m = new Matrix(); m.setScale(sx, sy, px, py); return m; }
    private static Matrix rotate(float d) { Matrix m = new Matrix(); m.setRotate(d); return m; }
    private static Matrix rotate(float d, float px, float py) { Matrix m = new Matrix(); m.setRotate(d, px, py); return m; }

    public boolean preTranslate(float dx, float dy) { return pre(translate(dx, dy)); }
    public boolean postTranslate(float dx, float dy) { return post(translate(dx, dy)); }
    public boolean preScale(float sx, float sy) { return pre(scale(sx, sy)); }
    public boolean postScale(float sx, float sy) { return post(scale(sx, sy)); }
    public boolean preScale(float sx, float sy, float px, float py) { return pre(scale(sx, sy, px, py)); }
    public boolean postScale(float sx, float sy, float px, float py) { return post(scale(sx, sy, px, py)); }
    public boolean preRotate(float d) { return pre(rotate(d)); }
    public boolean postRotate(float d) { return post(rotate(d)); }
    public boolean preRotate(float d, float px, float py) { return pre(rotate(d, px, py)); }
    public boolean postRotate(float d, float px, float py) { return post(rotate(d, px, py)); }
    public boolean preConcat(Matrix other) { return pre(other); }
    public boolean postConcat(Matrix other) { return post(other); }

    public boolean invert(Matrix inverse) {
        float[] m = v;
        float det = m[0] * (m[4] * m[8] - m[5] * m[7]) - m[1] * (m[3] * m[8] - m[5] * m[6])
                + m[2] * (m[3] * m[7] - m[4] * m[6]);
        if (det == 0) return false;
        float[] r = {
            (m[4] * m[8] - m[5] * m[7]) / det, (m[2] * m[7] - m[1] * m[8]) / det, (m[1] * m[5] - m[2] * m[4]) / det,
            (m[5] * m[6] - m[3] * m[8]) / det, (m[0] * m[8] - m[2] * m[6]) / det, (m[2] * m[3] - m[0] * m[5]) / det,
            (m[3] * m[7] - m[4] * m[6]) / det, (m[1] * m[6] - m[0] * m[7]) / det, (m[0] * m[4] - m[1] * m[3]) / det};
        if (inverse != null) System.arraycopy(r, 0, inverse.v, 0, 9);
        return true;
    }

    public void mapPoints(float[] dst, int dstIndex, float[] src, int srcIndex, int pointCount) {
        for (int i = 0; i < pointCount; i++) {
            float x = src[srcIndex + 2 * i];
            float y = src[srcIndex + 2 * i + 1];
            float w = v[6] * x + v[7] * y + v[8];
            if (w == 0) w = 1;
            dst[dstIndex + 2 * i] = (v[0] * x + v[1] * y + v[2]) / w;
            dst[dstIndex + 2 * i + 1] = (v[3] * x + v[4] * y + v[5]) / w;
        }
    }

    public void mapPoints(float[] pts) { mapPoints(pts, 0, pts, 0, pts.length / 2); }
    public void mapPoints(float[] dst, float[] src) { mapPoints(dst, 0, src, 0, src.length / 2); }

    public boolean mapRect(RectF dst, RectF src) {
        float[] p = {src.left, src.top, src.right, src.top, src.right, src.bottom, src.left, src.bottom};
        mapPoints(p);
        dst.set(Math.min(Math.min(p[0], p[2]), Math.min(p[4], p[6])), Math.min(Math.min(p[1], p[3]), Math.min(p[5], p[7])),
                Math.max(Math.max(p[0], p[2]), Math.max(p[4], p[6])), Math.max(Math.max(p[1], p[3]), Math.max(p[5], p[7])));
        return v[1] == 0 && v[3] == 0;
    }

    public boolean mapRect(RectF rect) { return mapRect(rect, rect); }

    public boolean setRectToRect(RectF src, RectF dst, ScaleToFit stf) {
        if (src.width() == 0 || src.height() == 0) {
            reset();
            return false;
        }
        float sx = dst.width() / src.width();
        float sy = dst.height() / src.height();
        float tx = dst.left - src.left * sx;
        float ty = dst.top - src.top * sy;
        if (stf != ScaleToFit.FILL) {
            float s = Math.min(sx, sy);
            float dx = dst.width() - src.width() * s;
            float dy = dst.height() - src.height() * s;
            float f = stf == ScaleToFit.START ? 0 : stf == ScaleToFit.CENTER ? 0.5f : 1f;
            sx = sy = s;
            tx = dst.left - src.left * s + dx * f;
            ty = dst.top - src.top * s + dy * f;
        }
        reset();
        v[0] = sx;
        v[4] = sy;
        v[2] = tx;
        v[5] = ty;
        return true;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Matrix && Arrays.equals(v, ((Matrix) o).v);
    }

    @Override
    public int hashCode() { return Arrays.hashCode(v); }

    @Override
    public String toString() { return "Matrix" + Arrays.toString(v); }
}
