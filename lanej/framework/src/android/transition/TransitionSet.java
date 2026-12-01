package android.transition;

import java.util.ArrayList;
import java.util.List;

/** A group of transitions run together or in sequence. Transitions do not run here: the change applies at once. */
public class TransitionSet extends Transition {
    public static final int ORDERING_TOGETHER = 0;
    public static final int ORDERING_SEQUENTIAL = 1;

    private final List<Transition> mTransitions = new ArrayList<>();
    private int mOrdering = ORDERING_TOGETHER;

    public TransitionSet() {}

    public TransitionSet(android.content.Context context, android.util.AttributeSet attrs) {}

    public TransitionSet setOrdering(int ordering) {
        if (ordering != ORDERING_TOGETHER && ordering != ORDERING_SEQUENTIAL) {
            throw new IllegalArgumentException("Invalid parameter for TransitionSet ordering: " + ordering);
        }
        mOrdering = ordering;
        return this;
    }

    public int getOrdering() { return mOrdering; }

    public TransitionSet addTransition(Transition transition) {
        if (transition != null) mTransitions.add(transition);
        return this;
    }

    public TransitionSet removeTransition(Transition transition) {
        mTransitions.remove(transition);
        return this;
    }

    public int getTransitionCount() { return mTransitions.size(); }

    public Transition getTransitionAt(int index) {
        return index < 0 || index >= mTransitions.size() ? null : mTransitions.get(index);
    }

    @Override public TransitionSet setDuration(long duration) { super.setDuration(duration); return this; }
    @Override public TransitionSet setStartDelay(long startDelay) { super.setStartDelay(startDelay); return this; }
    @Override public TransitionSet setInterpolator(android.animation.TimeInterpolator interpolator) { super.setInterpolator(interpolator); return this; }
    @Override public TransitionSet addTarget(int targetId) { super.addTarget(targetId); return this; }
    @Override public TransitionSet addTarget(android.view.View target) { super.addTarget(target); return this; }
    @Override public TransitionSet addListener(TransitionListener listener) { super.addListener(listener); return this; }
    @Override public TransitionSet removeListener(TransitionListener listener) { super.removeListener(listener); return this; }

    @Override
    public TransitionSet clone() {
        TransitionSet clone = new TransitionSet();
        clone.setOrdering(mOrdering);
        clone.setDuration(getDuration());
        clone.setStartDelay(getStartDelay());
        clone.setInterpolator(getInterpolator());
        for (Transition t : mTransitions) clone.addTransition(t.clone());
        return clone;
    }
}
