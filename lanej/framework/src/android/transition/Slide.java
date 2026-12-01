package android.transition;

/** Slides views in from or out to an edge. Transitions do not run here: the change applies at once. */
public class Slide extends Visibility {
    private int mSlideEdge = android.view.Gravity.BOTTOM;

    public Slide() {}

    public Slide(int slideEdge) { setSlideEdge(slideEdge); }

    public Slide(android.content.Context context, android.util.AttributeSet attrs) {}

    public void setSlideEdge(int slideEdge) { mSlideEdge = slideEdge; }
    public int getSlideEdge() { return mSlideEdge; }
}
