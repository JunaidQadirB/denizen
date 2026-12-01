package android.animation;

import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.List;

/**
 * Animations for layout changes in a ViewGroup (android:animateLayoutChanges). Settings are kept
 * and reported back as Android does, but changes apply at once: views appear, disappear and
 * move without animating, and isRunning is always false. Listeners are kept and never called,
 * since no transition starts.
 */
public class LayoutTransition {
    public static final int CHANGE_APPEARING = 0;
    public static final int CHANGE_DISAPPEARING = 1;
    public static final int APPEARING = 2;
    public static final int DISAPPEARING = 3;
    public static final int CHANGING = 4;

    private static final long DEFAULT_DURATION = 300;
    private static final int FLAG_APPEARING = 0x01;
    private static final int FLAG_DISAPPEARING = 0x02;
    private static final int FLAG_CHANGE_APPEARING = 0x04;
    private static final int FLAG_CHANGE_DISAPPEARING = 0x08;
    private static final int FLAG_CHANGING = 0x10;

    private final Animator[] mAnimators = new Animator[5];
    private final long[] mDurations = {DEFAULT_DURATION, DEFAULT_DURATION, DEFAULT_DURATION, DEFAULT_DURATION, DEFAULT_DURATION};
    private final long[] mStartDelays = {0, DEFAULT_DURATION, DEFAULT_DURATION, 0, 0};
    private final long[] mStaggers = {0, 0, 0, 0, 0};
    private final TimeInterpolator[] mInterpolators = new TimeInterpolator[5];
    private final List<TransitionListener> mListeners = new ArrayList<>();
    private int mTransitionTypes = FLAG_CHANGE_APPEARING | FLAG_CHANGE_DISAPPEARING | FLAG_APPEARING | FLAG_DISAPPEARING;
    private boolean mAnimateParentHierarchy = true;

    public LayoutTransition() {}

    private static boolean valid(int transitionType) { return transitionType >= CHANGE_APPEARING && transitionType <= CHANGING; }

    private static int flag(int transitionType) {
        switch (transitionType) {
            case APPEARING: return FLAG_APPEARING;
            case DISAPPEARING: return FLAG_DISAPPEARING;
            case CHANGE_APPEARING: return FLAG_CHANGE_APPEARING;
            case CHANGE_DISAPPEARING: return FLAG_CHANGE_DISAPPEARING;
            case CHANGING: return FLAG_CHANGING;
            default: return 0;
        }
    }

    public void enableTransitionType(int transitionType) { mTransitionTypes |= flag(transitionType); }
    public void disableTransitionType(int transitionType) { mTransitionTypes &= ~flag(transitionType); }
    public boolean isTransitionTypeEnabled(int transitionType) { return (mTransitionTypes & flag(transitionType)) != 0; }

    public void setDuration(long duration) { java.util.Arrays.fill(mDurations, duration); }
    public void setDuration(int transitionType, long duration) { if (valid(transitionType)) mDurations[transitionType] = duration; }
    public long getDuration(int transitionType) { return valid(transitionType) ? mDurations[transitionType] : 0; }
    public void setStartDelay(int transitionType, long delay) { if (valid(transitionType)) mStartDelays[transitionType] = delay; }
    public long getStartDelay(int transitionType) { return valid(transitionType) ? mStartDelays[transitionType] : 0; }
    public void setStagger(int transitionType, long duration) { if (valid(transitionType)) mStaggers[transitionType] = duration; }
    public long getStagger(int transitionType) { return valid(transitionType) ? mStaggers[transitionType] : 0; }
    public void setInterpolator(int transitionType, TimeInterpolator interpolator) { if (valid(transitionType)) mInterpolators[transitionType] = interpolator; }
    public TimeInterpolator getInterpolator(int transitionType) { return valid(transitionType) ? mInterpolators[transitionType] : null; }
    public void setAnimateParentHierarchy(boolean animateParentHierarchy) { mAnimateParentHierarchy = animateParentHierarchy; }
    public boolean isChangingLayout() { return false; }
    public boolean isRunning() { return false; }
    public void cancel() {}
    public void cancel(int transitionType) {}

    /** The animator set for a transition type; none by default, since changes apply at once. */
    public Animator getAnimator(int transitionType) { return valid(transitionType) ? mAnimators[transitionType] : null; }
    public void setAnimator(int transitionType, Animator animator) { if (valid(transitionType)) mAnimators[transitionType] = animator; }

    /** Called by ViewGroup on Android to start a transition; changes apply at once here. */
    public void addChild(ViewGroup parent, View child) {}
    public void removeChild(ViewGroup parent, View child) {}
    public void showChild(ViewGroup parent, View child, int oldVisibility) {}
    public void hideChild(ViewGroup parent, View child, int newVisibility) {}
    @Deprecated public void showChild(ViewGroup parent, View child) {}
    @Deprecated public void hideChild(ViewGroup parent, View child) {}

    public void addTransitionListener(TransitionListener listener) { mListeners.add(listener); }
    public void removeTransitionListener(TransitionListener listener) { mListeners.remove(listener); }
    public List<TransitionListener> getTransitionListeners() { return mListeners; }

    public interface TransitionListener {
        void startTransition(LayoutTransition transition, ViewGroup container, View view, int transitionType);
        void endTransition(LayoutTransition transition, ViewGroup container, View view, int transitionType);
    }
}
