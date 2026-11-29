package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.Gravity;
import java.io.IOException;
import java.util.Arrays;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Shows level/10000 of another drawable, cut from the gravity side (a progress bar's fill). */
public class ClipDrawable extends DrawableWrapper {
    public static final int HORIZONTAL = 1;
    public static final int VERTICAL = 2;
    private static final int MAX_LEVEL = 10000;
    private static final int[] ATTRS = sortedAttrs(Attrs.clipOrientation, Attrs.gravity, Attrs.drawable);

    private int mGravity = Gravity.LEFT;
    private int mOrientation = HORIZONTAL;
    private final Rect mTmp = new Rect();

    ClipDrawable() {
        super(null);
    }

    public ClipDrawable(Drawable drawable, int gravity, int orientation) {
        super(drawable);
        mGravity = gravity;
        mOrientation = orientation;
    }

    private static int[] sortedAttrs(int... ids) {
        int[] s = ids.clone();
        Arrays.sort(s);
        return s;
    }

    private static int at(int attr) {
        return Arrays.binarySearch(ATTRS, attr);
    }

    @Override
    protected boolean onLevelChange(int level) {
        super.onLevelChange(level);
        invalidateSelf();
        return true;
    }

    @Override
    public void draw(Canvas canvas) {
        Drawable d = getDrawable();
        if (d == null || getLevel() == 0) return;
        Rect b = getBounds();
        int level = getLevel();
        int w = b.width();
        int h = b.height();
        if ((mOrientation & HORIZONTAL) != 0) w = w * level / MAX_LEVEL;
        if ((mOrientation & VERTICAL) != 0) h = h * level / MAX_LEVEL;
        Gravity.apply(mGravity, w, h, b, mTmp);
        if (w > 0 && h > 0) {
            canvas.save();
            canvas.clipRect(mTmp);
            d.draw(canvas);
            canvas.restore();
        }
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, ATTRS);
        mOrientation = a.getInt(at(Attrs.clipOrientation), HORIZONTAL);
        mGravity = a.getInt(at(Attrs.gravity), Gravity.LEFT);
        setDrawable(itemDrawable(r, parser, a, at(Attrs.drawable), theme));
    }
}
