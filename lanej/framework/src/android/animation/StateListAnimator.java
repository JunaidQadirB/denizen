package android.animation;

import java.util.ArrayList;
import java.util.List;

/** Animators chosen by view state (pressed elevation and the like); kept, not run yet. */
public class StateListAnimator implements Cloneable {
    private final List<int[]> mSpecs = new ArrayList<>();
    private final List<Animator> mAnimators = new ArrayList<>();

    public void addState(int[] specs, Animator animator) {
        mSpecs.add(specs);
        mAnimators.add(animator);
    }

    public void jumpToCurrentState() {}

    @Override
    public StateListAnimator clone() {
        StateListAnimator c = new StateListAnimator();
        c.mSpecs.addAll(mSpecs);
        c.mAnimators.addAll(mAnimators);
        return c;
    }
}
