package android.view.inputmethod;

/** An editor's text, as handed to a full-screen keyboard. */
public class ExtractedText {
    public CharSequence text;
    public int startOffset;
    public int partialStartOffset;
    public int partialEndOffset;
    public int selectionStart;
    public int selectionEnd;
    public int flags;

    public ExtractedText() {}
}
