package android.text.method;

/** Scrolls a TextView's text with arrows and drags (text scrolling is not done yet). */
public class ScrollingMovementMethod implements MovementMethod {
    private static final ScrollingMovementMethod INSTANCE = new ScrollingMovementMethod();

    public static MovementMethod getInstance() { return INSTANCE; }
}
