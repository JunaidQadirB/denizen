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
    private final List<android.view.View> mTargets = new ArrayList<>();
    private final List<String> mTargetNames = new ArrayList<>();
    private final List<Class<?>> mTargetTypes = new ArrayList<>();
    private EpicenterCallback mEpicenterCallback;

    /** Gives a transition the point its motion centres on. */
    public abstract static class EpicenterCallback {
        public EpicenterCallback() {}

        public abstract android.graphics.Rect onGetEpicenter(Transition transition);
    }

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
    public Transition addTarget(android.view.View target) { mTargets.add(target); return this; }
    public Transition addTarget(String targetName) { mTargetNames.add(targetName); return this; }
    public Transition addTarget(Class<?> targetType) { mTargetTypes.add(targetType); return this; }
    public Transition removeTarget(android.view.View target) { mTargets.remove(target); return this; }
    public Transition removeTarget(int targetId) { mTargetIds.remove(Integer.valueOf(targetId)); return this; }
    public Transition excludeTarget(android.view.View target, boolean exclude) { return this; }
    public Transition excludeTarget(int targetId, boolean exclude) { return this; }
    public Transition excludeTarget(Class<?> type, boolean exclude) { return this; }
    public Transition excludeChildren(android.view.View target, boolean exclude) { return this; }
    public Transition excludeChildren(int targetId, boolean exclude) { return this; }
    public List<Integer> getTargetIds() { return mTargetIds; }
    public List<String> getTargetNames() { return mTargetNames; }
    public List<android.view.View> getTargets() { return mTargets; }
    public List<Class<?>> getTargetTypes() { return mTargetTypes; }
    public void setEpicenterCallback(EpicenterCallback epicenterCallback) { mEpicenterCallback = epicenterCallback; }
    public EpicenterCallback getEpicenterCallback() { return mEpicenterCallback; }
    public String[] getTransitionProperties() { return null; }

    /** Android's abstract capture steps: never called here, since transitions do not run. */
    public void captureStartValues(TransitionValues transitionValues) {}
    public void captureEndValues(TransitionValues transitionValues) {}

    public android.animation.Animator createAnimator(android.view.ViewGroup sceneRoot, TransitionValues startValues,
            TransitionValues endValues) {
        return null;
    }

    @Override
    public Transition clone() {
        try {
            return (Transition) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
}
