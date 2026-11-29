package android.text.method;

/** Makes links in text clickable. Links are not detected yet; text displays normally. */
public class LinkMovementMethod implements MovementMethod {
    private static final LinkMovementMethod INSTANCE = new LinkMovementMethod();

    public static MovementMethod getInstance() {
        return INSTANCE;
    }
}
