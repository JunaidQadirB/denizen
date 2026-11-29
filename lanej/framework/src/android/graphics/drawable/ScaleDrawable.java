package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.Gravity;
import java.io.IOException;
import java.util.Arrays;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Draws another drawable shrunk by level: at level L, (1 - scale * (1 - L/10000)) of its size. */
public class ScaleDrawable extends DrawableWrapper {
    private static final int MAX_LEVEL = 10000;
    private static final int[] ATTRS = sortedAttrs(Attrs.scaleWidth, Attrs.scaleHeight, Attrs.scaleGravity, Attrs.drawable);

    private float mScaleWidth = -1f;
    private float mScaleHeight = -1f;
    private int mGravity = Gravity.LEFT;
    private final Rect mTmp = new Rect();

    ScaleDrawable() {
        super(null);
    }

    public ScaleDrawable(Drawable drawable, int gravity, float scaleWidth, float scaleHeight) {
        super(drawable);
        mGravity = gravity;
        mScaleWidth = scaleWidth;
        mScaleHeight = scaleHeight;
    }

    private static int[] sortedAttrs(int... ids) {
        int[] s = ids.clone();
        Arrays.sort(s);
        return s;
    }

    private static int at(int attr) {
        return Arrays.binarySearch(ATTRS, attr);
    }

    private static float percent(TypedArray a, int index) {
        String s = a.getString(index);
        if (s == null || !s.endsWith("%")) return -1f;
        try {
            return Float.parseFloat(s.substring(0, s.length() - 1)) / 100f;
        } catch (NumberFormatException e) {
            return -1f;
        }
    }

    @Override
    protected boolean onLevelChange(int level) {
        super.onLevelChange(level);
        onBoundsChange(getBounds());
        invalidateSelf();
        return true;
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        Drawable d = getDrawable();
        if (d == null) return;
        int level = getLevel();
        int w = bounds.width();
        int h = bounds.height();
        if (mScaleWidth > 0) w -= (int) (w * (MAX_LEVEL - level) * mScaleWidth / MAX_LEVEL);
        if (mScaleHeight > 0) h -= (int) (h * (MAX_LEVEL - level) * mScaleHeight / MAX_LEVEL);
        Gravity.apply(mGravity, w, h, bounds, mTmp);
        d.setBounds(mTmp);
    }

    @Override
    public void draw(android.graphics.Canvas canvas) {
        Drawable d = getDrawable();
        if (d != null && getLevel() != 0) d.draw(canvas);
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, ATTRS);
        mScaleWidth = percent(a, at(Attrs.scaleWidth));
        mScaleHeight = percent(a, at(Attrs.scaleHeight));
        mGravity = a.getInt(at(Attrs.scaleGravity), Gravity.LEFT);
        setDrawable(itemDrawable(r, parser, a, at(Attrs.drawable), theme));
    }
}
