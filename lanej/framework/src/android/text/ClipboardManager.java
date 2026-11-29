package android.text;

/** The pre-API-11 text clipboard; android.content.ClipboardManager extends it. */
public abstract class ClipboardManager {
    public abstract CharSequence getText();
    public abstract void setText(CharSequence text);
    public abstract boolean hasText();
}
