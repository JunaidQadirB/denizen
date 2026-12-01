package android.content;

/** The system clipboard, backed by the macOS general pasteboard (plain text). */
public class ClipboardManager extends android.text.ClipboardManager {
    /** @hide Created by ContextImpl. */
    public ClipboardManager() {}

    public void setPrimaryClip(ClipData clip) {
        CharSequence text = clip.getItemCount() > 0 ? clip.getItemAt(0).getText() : null;
        setText(text);
    }

    /** Told when this app changes the clip; changes made by other Mac apps are not watched. */
    public interface OnPrimaryClipChangedListener {
        void onPrimaryClipChanged();
    }

    private final java.util.List<OnPrimaryClipChangedListener> mListeners = new java.util.ArrayList<>();

    public void addPrimaryClipChangedListener(OnPrimaryClipChangedListener what) {
        synchronized (mListeners) { mListeners.add(what); }
    }

    public void removePrimaryClipChangedListener(OnPrimaryClipChangedListener what) {
        synchronized (mListeners) { mListeners.remove(what); }
    }

    private void notifyClipChanged() {
        OnPrimaryClipChangedListener[] ls;
        synchronized (mListeners) { ls = mListeners.toArray(new OnPrimaryClipChangedListener[0]); }
        for (OnPrimaryClipChangedListener l : ls) l.onPrimaryClipChanged();
    }

    /** The pasteboard holds plain text only: its description is text/plain, or null when empty. */
    public ClipDescription getPrimaryClipDescription() {
        return getText() == null ? null
                : new ClipDescription("text", new String[] {ClipDescription.MIMETYPE_TEXT_PLAIN});
    }

    public void clearPrimaryClip() {
        nativeSetText("");
        notifyClipChanged();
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
        notifyClipChanged();
    }

    @Override
    public boolean hasText() {
        return getText() != null;
    }

    private static native String nativeGetText();
    private static native void nativeSetText(String text);
}
