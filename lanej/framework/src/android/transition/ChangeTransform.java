package android.transition;

/** Animates a view's scale and rotation between scenes. Transitions do not run here: the change applies at once. */
public class ChangeTransform extends Transition {
    private boolean mReparent = true;
    private boolean mUseOverlay = true;

    public ChangeTransform() {}

    public ChangeTransform(android.content.Context context, android.util.AttributeSet attrs) {}

    public boolean getReparentWithOverlay() { return mUseOverlay; }
    public void setReparentWithOverlay(boolean reparentWithOverlay) { mUseOverlay = reparentWithOverlay; }
    public boolean getReparent() { return mReparent; }
    public void setReparent(boolean reparent) { mReparent = reparent; }
}
