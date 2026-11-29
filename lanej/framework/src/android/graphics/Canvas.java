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

    public void translate(float dx, float dy) {
        nativeTranslate(context, dx, dy);
    }

    public void scale(float sx, float sy) {
        nativeScale(context, sx, sy);
    }

    public boolean clipRect(float left, float top, float right, float bottom) {
        nativeClipRect(context, left, top, right, bottom);
        return true;
    }

    public boolean clipRect(Rect r) {
        return clipRect(r.left, r.top, r.right, r.bottom);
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
        int sl = src == null ? 0 : src.left;
        int st = src == null ? 0 : src.top;
        int sr = src == null ? bitmap.getWidth() : src.right;
        int sb = src == null ? bitmap.getHeight() : src.bottom;
        nativeDrawBitmap(context, bitmap.nativeHandle(), sl, st, sr, sb, dst.left, dst.top,
                dst.right, dst.bottom, alpha, tint);
    }

    private static int styleCode(Paint paint) {
        return paint.getStyle() == Paint.Style.STROKE ? 1 : 0;
    }

    private static native void nativeSave(long ctx);
    private static native void nativeRestore(long ctx);
    private static native void nativeTranslate(long ctx, float dx, float dy);
    private static native void nativeScale(long ctx, float sx, float sy);
    private static native void nativeClipRect(long ctx, float l, float t, float r, float b);
    private static native void nativeDrawColor(long ctx, int color);
    private static native void nativeDrawRoundRect(long ctx, float l, float t, float r, float b,
            float rx, float ry, int color, int style, float strokeWidth);
    private static native void nativeDrawOval(long ctx, float l, float t, float r, float b,
            int color, int style, float strokeWidth);
    private static native void nativeDrawLine(long ctx, float x0, float y0, float x1, float y1,
            int color, float width);
    private static native void nativeDrawText(long ctx, String text, float x, float y, float size,
            int style, int color);
    private static native void nativeDrawBitmap(long ctx, long image, int sl, int st, int sr,
            int sb, float dl, float dt, float dr, float db, int alpha, int tint);
}
