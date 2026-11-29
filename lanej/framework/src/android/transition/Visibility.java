package android.transition;

import android.animation.Animator;
import android.view.View;
import android.view.ViewGroup;

/** A transition for views appearing and disappearing (Fade, Slide, Explode extend it). */
public abstract class Visibility extends Transition {
    public static final int MODE_IN = 0x1;
    public static final int MODE_OUT = 0x2;

    private int mMode = MODE_IN | MODE_OUT;

    public Visibility() {}

    public void setMode(int mode) {
        if ((mode & ~(MODE_IN | MODE_OUT)) != 0) throw new IllegalArgumentException("Only MODE_IN and MODE_OUT flags are allowed");
        mMode = mode;
    }

    public int getMode() { return mMode; }

    public boolean isVisible(TransitionValues values) {
        return values != null && values.view != null && values.view.getVisibility() == View.VISIBLE;
    }

    public Animator onAppear(ViewGroup sceneRoot, TransitionValues startValues, int startVisibility,
            TransitionValues endValues, int endVisibility) {
        return onAppear(sceneRoot, endValues == null ? null : endValues.view, startValues, endValues);
    }

    public Animator onAppear(ViewGroup sceneRoot, View view, TransitionValues startValues, TransitionValues endValues) {
        return null;
    }

    public Animator onDisappear(ViewGroup sceneRoot, TransitionValues startValues, int startVisibility,
            TransitionValues endValues, int endVisibility) {
        return onDisappear(sceneRoot, startValues == null ? null : startValues.view, startValues, endValues);
    }

    public Animator onDisappear(ViewGroup sceneRoot, View view, TransitionValues startValues, TransitionValues endValues) {
        return null;
    }
}
