package android.transition;

/** The default transition: fade out, move, fade in. Transitions do not run here: the change applies at once. */
public class AutoTransition extends TransitionSet {
    public AutoTransition() {
        setOrdering(ORDERING_SEQUENTIAL);
        addTransition(new Fade(Fade.OUT)).addTransition(new ChangeBounds()).addTransition(new Fade(Fade.IN));
    }

    public AutoTransition(android.content.Context context, android.util.AttributeSet attrs) {
        this();
    }
}
