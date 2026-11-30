package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.NinePatchChunk;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * A 9-patch: corners keep their size, edges and centre stretch. Uses the first
 * stretchable region on each axis (what nearly every 9-patch has); padding
 * comes from the chunk, scaled to the display density.
 */
public class NinePatchDrawable extends Drawable {
    private Bitmap bitmap;
    private NinePatchChunk chunk;
    private int targetDensity = 160;
    private ColorStateList tint;
    private int tintColor;

    NinePatchDrawable() {}

    public NinePatchDrawable(Resources res, Bitmap bitmap, NinePatchChunk chunk) {
        this.bitmap = bitmap;
        this.chunk = chunk;
        if (res != null) {
            targetDensity = res.getDisplayMetrics().densityDpi;
        }
    }

    private int scaled(int v) {
        int sd = bitmap.getDensity();
        return sd == 0 || sd == targetDensity ? v : (v * targetDensity + (sd >> 1)) / sd;
    }

    @Override
    public int getIntrinsicWidth() { return bitmap == null ? -1 : bitmap.getScaledWidth(targetDensity); }

    @Override
    public int getIntrinsicHeight() { return bitmap == null ? -1 : bitmap.getScaledHeight(targetDensity); }

    @Override
    public boolean getPadding(Rect padding) {
        if (chunk == null) {
            return super.getPadding(padding);
        }
        padding.set(scaled(chunk.padding.left), scaled(chunk.padding.top),
                scaled(chunk.padding.right), scaled(chunk.padding.bottom));
        return true;
    }

    @Override
    public void setTintList(ColorStateList tint) {
        if (sameTint(this.tint, tint)) return;
        this.tint = tint;
        onStateChange(getState());
        invalidateSelf();
    }

    @Override
    public boolean isStateful() { return tint != null && tint.isStateful(); }

    @Override
    protected boolean onStateChange(int[] state) {
        int c = tint == null ? 0 : tint.getColorForState(state, tint.getDefaultColor());
        boolean changed = c != tintColor;
        tintColor = c;
        return changed;
    }

    @Override
    public void draw(Canvas canvas) {
        if (bitmap == null) {
            return;
        }
        Rect b = getBounds();
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        // Source split points (bitmap pixels) and destination split points (display pixels).
        int sx0 = chunk != null && chunk.xDivs.length >= 2 ? chunk.xDivs[0] : 0;
        int sx1 = chunk != null && chunk.xDivs.length >= 2 ? chunk.xDivs[1] : w;
        int sy0 = chunk != null && chunk.yDivs.length >= 2 ? chunk.yDivs[0] : 0;
        int sy1 = chunk != null && chunk.yDivs.length >= 2 ? chunk.yDivs[1] : h;
        float left = scaled(sx0);
        float right = scaled(w - sx1);
        float top = scaled(sy0);
        float bottom = scaled(h - sy1);
        float[] dx = {b.left, b.left + left, Math.max(b.left + left, b.right - right), b.right};
        float[] dy = {b.top, b.top + top, Math.max(b.top + top, b.bottom - bottom), b.bottom};
        int[] sx = {0, sx0, sx1, w};
        int[] sy = {0, sy0, sy1, h};
        int t = tint == null ? 0 : tintColor;
        Rect src = new Rect();
        RectF dst = new RectF();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                if (sx[col + 1] <= sx[col] || sy[row + 1] <= sy[row]
                        || dx[col + 1] <= dx[col] || dy[row + 1] <= dy[row]) {
                    continue;
                }
                src.set(sx[col], sy[row], sx[col + 1], sy[row + 1]);
                dst.set(dx[col], dy[row], dx[col + 1], dy[row + 1]);
                canvas.drawBitmapTinted(bitmap, src, dst, getAlpha(), t, tintMode());
            }
        }
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        targetDensity = r.getDisplayMetrics().densityDpi;
        TypedArray a = obtain(r, theme, attrs, new int[] {Attrs.src, Attrs.tint, Attrs.alpha, Attrs.tintMode});
        Drawable src = a.getDrawable(0);
        if (src instanceof NinePatchDrawable) {
            bitmap = ((NinePatchDrawable) src).bitmap;
            chunk = ((NinePatchDrawable) src).chunk;
        } else if (src instanceof BitmapDrawable) {
            bitmap = ((BitmapDrawable) src).getBitmap();
        }
        ColorStateList t = a.getColorStateList(1);
        if (t != null) {
            setTintList(t);
        }
        setAlpha(Math.round(a.getFloat(2, 1f) * 255));
        // android:tintMode (attrs.xml values): Material's switch thumb multiplies, keeping its shadow.
        switch (a.getInt(3, -1)) {
            case 9: setTintMode(android.graphics.PorterDuff.Mode.SRC_ATOP); break;
            case 14: setTintMode(android.graphics.PorterDuff.Mode.MULTIPLY); break;
            default: break;  // src_in, the default
        }
        skipChildren(parser);
    }

    @Override
    public ConstantState getConstantState() {
        final Bitmap b = bitmap;
        final NinePatchChunk c = chunk;
        final int density = targetDensity;
        return new ConstantState() {
            @Override
            public Drawable newDrawable() {
                NinePatchDrawable d = new NinePatchDrawable();
                d.bitmap = b;
                d.chunk = c;
                d.targetDensity = density;
                return d;
            }
        };
    }

    /** Nine-patch backgrounds carry their own shadow; they cast none. */
    @Override
    public void getOutline(android.graphics.Outline outline) {
        outline.setEmpty();
    }
}
