package android.view.animation;

import java.util.ArrayList;
import java.util.List;

/** Animations run together. */
public class AnimationSet extends Animation {
    private final List<Animation> mAnimations = new ArrayList<>();

    public AnimationSet(boolean shareInterpolator) {}

    public void addAnimation(Animation a) {
        mAnimations.add(a);
        setDuration(Math.max(getDuration(), a.getStartOffset() + a.getDuration()));
    }

    public List<Animation> getAnimations() { return mAnimations; }
}
