package android.webkit;

/** The answer to a page's prompt: confirm(text) or cancel(). */
public class JsPromptResult extends JsResult {
    private String mText;

    /** @hide */
    public JsPromptResult(ResultReceiver receiver) {
        super(receiver);
    }

    public void confirm(String result) {
        mText = result;
        confirm();
    }

    /** @hide */
    public String getStringResult() { return mText; }
}
