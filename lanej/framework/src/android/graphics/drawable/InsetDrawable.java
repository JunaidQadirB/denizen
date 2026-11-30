package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Draws another drawable inset by fixed distances (or fractions of its bounds); the insets add
 * to its padding. A DrawableWrapper, as on Android: Material's code calls DrawableWrapper's
 * methods on an InsetDrawable, which the verifier rejects otherwise.
 */
public class InsetDrawable extends DrawableWrapper {
    private static final int[] ATTRS = {Attrs.drawable, Attrs.insetLeft, Attrs.insetRight,
            Attrs.insetTop, Attrs.insetBottom, Attrs.inset};  // sorted

    private final Rect insets = new Rect();
    private float fracLeft, fracTop, fracRight, fracBottom;  // of the bounds, added to insets

    InsetDrawable() {
        super(null);
    }

    public InsetDrawable(Drawable drawable, int left, int top, int right, int bottom) {
        super(null);
        insets.set(left, top, right, bottom);
        setDrawable(drawable);
    }

    public InsetDrawable(Drawable drawable, int inset) {
        this(drawable, inset, inset, inset, inset);
    }

    public InsetDrawable(Drawable drawable, float left, float top, float right, float bottom) {
        super(null);
        fracLeft = left;
        fracTop = top;
        fracRight = right;
        fracBottom = bottom;
        setDrawable(drawable);
    }

    public InsetDrawable(Drawable drawable, float inset) {
        this(drawable, inset, inset, inset, inset);
    }

    @Override
    public void setDrawable(Drawable d) {
        super.setDrawable(d);
        onBoundsChange(getBounds());
    }

    private void currentInsets(Rect out) {
        Rect b = getBounds();
        out.set(insets.left + (int) (fracLeft * b.width()), insets.top + (int) (fracTop * b.height()),
                insets.right + (int) (fracRight * b.width()), insets.bottom + (int) (fracBottom * b.height()));
    }

    @Override
    protected void onBoundsChange(Rect b) {
        Drawable d = getDrawable();
        if (d == null) return;
        Rect in = new Rect();
        currentInsets(in);
        d.setBounds(b.left + in.left, b.top + in.top, b.right - in.right, b.bottom - in.bottom);
    }

    @Override
    public boolean getPadding(Rect padding) {
        Drawable d = getDrawable();
        boolean has = d != null && d.getPadding(padding);
        if (!has) padding.set(0, 0, 0, 0);
        Rect in = new Rect();
        currentInsets(in);
        padding.left += in.left;
        padding.top += in.top;
        padding.right += in.right;
        padding.bottom += in.bottom;
        return true;
    }

    @Override
    public int getIntrinsicWidth() {
        Drawable d = getDrawable();
        int w = d == null ? -1 : d.getIntrinsicWidth();
        if (w < 0) return -1;
        float frac = fracLeft + fracRight;
        return (int) ((w + insets.left + insets.right) / (frac < 1 ? 1 - frac : 1));
    }

    @Override
    public int getIntrinsicHeight() {
        Drawable d = getDrawable();
        int h = d == null ? -1 : d.getIntrinsicHeight();
        if (h < 0) return -1;
        float frac = fracTop + fracBottom;
        return (int) ((h + insets.top + insets.bottom) / (frac < 1 ? 1 - frac : 1));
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

    @Override public void scheduleDrawable(Drawable who, Runnable what, long when) {}
    @Override public void unscheduleDrawable(Drawable who, Runnable what) {}
}
