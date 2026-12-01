package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.TypedValue;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * An <animated-rotate>: its drawable turns about a pivot in framesCount steps, one every
 * frameDuration ms, while started (an indeterminate spinner), scheduling itself as Android's does.
 */
public class AnimatedRotateDrawable extends DrawableWrapper implements Animatable, Runnable {
    private static final int[] ATTRS = sortedAttrs(Attrs.drawable, Attrs.pivotX, Attrs.pivotY, Attrs.visible);

    private float mPivotX = 0.5f;
    private float mPivotY = 0.5f;
    private boolean mPivotXRel = true;
    private boolean mPivotYRel = true;
    private int mFramesCount = 12;
    private int mFrameDuration = 150;
    private float mCurrentDegrees;
    private float mIncrement = 360.0f / 12;
    private boolean mRunning;

    public AnimatedRotateDrawable() {
        super(null);
    }

    private static int[] sortedAttrs(int... ids) {
        int[] s = ids.clone();
        java.util.Arrays.sort(s);
        return s;
    }

    private static int at(int attr) { return java.util.Arrays.binarySearch(ATTRS, attr); }

    @Override
    public void draw(Canvas canvas) {
        Drawable d = getDrawable();
        if (d == null) return;
        Rect bounds = d.getBounds();
        int w = bounds.right - bounds.left;
        int h = bounds.bottom - bounds.top;
        float px = mPivotXRel ? (w * mPivotX) : mPivotX;
        float py = mPivotYRel ? (h * mPivotY) : mPivotY;
        int saveCount = canvas.save();
        canvas.rotate(mCurrentDegrees, px + bounds.left, py + bounds.top);
        d.draw(canvas);
        canvas.restoreToCount(saveCount);
    }

    @Override
    public void start() {
        if (!mRunning) {
            mRunning = true;
            nextFrame();
        }
    }

    @Override
    public void stop() {
        mRunning = false;
        unscheduleSelf(this);
    }

    @Override
    public boolean isRunning() { return mRunning; }

    private void nextFrame() {
        unscheduleSelf(this);
        scheduleSelf(this, SystemClock.uptimeMillis() + mFrameDuration);
    }

    @Override
    public void run() {
        mCurrentDegrees += mIncrement;
        if (mCurrentDegrees > (360.0f - mIncrement)) mCurrentDegrees = 0.0f;
        invalidateSelf();
        nextFrame();
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        final boolean changed = super.setVisible(visible, restart);
        if (visible) {
            if (changed || restart) {
                mCurrentDegrees = 0.0f;
                if (mRunning) nextFrame();
            }
        } else {
            unscheduleSelf(this);
        }
        return changed;
    }

    public void setFramesCount(int framesCount) {
        mFramesCount = framesCount;
        mIncrement = 360.0f / mFramesCount;
    }

    public void setFramesDuration(int framesDuration) { mFrameDuration = framesDuration; }

    @Override public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    @Override public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    @Override public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, ATTRS);
        TypedValue tv = a.peekValue(at(Attrs.pivotX));
        if (tv != null) {
            mPivotXRel = tv.type == TypedValue.TYPE_FRACTION;
            mPivotX = mPivotXRel ? tv.getFraction(1.0f, 1.0f) : Float.intBitsToFloat(tv.data);
        }
        tv = a.peekValue(at(Attrs.pivotY));
        if (tv != null) {
            mPivotYRel = tv.type == TypedValue.TYPE_FRACTION;
            mPivotY = mPivotYRel ? tv.getFraction(1.0f, 1.0f) : Float.intBitsToFloat(tv.data);
        }
        Drawable d = a.getDrawable(at(Attrs.drawable));
        a.recycle();
        // framesCount and frameDuration are framework-private attributes: read by name.
        for (int i = 0, n = attrs.getAttributeCount(); i < n; i++) {
            String name = attrs.getAttributeName(i);
            if ("framesCount".equals(name)) setFramesCount(Math.max(1, attrs.getAttributeIntValue(i, 12)));
            else if ("frameDuration".equals(name)) setFramesDuration(attrs.getAttributeIntValue(i, 150));
        }
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type == XmlPullParser.START_TAG) {
                if (d == null) d = createFromXmlInner(r, parser, (AttributeSet) parser, theme);
                else skipChildren(parser);
            }
        }
        setDrawable(d);
    }
}
