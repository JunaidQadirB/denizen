package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Draws a bitmap stretched to its bounds; its intrinsic size is the bitmap's,
 * scaled from the bitmap's density to the display's. An android:tint makes the
 * bitmap an alpha mask filled with the tint (how Material's *_mtrl_alpha assets work).
 */
public class BitmapDrawable extends Drawable {
    private Bitmap bitmap;
    private int targetDensity = 160;
    private ColorStateList tint;
    private int tintColor;
    private final RectF dst = new RectF();

    /** Deprecated public API on Android: an empty drawable (no bitmap), sized -1. */
    @Deprecated
    public BitmapDrawable() {}

    public BitmapDrawable(Resources res, Bitmap bitmap) {
        this.bitmap = bitmap;
        if (res != null) {
            targetDensity = res.getDisplayMetrics().densityDpi;
        }
    }

    public final Bitmap getBitmap() { return bitmap; }

    @Deprecated
    public BitmapDrawable(Bitmap bitmap) {
        this(null, bitmap);
    }

    public BitmapDrawable(Resources res, String filepath) {
        this(res, android.graphics.BitmapFactory.decodeFile(filepath));
    }

    public BitmapDrawable(Resources res, java.io.InputStream is) {
        this(res, android.graphics.BitmapFactory.decodeStream(is));
    }

    public void setGravity(int gravity) {}
    public void setAntiAlias(boolean aa) {}
    public void setTileModeXY(Object xmode, Object ymode) {}
    public void setTargetDensity(int density) { targetDensity = density; }
    public void setTargetDensity(android.util.DisplayMetrics metrics) { targetDensity = metrics.densityDpi; }
    public final android.graphics.Paint getPaint() { return new android.graphics.Paint(); }

    @Override
    public int getIntrinsicWidth() {
        return bitmap == null ? -1 : bitmap.getScaledWidth(targetDensity);
    }

    @Override
    public int getIntrinsicHeight() {
        return bitmap == null ? -1 : bitmap.getScaledHeight(targetDensity);
    }

    @Override
    public void setTintList(ColorStateList tint) {
        if (sameTint(this.tint, tint)) return;
        this.tint = tint;
        updateTint(getState());
        invalidateSelf();
    }

    @Override
    public boolean isStateful() {
        return tint != null && tint.isStateful();
    }

    @Override
    protected boolean onStateChange(int[] state) {
        return updateTint(state);
    }

    private boolean updateTint(int[] state) {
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
        dst.set(getBounds().left, getBounds().top, getBounds().right, getBounds().bottom);
        canvas.drawBitmapTinted(bitmap, null, dst, getAlpha(), tint == null ? 0 : tintColor, tintMode());
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        targetDensity = r.getDisplayMetrics().densityDpi;
        int[] ids = {Attrs.src, Attrs.tint, Attrs.alpha};  // sorted
        TypedArray a = obtain(r, theme, attrs, ids);
        Drawable src = a.getDrawable(0);
        if (src instanceof BitmapDrawable) {
            bitmap = ((BitmapDrawable) src).bitmap;
        }
        ColorStateList t = a.getColorStateList(1);
        if (t != null) {
            setTintList(t);
        }
        setAlpha(Math.round(a.getFloat(2, 1f) * 255));
        skipChildren(parser);
    }

    @Override
    public ConstantState getConstantState() {
        final Bitmap b = bitmap;
        final int density = targetDensity;
        final ColorStateList t = tint;
        return new ConstantState() {
            @Override
            public Drawable newDrawable() {
                BitmapDrawable d = new BitmapDrawable();
                d.bitmap = b;
                d.targetDensity = density;
                if (t != null) d.setTintList(t);
                return d;
            }
        };
    }

    /** Bitmaps may be transparent anywhere, so they cast no shadow. */
    @Override
    public void getOutline(android.graphics.Outline outline) {
        outline.setEmpty();
    }
}
