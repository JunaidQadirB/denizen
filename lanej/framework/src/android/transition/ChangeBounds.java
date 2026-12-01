package android.transition;

/** Animates a view's bounds between scenes. Transitions do not run here: the change applies at once. */
public class ChangeBounds extends Transition {
    private boolean mResizeClip;

    public ChangeBounds() {}

    public ChangeBounds(android.content.Context context, android.util.AttributeSet attrs) {}

    public void setResizeClip(boolean resizeClip) { mResizeClip = resizeClip; }
    public boolean getResizeClip() { return mResizeClip; }
    @Deprecated public void setReparent(boolean reparent) {}
}
