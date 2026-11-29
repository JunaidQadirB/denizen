package android.text.method;

/** Moves the cursor with the arrow keys (EditText's default). */
public class ArrowKeyMovementMethod implements MovementMethod {
    private static final ArrowKeyMovementMethod INSTANCE = new ArrowKeyMovementMethod();

    public static MovementMethod getInstance() { return INSTANCE; }
}
