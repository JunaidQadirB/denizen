package android.view.inputmethod;

/** What extracted text a keyboard wants. */
public class ExtractedTextRequest {
    public int token;
    public int flags;
    public int hintMaxLines;
    public int hintMaxChars;

    public ExtractedTextRequest() {}
}
