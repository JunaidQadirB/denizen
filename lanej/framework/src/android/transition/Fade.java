package android.transition;

/** Fades views in or out. Transitions do not run here: the change applies at once. */
public class Fade extends Visibility {
    public static final int IN = Visibility.MODE_IN;
    public static final int OUT = Visibility.MODE_OUT;

    public Fade() {}

    public Fade(int fadingMode) { setMode(fadingMode); }

    public Fade(android.content.Context context, android.util.AttributeSet attrs) {}
}
