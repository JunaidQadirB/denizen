package android.transition;

import android.animation.TimeInterpolator;
import java.util.ArrayList;
import java.util.List;

/**
 * A scene-change animation. Transitions are accepted and configured here but
 * not run: scene changes apply at once.
 */
public abstract class Transition implements Cloneable {
    /** Told about a transition's progress. */
    public interface TransitionListener {
        void onTransitionStart(Transition transition);
        void onTransitionEnd(Transition transition);
        void onTransitionCancel(Transition transition);
        void onTransitionPause(Transition transition);
        void onTransitionResume(Transition transition);
    }

    private long mDuration = -1;
    private long mStartDelay = -1;
    private TimeInterpolator mInterpolator;
    private final List<Integer> mTargetIds = new ArrayList<>();
    private final List<TransitionListener> mListeners = new ArrayList<>();

    public Transition() {}

    public Transition setDuration(long duration) { mDuration = duration; return this; }
    public long getDuration() { return mDuration; }
    public Transition setStartDelay(long startDelay) { mStartDelay = startDelay; return this; }
    public long getStartDelay() { return mStartDelay; }
    public Transition setInterpolator(TimeInterpolator interpolator) { mInterpolator = interpolator; return this; }
    public TimeInterpolator getInterpolator() { return mInterpolator; }
    public Transition addTarget(int targetId) { mTargetIds.add(targetId); return this; }
    public Transition addListener(TransitionListener listener) { mListeners.add(listener); return this; }
    public Transition removeListener(TransitionListener listener) { mListeners.remove(listener); return this; }

    @Override
    public Transition clone() {
        try {
            return (Transition) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
}
