package android.graphics;

/**
 * A drawing surface backed by a Core Graphics context owned by the window.
 * Coordinates are top-left origin, y down, in points; translate() and
 * save()/restore() map to the CGContext's transform stack.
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

    public void translate(float dx, float dy) {
        nativeTranslate(context, dx, dy);
    }

    public boolean clipRect(float left, float top, float right, float bottom) {
        nativeClipRect(context, left, top, right, bottom);
        return true;
    }

    public void drawColor(int color) {
        nativeDrawColor(context, color);
    }

    public void drawRect(float left, float top, float right, float bottom, Paint paint) {
        nativeDrawRect(context, left, top, right, bottom, paint.getColor());
    }

    public void drawRect(Rect r, Paint paint) {
        drawRect(r.left, r.top, r.right, r.bottom, paint);
    }

    /** Draws text with its baseline at y, as Android does. */
    public void drawText(String text, float x, float y, Paint paint) {
        nativeDrawText(context, text, x, y, paint.getTextSize(), paint.getTypefaceStyle(),
                paint.getColor());
    }

    private static native void nativeSave(long ctx);
    private static native void nativeRestore(long ctx);
    private static native void nativeTranslate(long ctx, float dx, float dy);
    private static native void nativeClipRect(long ctx, float l, float t, float r, float b);
    private static native void nativeDrawColor(long ctx, int color);
    private static native void nativeDrawRect(long ctx, float l, float t, float r, float b, int color);
    private static native void nativeDrawText(long ctx, String text, float x, float y, float size,
            int style, int color);
}
