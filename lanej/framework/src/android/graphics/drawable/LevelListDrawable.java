package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Shows the first child whose [minLevel, maxLevel] holds the current level (a <level-list>). */
public class LevelListDrawable extends DrawableContainer {
    private static final int[] ATTRS = sortedAttrs(Attrs.minLevel, Attrs.maxLevel, Attrs.drawable);

    private final List<int[]> mRanges = new ArrayList<>();
    private final List<Drawable> mDrawables = new ArrayList<>();
    private int mCurrent = -1;

    public LevelListDrawable() {}

    private static int[] sortedAttrs(int... ids) {
        int[] s = ids.clone();
        Arrays.sort(s);
        return s;
    }

    private static int at(int attr) {
        return Arrays.binarySearch(ATTRS, attr);
    }

    public void addLevel(int low, int high, Drawable drawable) {
        mRanges.add(new int[] {low, high});
        mDrawables.add(drawable);
        if (drawable != null) drawable.setCallback(this);
        onLevelChange(getLevel());
    }

    @Override
    public Drawable getCurrent() {
        return mCurrent >= 0 ? mDrawables.get(mCurrent) : null;
    }

    @Override
    Drawable[] children() { return mDrawables.toArray(new Drawable[0]); }

    @Override
    protected boolean onLevelChange(int level) {
        int pick = -1;
        for (int i = 0; i < mRanges.size(); i++) {
            if (level >= mRanges.get(i)[0] && level <= mRanges.get(i)[1]) {
                pick = i;
                break;
            }
        }
        boolean changed = pick != mCurrent;
        mCurrent = pick;
        Drawable d = getCurrent();
        if (d != null) {
            d.setBounds(getBounds());
            d.setState(getState());
        }
        if (changed) invalidateSelf();
        return changed;
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        Drawable d = getCurrent();
        if (d != null) d.setBounds(bounds);
    }

    @Override
    public void draw(Canvas canvas) {
        Drawable d = getCurrent();
        if (d != null) d.draw(canvas);
    }

    @Override public int getIntrinsicWidth() { Drawable d = getCurrent(); return d != null ? d.getIntrinsicWidth() : -1; }
    @Override public int getIntrinsicHeight() { Drawable d = getCurrent(); return d != null ? d.getIntrinsicHeight() : -1; }
    @Override public boolean isStateful() { Drawable d = getCurrent(); return d != null && d.isStateful(); }
    @Override protected boolean onStateChange(int[] state) { Drawable d = getCurrent(); return d != null && d.setState(state); }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type != XmlPullParser.START_TAG) continue;
            if (!"item".equals(parser.getName())) {
                skipChildren(parser);
                continue;
            }
            TypedArray a = obtain(r, theme, attrs, ATTRS);
            int low = a.getInt(at(Attrs.minLevel), 0);
            int high = a.getInt(at(Attrs.maxLevel), 0);
            Drawable d = itemDrawable(r, parser, a, at(Attrs.drawable), theme);
            mRanges.add(new int[] {low, high});
            mDrawables.add(d);
            if (d != null) d.setCallback(this);
        }
        onLevelChange(getLevel());
    }

    @Override public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    @Override public void scheduleDrawable(Drawable who, Runnable what, long when) {}
    @Override public void unscheduleDrawable(Drawable who, Runnable what) {}

    @Override
    public void getOutline(android.graphics.Outline outline) {
        Drawable d = getCurrent();
        if (d != null) d.getOutline(outline);
        else outline.setEmpty();
    }
}
