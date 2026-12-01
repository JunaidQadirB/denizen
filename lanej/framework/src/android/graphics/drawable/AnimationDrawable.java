package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.SystemClock;
import android.util.AttributeSet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * A frame-by-frame animation (an <animation-list>): each frame shows for its duration, then the
 * next, by scheduling itself on its callback (the view's main-thread Handler), as Android's does.
 * start() runs it, looping unless android:oneshot; stop() returns to the first frame.
 */
public class AnimationDrawable extends DrawableContainer implements Runnable, Animatable {
    // android.R.attr ids, sorted for obtainStyledAttributes.
    private static final int ATTR_VISIBLE = 0x01010194;
    private static final int ATTR_VARIABLE_PADDING = 0x01010195;
    private static final int ATTR_ONESHOT = 0x01010197;
    private static final int ATTR_DURATION = 0x01010198;
    private static final int ATTR_DRAWABLE = 0x01010199;
    private static final int[] ROOT_ATTRS = {ATTR_VISIBLE, ATTR_VARIABLE_PADDING, ATTR_ONESHOT};
    private static final int[] ITEM_ATTRS = {ATTR_DURATION, ATTR_DRAWABLE};

    private final List<Drawable> mFrames = new ArrayList<>();
    private final List<Integer> mDurations = new ArrayList<>();
    private boolean mOneShot;
    private int mCurFrame = -1;
    private boolean mRunning;
    private boolean mAnimating;

    public AnimationDrawable() {
        setConstantState(new DrawableContainerState(this));
    }

    @Override
    Drawable[] children() { return mFrames.toArray(new Drawable[0]); }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        final boolean changed = super.setVisible(visible, restart);
        if (visible) {
            if (restart || changed) {
                boolean startFromZero = restart || (!mRunning && !mOneShot) || mCurFrame >= mFrames.size();
                setFrame(startFromZero ? 0 : mCurFrame, true, mAnimating);
            }
        } else {
            unscheduleSelf(this);
        }
        return changed;
    }

    @Override
    public void start() {
        mAnimating = true;
        if (!isRunning()) {
            setFrame(0, false, mFrames.size() > 1 || !mOneShot);
        }
    }

    @Override
    public void stop() {
        mAnimating = false;
        if (isRunning()) {
            mCurFrame = 0;
            unscheduleSelf(this);
        }
    }

    @Override
    public boolean isRunning() { return mRunning; }

    /** Shows the next frame; the scheduled runnable. */
    @Override
    public void run() { nextFrame(false); }

    @Override
    public void unscheduleSelf(Runnable what) {
        mRunning = false;
        super.unscheduleSelf(what);
    }

    public int getNumberOfFrames() { return mFrames.size(); }
    public Drawable getFrame(int index) { return mFrames.get(index); }
    public int getDuration(int i) { return mDurations.get(i); }
    public boolean isOneShot() { return mOneShot; }
    public void setOneShot(boolean oneShot) { mOneShot = oneShot; }

    public void addFrame(Drawable frame, int duration) {
        mFrames.add(frame);
        mDurations.add(duration);
        if (frame != null) {
            frame.setCallback(this);
            frame.setBounds(getBounds());
        }
        if (mCurFrame < 0) setFrame(0, true, false);
    }

    private void nextFrame(boolean unschedule) {
        int nextFrame = mCurFrame + 1;
        final int numFrames = mFrames.size();
        final boolean isLastFrame = mOneShot && nextFrame >= (numFrames - 1);
        if (!mOneShot && nextFrame >= numFrames) nextFrame = 0;
        setFrame(nextFrame, unschedule, !isLastFrame);
    }

    private void setFrame(int frame, boolean unschedule, boolean animate) {
        if (frame >= mFrames.size()) return;
        mAnimating = animate;
        mCurFrame = frame;
        selectDrawable(frame);
        if (unschedule || animate) unscheduleSelf(this);
        if (animate) {
            mCurFrame = frame;
            mRunning = true;
            scheduleSelf(this, SystemClock.uptimeMillis() + mDurations.get(frame));
        }
    }

    // ---------------------------------------------------------------- the current frame

    @Override
    public boolean selectDrawable(int idx) {
        if (idx < 0 || idx >= mFrames.size()) return false;
        Drawable d = mFrames.get(idx);
        if (d != null) {
            d.setBounds(getBounds());
            d.setState(getState());
            d.setLevel(getLevel());
        }
        invalidateSelf();
        return true;
    }

    @Override
    public Drawable getCurrent() {
        return mCurFrame >= 0 && mCurFrame < mFrames.size() ? mFrames.get(mCurFrame) : null;
    }

    @Override
    public void draw(Canvas canvas) {
        Drawable d = getCurrent();
        if (d != null) d.draw(canvas);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        for (Drawable d : mFrames) if (d != null) d.setBounds(bounds);
    }

    /** As Android's constant-size container: the largest frame. */
    @Override
    public int getIntrinsicWidth() {
        int w = -1;
        for (Drawable d : mFrames) if (d != null) w = Math.max(w, d.getIntrinsicWidth());
        return w;
    }

    @Override
    public int getIntrinsicHeight() {
        int h = -1;
        for (Drawable d : mFrames) if (d != null) h = Math.max(h, d.getIntrinsicHeight());
        return h;
    }

    @Override public boolean isStateful() { Drawable d = getCurrent(); return d != null && d.isStateful(); }
    @Override protected boolean onStateChange(int[] state) { Drawable d = getCurrent(); return d != null && d.setState(state); }

    @Override
    public Drawable mutate() { return this; }

    // ---------------------------------------------------------------- inflation

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, ROOT_ATTRS);
        boolean visible = a.getBoolean(0, true);
        mOneShot = a.getBoolean(2, mOneShot);
        a.recycle();

        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type != XmlPullParser.START_TAG) continue;
            if (!"item".equals(parser.getName())) {
                skipChildren(parser);
                continue;
            }
            TypedArray item = obtain(r, theme, attrs, ITEM_ATTRS);
            int duration = item.getInt(0, -1);
            if (duration < 0) {
                item.recycle();
                throw new XmlPullParserException(parser.getPositionDescription()
                        + ": <item> tag requires a 'duration' attribute");
            }
            Drawable d = itemDrawable(r, parser, item, 1, theme);
            item.recycle();
            if (d == null) {
                throw new XmlPullParserException(parser.getPositionDescription()
                        + ": <item> tag requires a 'drawable' attribute or child tag defining a drawable");
            }
            mFrames.add(d);
            mDurations.add(duration);
            d.setCallback(this);
        }
        setFrame(0, true, false);
        super.setVisible(visible, false);
    }
}
