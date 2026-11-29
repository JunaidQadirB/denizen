package android.animation;

/** Animations for layout changes; changes are applied at once here. */
public class LayoutTransition {
    public static final int CHANGE_APPEARING = 0;
    public static final int CHANGE_DISAPPEARING = 1;
    public static final int APPEARING = 2;
    public static final int DISAPPEARING = 3;
    public static final int CHANGING = 4;

    public LayoutTransition() {}

    public void enableTransitionType(int transitionType) {}
    public void disableTransitionType(int transitionType) {}
    public boolean isTransitionTypeEnabled(int transitionType) { return false; }
    public void setDuration(long duration) {}
    public void setAnimateParentHierarchy(boolean animateParentHierarchy) {}
    public boolean isRunning() { return false; }

    private final Animator[] mAnimators = new Animator[5];

    /** The animator set for a transition type; none by default, since changes apply at once. */
    public Animator getAnimator(int transitionType) {
        return transitionType >= 0 && transitionType < mAnimators.length ? mAnimators[transitionType] : null;
    }

    public void setAnimator(int transitionType, Animator animator) {
        if (transitionType >= 0 && transitionType < mAnimators.length) mAnimators[transitionType] = animator;
    }
}
