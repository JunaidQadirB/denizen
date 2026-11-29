package android.graphics;

/**
 * A drawing surface backed by a Core Graphics context owned by the window.
 * Coordinates are Android pixels, top-left origin, y down; the launcher maps
 * them onto points (one point is density/160 pixels). translate(), scale()
 * and save()/restore() map onto the CGContext's transform stack.
 */
public class Canvas {
    private final long context;  // CGContextRef, valid only during a draw pass
    private int saveCount;

    /** A canvas drawing into a mutable bitmap. */
    public Canvas(Bitmap bitmap) {
        this.context = bitmap.contextHandle();
        this.mBitmapWidth = bitmap.getWidth();
        this.mBitmapHeight = bitmap.getHeight();
    }

    private int mBitmapWidth;
    private int mBitmapHeight;

    public int getWidth() { return mBitmapWidth; }
    public int getHeight() { return mBitmapHeight; }
    public boolean isHardwareAccelerated() { return false; }
    public void setDensity(int density) {}
    public int getDensity() { return 0; }

    /** @hide Created by ViewRootImpl for one draw pass. */
    public Canvas(long cgContext) {
        this.context = cgContext;
    }

    public int save() {
        nativeSave(context);
        return ++saveCount;
    }

    public void restore() {
        if (saveCount == 0) {
            throw new IllegalStateException("Underflow in restore");
        }
        saveCount--;
        nativeRestore(context);
    }

    public int getSaveCount() { return saveCount; }

    public void restoreToCount(int count) {
        while (saveCount > Math.max(0, count - 1)) {
            restore();
        }
    }

    /** @hide Draws what follows, up to endAlphaLayer, as one group at the given opacity. */
    public void beginAlphaLayer(float alpha) {
        nativeBeginLayer(context, alpha);
    }

    /** @hide */
    public void endAlphaLayer() {
        nativeEndLayer(context);
    }

    public int saveLayerAlpha(float left, float top, float right, float bottom, int alpha) {
        int count = save();
        clipRect(left, top, right, bottom);
        return count;
    }

    public int saveLayer(float left, float top, float right, float bottom, Paint paint) {
        return save();
    }

    public void translate(float dx, float dy) {
        nativeTranslate(context, dx, dy);
    }

    public void scale(float sx, float sy) {
        nativeScale(context, sx, sy);
    }

    public void scale(float sx, float sy, float px, float py) {
        translate(px, py);
        scale(sx, sy);
        translate(-px, -py);
    }

    public void rotate(float degrees) {
        nativeRotate(context, (float) Math.toRadians(degrees));
    }

    public void rotate(float degrees, float px, float py) {
        translate(px, py);
        rotate(degrees);
        translate(-px, -py);
    }

    /** Applies matrix's affine part to the current transform. */
    public void concat(Matrix matrix) {
        if (matrix == null || matrix.isIdentity()) return;
        float[] v = matrix.v;
        nativeConcat(context, v[Matrix.MSCALE_X], v[Matrix.MSKEW_Y], v[Matrix.MSKEW_X],
                v[Matrix.MSCALE_Y], v[Matrix.MTRANS_X], v[Matrix.MTRANS_Y]);
    }

    public boolean clipPath(Path path) {
        nativeClipPath(context, path.verbArray(), path.pointArray(), fillTypeCode(path));
        return true;
    }

    public void drawPath(Path path, Paint paint) {
        if (path.isEmpty()) return;
        int style = paint.getStyle() == Paint.Style.STROKE ? 1
                : paint.getStyle() == Paint.Style.FILL_AND_STROKE ? 2 : 0;
        nativeDrawPath(context, path.verbArray(), path.pointArray(), fillTypeCode(path),
                paint.getColor(), style, paint.getStrokeWidth(), paint.getStrokeCap().ordinal(),
                paint.getStrokeJoin().ordinal(), paint.getStrokeMiter());
    }

    private static int fillTypeCode(Path path) {
        Path.FillType t = path.getFillType();
        return t == Path.FillType.EVEN_ODD || t == Path.FillType.INVERSE_EVEN_ODD ? 1 : 0;
    }

    public boolean clipRect(float left, float top, float right, float bottom) {
        nativeClipRect(context, left, top, right, bottom);
        return true;
    }

    public boolean clipRect(int left, int top, int right, int bottom) {
        return clipRect((float) left, (float) top, (float) right, (float) bottom);
    }

    public boolean clipRect(RectF r) {
        return clipRect(r.left, r.top, r.right, r.bottom);
    }

    public boolean clipRect(Rect r) {
        return clipRect(r.left, r.top, r.right, r.bottom);
    }

    /**
     * Fills the clip with color, composited by mode. CLEAR makes the pixels transparent: native
     * overlays (WebView) use it to open a hole in the window's tiles for the NSView behind them.
     */
    public void drawColor(int color, PorterDuff.Mode mode) {
        nativeDrawColorMode(context, color, mode.ordinal());
    }

    public void drawColor(int color) {
        nativeDrawColor(context, color);
    }

    public void drawRect(float left, float top, float right, float bottom, Paint paint) {
        nativeDrawRoundRect(context, left, top, right, bottom, 0, 0, paint.getColor(),
                styleCode(paint), paint.getStrokeWidth());
    }

    public void drawRect(Rect r, Paint paint) {
        drawRect(r.left, r.top, r.right, r.bottom, paint);
    }

    public void drawRect(RectF r, Paint paint) {
        drawRect(r.left, r.top, r.right, r.bottom, paint);
    }

    public void drawRoundRect(RectF r, float rx, float ry, Paint paint) {
        drawRoundRect(r.left, r.top, r.right, r.bottom, rx, ry, paint);
    }

    public void drawRoundRect(float left, float top, float right, float bottom, float rx, float ry,
            Paint paint) {
        nativeDrawRoundRect(context, left, top, right, bottom, rx, ry, paint.getColor(),
                styleCode(paint), paint.getStrokeWidth());
    }

    public void drawOval(RectF r, Paint paint) {
        nativeDrawOval(context, r.left, r.top, r.right, r.bottom, paint.getColor(), styleCode(paint),
                paint.getStrokeWidth());
    }

    public void drawCircle(float cx, float cy, float radius, Paint paint) {
        nativeDrawOval(context, cx - radius, cy - radius, cx + radius, cy + radius, paint.getColor(),
                styleCode(paint), paint.getStrokeWidth());
    }

    public void drawLine(float startX, float startY, float stopX, float stopY, Paint paint) {
        nativeDrawLine(context, startX, startY, stopX, stopY, paint.getColor(),
                Math.max(1f, paint.getStrokeWidth()));
    }

    /** Draws text with its baseline at y, aligned at x by the paint's text alignment. */
    public void drawText(String text, float x, float y, Paint paint) {
        if (paint.getTextAlign() != Paint.Align.LEFT) {
            float w = paint.measureText(text);
            x -= paint.getTextAlign() == Paint.Align.CENTER ? w / 2 : w;
        }
        nativeDrawText(context, text, x, y, paint.getTextSize(), paint.getTypefaceStyle(),
                paint.getColor());
    }

    public void drawText(CharSequence text, int start, int end, float x, float y, Paint paint) {
        drawText(text.subSequence(start, end).toString(), x, y, paint);
    }

    public void drawBitmap(Bitmap bitmap, float left, float top, Paint paint) {
        drawBitmap(bitmap, null, new RectF(left, top, left + bitmap.getWidth(),
                top + bitmap.getHeight()), paint);
    }

    public void drawBitmap(Bitmap bitmap, Rect src, Rect dst, Paint paint) {
        drawBitmap(bitmap, src, new RectF(dst), paint);
    }

    public void drawBitmap(Bitmap bitmap, Rect src, RectF dst, Paint paint) {
        drawBitmapTinted(bitmap, src, dst, paint == null ? 255 : paint.getAlpha(), 0);
    }

    /**
     * @hide Draws a bitmap; with a non-zero tint the bitmap is an alpha mask
     * filled with the tint color (Android's SRC_IN tint on alpha-only assets).
     */
    public void drawBitmapTinted(Bitmap bitmap, Rect src, RectF dst, int alpha, int tint) {
        drawBitmapTinted(bitmap, src, dst, alpha, tint, PorterDuff.Mode.SRC_IN);
    }

    /** @hide As above, blending the tint by mode: SRC_IN (fill the alpha), MULTIPLY or SRC_ATOP. */
    public void drawBitmapTinted(Bitmap bitmap, Rect src, RectF dst, int alpha, int tint, PorterDuff.Mode mode) {
        int sl = src == null ? 0 : src.left;
        int st = src == null ? 0 : src.top;
        int sr = src == null ? bitmap.getWidth() : src.right;
        int sb = src == null ? bitmap.getHeight() : src.bottom;
        nativeDrawBitmap(context, bitmap.nativeHandle(), sl, st, sr, sb, dst.left, dst.top,
                dst.right, dst.bottom, alpha, tint, tintModeCode(mode));
    }

    private static int styleCode(Paint paint) {
        return paint.getStyle() == Paint.Style.STROKE ? 1 : 0;
    }

    private static native void nativeSave(long ctx);
    private static native void nativeRestore(long ctx);
    private static native void nativeTranslate(long ctx, float dx, float dy);
    private static native void nativeScale(long ctx, float sx, float sy);
    public enum EdgeType { BW, AA }

    /** True when nothing drawn inside the rect (current coordinates) could show through the clip. */
    public boolean quickReject(float left, float top, float right, float bottom) {
        return nativeQuickReject(context, left, top, right, bottom);
    }

    public boolean quickReject(float left, float top, float right, float bottom, EdgeType type) {
        return quickReject(left, top, right, bottom);
    }

    public boolean quickReject(RectF rect) {
        return quickReject(rect.left, rect.top, rect.right, rect.bottom);
    }

    public boolean quickReject(RectF rect, EdgeType type) {
        return quickReject(rect);
    }

    /** The clip's bounds in current coordinates, rounded out; false when the clip is empty. */
    public boolean getClipBounds(Rect bounds) {
        float[] b = new float[4];
        nativeGetClipBounds(context, b);
        bounds.set((int) Math.floor(b[0]), (int) Math.floor(b[1]), (int) Math.ceil(b[2]), (int) Math.ceil(b[3]));
        return !bounds.isEmpty();
    }

    public final Rect getClipBounds() {
        Rect r = new Rect();
        getClipBounds(r);
        return r;
    }

    private static native boolean nativeQuickReject(long ctx, float l, float t, float r, float b);
    private static native void nativeGetClipBounds(long ctx, float[] out);

    private static native void nativeClipRect(long ctx, float l, float t, float r, float b);
    private static native void nativeRotate(long ctx, float radians);
    private static native void nativeBeginLayer(long ctx, float alpha);
    private static native void nativeEndLayer(long ctx);
    private static native void nativeConcat(long ctx, float a, float b, float c, float d, float tx,
            float ty);
    private static native void nativeClipPath(long ctx, int[] verbs, float[] points, int fillType);
    private static native void nativeDrawPath(long ctx, int[] verbs, float[] points, int fillType,
            int color, int style, float strokeWidth, int cap, int join, float miter);
    private static native void nativeDrawColor(long ctx, int color);
    private static native void nativeDrawColorMode(long ctx, int color, int porterDuffMode);
    /** @hide Fills the clip with a gradient: type 0 linear (x0,y0)->(x1,y1), 1 radial at (x0,y0). */
    public void drawGradient(int type, float x0, float y0, float x1, float y1, float radius, int[] colors, float[] positions) {
        nativeDrawGradient(context, type, x0, y0, x1, y1, radius, colors, positions);
    }

    /** @hide The shadow of an outline raised by elevation pixels, drawn outside the outline. */
    public void drawShadow(float l, float t, float r, float b, float radius, float elevation, float alpha) {
        nativeDrawShadow(context, l, t, r, b, radius, elevation, alpha);
    }

    private static native void nativeDrawShadow(long ctx, float l, float t, float r, float b, float radius,
            float elevation, float alpha);
    private static native void nativeDrawGradient(long ctx, int type, float x0, float y0, float x1, float y1,
            float radius, int[] colors, float[] positions);
    private static native void nativeDrawRoundRect(long ctx, float l, float t, float r, float b,
            float rx, float ry, int color, int style, float strokeWidth);
    private static native void nativeDrawOval(long ctx, float l, float t, float r, float b,
            int color, int style, float strokeWidth);
    private static native void nativeDrawLine(long ctx, float x0, float y0, float x1, float y1,
            int color, float width);
    private static native void nativeDrawText(long ctx, String text, float x, float y, float size,
            int style, int color);
    private static int tintModeCode(PorterDuff.Mode mode) {
        if (mode == PorterDuff.Mode.MULTIPLY) return 1;
        if (mode == PorterDuff.Mode.SRC_ATOP) return 2;
        return 0;
    }

    private static native void nativeDrawBitmap(long ctx, long image, int sl, int st, int sr,
            int sb, float dl, float dt, float dr, float db, int alpha, int tint, int tintMode);
}
