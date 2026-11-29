package android.content;

/** The system clipboard, backed by the macOS general pasteboard (plain text). */
public class ClipboardManager extends android.text.ClipboardManager {
    /** @hide Created by ContextImpl. */
    public ClipboardManager() {}

    public void setPrimaryClip(ClipData clip) {
        CharSequence text = clip.getItemCount() > 0 ? clip.getItemAt(0).getText() : null;
        setText(text);
    }

    public ClipData getPrimaryClip() {
        CharSequence text = getText();
        return text == null ? null : ClipData.newPlainText("text", text);
    }

    public boolean hasPrimaryClip() {
        return getText() != null;
    }

    @Override
    public CharSequence getText() {
        return nativeGetText();
    }

    @Override
    public void setText(CharSequence text) {
        nativeSetText(text == null ? "" : text.toString());
    }

    @Override
    public boolean hasText() {
        return getText() != null;
    }

    private static native String nativeGetText();
    private static native void nativeSetText(String text);
}
