package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.Rect;

/**
 * The base of drawables that show one of several children (StateListDrawable,
 * LevelListDrawable, AnimationDrawable). Subclasses keep their own children and selection;
 * this class gives AndroidX's checks (`instanceof DrawableContainer`, the children of its
 * DrawableContainerState) something to look at.
 */
public class DrawableContainer extends Drawable implements Drawable.Callback {
    private DrawableContainerState mState;

    public DrawableContainer() {}

    /** The children, for code that walks them; subclasses report theirs through children(). */
    Drawable[] children() { return new Drawable[0]; }

    /** Cross-fades are not drawn: a change shows at once. */
    public void setEnterFadeDuration(int ms) {}
    public void setExitFadeDuration(int ms) {}

    /** Shows child idx; true if that changed what is shown. Subclasses with a selection override. */
    public boolean selectDrawable(int idx) { return false; }

    @Override
    public void draw(Canvas canvas) {
        Drawable d = getCurrent();
        if (d != null && d != this) d.draw(canvas);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        Drawable d = getCurrent();
        if (d != null && d != this) d.setBounds(bounds);
    }

    protected void setConstantState(DrawableContainerState state) { mState = state; }

    /** Null unless a subclass set one: a copy would share the children, so none is offered. */
    @Override
    public ConstantState getConstantState() { return mState; }

    @Override public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    @Override public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    @Override public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }

    public static class DrawableContainerState extends ConstantState {
        private final DrawableContainer mOwner;

        DrawableContainerState(DrawableContainer owner) { mOwner = owner; }

        public final Drawable[] getChildren() { return mOwner.children(); }
        public final int getChildCount() { return mOwner.children().length; }
        public final Drawable getChild(int index) { return mOwner.children()[index]; }
        public final boolean isConstantSize() { return false; }
        public final void setConstantSize(boolean constant) {}
        public final void setEnterFadeDuration(int duration) {}
        public final void setExitFadeDuration(int duration) {}
        public final void setVariablePadding(boolean variable) {}
        public boolean canConstantState() { return false; }

        @Override public Drawable newDrawable() { return mOwner; }
        @Override public int getChangingConfigurations() { return 0; }
    }
}
