package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;

/**
 * A ViewAnimator that can flip to the next child on a timer. Flipping runs
 * only while it was started (startFlipping, or autoStart) and the flipper is
 * attached to a window; between flips nothing is scheduled but the one
 * delayed runnable, so an idle flipper costs no CPU.
 */
public class ViewFlipper extends ViewAnimator {
    private static final int DEFAULT_INTERVAL = 3000;
    private static final int[] ATTRS = sorted(Attrs.flipInterval, Attrs.autoStart);

    private int mFlipInterval = DEFAULT_INTERVAL;
    private boolean mAutoStart;
    private boolean mRunning;
    private boolean mStarted;
    private boolean mVisible;

    private final Runnable mFlipRunnable = new Runnable() {
        @Override
        public void run() {
            if (mRunning) {
                showNext();
                postDelayed(mFlipRunnable, mFlipInterval);
            }
        }
    };

    public ViewFlipper(Context context) {
        super(context);
    }

    public ViewFlipper(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS);
        mFlipInterval = a.getIntAttr(Attrs.flipInterval, DEFAULT_INTERVAL);
        mAutoStart = a.getBooleanAttr(Attrs.autoStart, false);
        a.recycle();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mVisible = true;
        if (mAutoStart) {
            startFlipping();
        } else {
            updateRunning();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mVisible = false;
        updateRunning();
    }

    public void setFlipInterval(int milliseconds) { mFlipInterval = milliseconds; }
    public int getFlipInterval() { return mFlipInterval; }

    public void startFlipping() {
        mStarted = true;
        updateRunning();
    }

    public void stopFlipping() {
        mStarted = false;
        updateRunning();
    }

    public boolean isFlipping() { return mStarted; }
    public void setAutoStart(boolean autoStart) { mAutoStart = autoStart; }
    public boolean isAutoStart() { return mAutoStart; }

    /** Schedules or cancels the next flip from the started and attached state. */
    private void updateRunning() {
        boolean running = mVisible && mStarted;
        if (running == mRunning) return;
        if (running) {
            showOnly(mWhichChild, false);
            postDelayed(mFlipRunnable, mFlipInterval);
        } else {
            removeCallbacks(mFlipRunnable);
        }
        mRunning = running;
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return ViewFlipper.class.getName();
    }
}
