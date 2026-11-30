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
 * Draws another drawable inset by fixed distances; the insets add to its padding. A
 * DrawableWrapper, as Android's (Material Components casts it to one).
 */
public class InsetDrawable extends DrawableWrapper {
    private static final int[] ATTRS = {Attrs.drawable, Attrs.insetLeft, Attrs.insetRight,
            Attrs.insetTop, Attrs.insetBottom, Attrs.inset};  // sorted

    private final Rect insets = new Rect();

    InsetDrawable() {
        super(null);
    }

    public InsetDrawable(Drawable drawable, int left, int top, int right, int bottom) {
        super(drawable);
        insets.set(left, top, right, bottom);
        onBoundsChange(getBounds());
    }

    public InsetDrawable(Drawable drawable, int inset) {
        this(drawable, inset, inset, inset, inset);
    }

    @Override
    public void setDrawable(Drawable d) {
        super.setDrawable(d);
        onBoundsChange(getBounds());  // the wrapper gave it our whole bounds; inset them
    }

    @Override
    protected void onBoundsChange(Rect b) {
        Drawable d = getDrawable();
        if (d == null) return;
        if (insets == null) {  // DrawableWrapper's constructor, before our fields are set
            d.setBounds(b);
            return;
        }
        d.setBounds(b.left + insets.left, b.top + insets.top, b.right - insets.right, b.bottom - insets.bottom);
    }

    @Override
    public boolean getPadding(Rect padding) {
        Drawable d = getDrawable();
        boolean has = d != null && d.getPadding(padding);
        if (!has) padding.set(0, 0, 0, 0);
        padding.left += insets.left;
        padding.top += insets.top;
        padding.right += insets.right;
        padding.bottom += insets.bottom;
        return true;
    }

    @Override
    public int getIntrinsicWidth() {
        Drawable d = getDrawable();
        int w = d == null ? -1 : d.getIntrinsicWidth();
        return w < 0 ? -1 : w + insets.left + insets.right;
    }

    @Override
    public int getIntrinsicHeight() {
        Drawable d = getDrawable();
        int h = d == null ? -1 : d.getIntrinsicHeight();
        return h < 0 ? -1 : h + insets.top + insets.bottom;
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
}
