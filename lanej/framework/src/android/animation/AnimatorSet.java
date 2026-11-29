package android.animation;

import java.util.ArrayList;
import java.util.List;

/**
 * Plays animators together or in sequence. Built from play().with/before/after,
 * playTogether and playSequentially; the set ends when its last child ends.
 */
public final class AnimatorSet extends Animator {
    private final List<Animator> mNodes = new ArrayList<>();
    private final List<List<Animator>> mStages = new ArrayList<>();  // stage i starts when stage i-1 ends
    private long mDuration = -1;
    private long mStartDelay;
    private TimeInterpolator mInterpolator;
    private boolean mRunning;
    private int mStage;
    private int mPendingInStage;

    /** Adds relations for one animator. */
    public final class Builder {
        private final Animator mAnchor;

        Builder(Animator anim) {
            mAnchor = anim;
            stageOf(anim, 0);
        }

        public Builder with(Animator anim) {
            stageOf(anim, indexOf(mAnchor));
            return this;
        }

        public Builder before(Animator anim) {
            stageOf(anim, indexOf(mAnchor) + 1);
            return this;
        }

        public Builder after(Animator anim) {
            int i = indexOf(anim);
            if (i < 0) {
                stageOf(anim, indexOf(mAnchor));
                moveToStage(mAnchor, indexOf(anim) + 1);
            } else {
                moveToStage(mAnchor, Math.max(indexOf(mAnchor), i + 1));
            }
            return this;
        }

        public Builder after(long delay) {
            ValueAnimator wait = ValueAnimator.ofFloat(0f, 1f);
            wait.setDuration(delay);
            return after(wait);
        }
    }

    private int indexOf(Animator a) {
        for (int i = 0; i < mStages.size(); i++) if (mStages.get(i).contains(a)) return i;
        return -1;
    }

    private void stageOf(Animator a, int stage) {
        if (indexOf(a) >= 0) return;
        while (mStages.size() <= stage) mStages.add(new ArrayList<>());
        mStages.get(stage).add(a);
        mNodes.add(a);
    }

    private void moveToStage(Animator a, int stage) {
        int i = indexOf(a);
        if (i == stage) return;
        if (i >= 0) mStages.get(i).remove(a);
        while (mStages.size() <= stage) mStages.add(new ArrayList<>());
        mStages.get(stage).add(a);
        if (!mNodes.contains(a)) mNodes.add(a);
    }

    public Builder play(Animator anim) { return new Builder(anim); }

    public void playTogether(Animator... items) {
        for (Animator a : items) stageOf(a, 0);
    }

    public void playTogether(java.util.Collection<Animator> items) {
        for (Animator a : items) stageOf(a, 0);
    }

    public void playSequentially(Animator... items) {
        int base = mStages.size();
        for (int i = 0; i < items.length; i++) stageOf(items[i], base + i);
    }

    public void playSequentially(List<Animator> items) {
        playSequentially(items.toArray(new Animator[0]));
    }

    public ArrayList<Animator> getChildAnimations() { return new ArrayList<>(mNodes); }

    @Override
    public AnimatorSet setDuration(long duration) {
        mDuration = duration;
        return this;
    }

    @Override public long getDuration() { return mDuration; }
    @Override public long getStartDelay() { return mStartDelay; }
    @Override public void setStartDelay(long startDelay) { mStartDelay = startDelay; }
    @Override public void setInterpolator(TimeInterpolator interpolator) { mInterpolator = interpolator; }
    @Override public TimeInterpolator getInterpolator() { return mInterpolator; }
    @Override public boolean isRunning() { return mRunning; }

    @Override
    public void setTarget(Object target) {
        for (Animator a : mNodes) a.setTarget(target);
    }

    private final AnimatorListenerAdapter mChildListener = new AnimatorListenerAdapter() {
        @Override
        public void onAnimationEnd(Animator animation) {
            if (!mRunning) return;
            if (--mPendingInStage <= 0) startStage(mStage + 1);
        }
    };

    @Override
    public void start() {
        mRunning = true;
        for (Animator a : mNodes) {
            if (mDuration >= 0) a.setDuration(mDuration);
            if (mInterpolator != null) a.setInterpolator(mInterpolator);
        }
        notifyStart();
        if (mStartDelay > 0) {
            android.view.Choreographer.getInstance().postFrameCallbackDelayed(t -> startStage(0), mStartDelay);
        } else {
            startStage(0);
        }
    }

    private void startStage(int stage) {
        while (stage < mStages.size() && mStages.get(stage).isEmpty()) stage++;
        mStage = stage;
        if (stage >= mStages.size()) {
            mRunning = false;
            notifyEnd();
            return;
        }
        List<Animator> items = new ArrayList<>(mStages.get(stage));
        mPendingInStage = items.size();
        for (Animator a : items) {
            a.removeListener(mChildListener);
            a.addListener(mChildListener);
            a.start();
        }
    }

    @Override
    public void cancel() {
        if (!mRunning) return;
        mRunning = false;
        for (Animator a : mNodes) if (a.isStarted()) a.cancel();
        notifyCancel();
        notifyEnd();
    }

    @Override
    public void end() {
        boolean wasRunning = mRunning;
        mRunning = false;
        for (Animator a : mNodes) a.end();
        if (wasRunning) notifyEnd();
    }

    @Override
    public AnimatorSet clone() {
        AnimatorSet s = new AnimatorSet();
        for (List<Animator> stage : mStages) {
            List<Animator> copy = new ArrayList<>();
            for (Animator a : stage) {
                Animator c = a.clone();
                copy.add(c);
                s.mNodes.add(c);
            }
            s.mStages.add(copy);
        }
        s.mDuration = mDuration;
        s.mStartDelay = mStartDelay;
        s.mInterpolator = mInterpolator;
        return s;
    }
}
