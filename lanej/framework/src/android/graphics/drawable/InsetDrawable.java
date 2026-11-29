package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Draws another drawable inset by fixed distances; the insets add to its padding. */
public class InsetDrawable extends Drawable implements Drawable.Callback {
    private static final int[] ATTRS = {Attrs.drawable, Attrs.insetLeft, Attrs.insetRight,
            Attrs.insetTop, Attrs.insetBottom, Attrs.inset};  // sorted

    private Drawable drawable;
    private final Rect insets = new Rect();

    InsetDrawable() {}

    public InsetDrawable(Drawable drawable, int left, int top, int right, int bottom) {
        setDrawable(drawable);
        insets.set(left, top, right, bottom);
    }

    public InsetDrawable(Drawable drawable, int inset) {
        this(drawable, inset, inset, inset, inset);
    }

    public Drawable getDrawable() { return drawable; }

    public void setDrawable(Drawable d) {
        if (drawable != null) drawable.setCallback(null);
        drawable = d;
        if (d != null) d.setCallback(this);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        if (drawable != null) {
            drawable.setBounds(b.left + insets.left, b.top + insets.top, b.right - insets.right,
                    b.bottom - insets.bottom);
        }
    }

    @Override
    public void draw(Canvas canvas) {
        if (drawable != null) drawable.draw(canvas);
    }

    @Override
    public boolean getPadding(Rect padding) {
        boolean has = drawable != null && drawable.getPadding(padding);
        if (!has) padding.set(0, 0, 0, 0);
        padding.left += insets.left;
        padding.top += insets.top;
        padding.right += insets.right;
        padding.bottom += insets.bottom;
        return true;
    }

    @Override
    public int getIntrinsicWidth() {
        int w = drawable == null ? -1 : drawable.getIntrinsicWidth();
        return w < 0 ? -1 : w + insets.left + insets.right;
    }

    @Override
    public int getIntrinsicHeight() {
        int h = drawable == null ? -1 : drawable.getIntrinsicHeight();
        return h < 0 ? -1 : h + insets.top + insets.bottom;
    }

    @Override public boolean isStateful() { return drawable != null && drawable.isStateful(); }

    @Override
    protected boolean onStateChange(int[] state) {
        return drawable != null && drawable.setState(state);
    }

    @Override
    public void setAlpha(int alpha) {
        super.setAlpha(alpha);
        if (drawable != null) drawable.setAlpha(alpha);
    }

    @Override
    public void setTintList(ColorStateList tint) {
        if (drawable != null) drawable.setTintList(tint);
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, ATTRS);
        int all = a.getDimensionPixelOffset(5, 0);
        insets.set(a.getDimensionPixelOffset(1, all), a.getDimensionPixelOffset(3, all),
                a.getDimensionPixelOffset(2, all), a.getDimensionPixelOffset(4, all));
        setDrawable(itemDrawable(r, parser, a, 0, theme));
    }

    @Override public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    @Override public void scheduleDrawable(Drawable who, Runnable what, long when) {}
    @Override public void unscheduleDrawable(Drawable who, Runnable what) {}

    @Override
    public void getOutline(android.graphics.Outline outline) {
        if (drawable != null) drawable.getOutline(outline);
        else outline.setEmpty();
    }
}
