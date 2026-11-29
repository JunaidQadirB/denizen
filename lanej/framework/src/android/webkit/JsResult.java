package android.webkit;

/** The answer to a page's alert or confirm: confirm() or cancel(), once. */
public class JsResult {
    /** Where the answer goes (the native dialog completion). */
    public interface ResultReceiver {
        void onJsResultComplete(JsResult result);
    }

    private final ResultReceiver mReceiver;
    private boolean mResult;
    private boolean mDone;

    /** @hide */
    public JsResult(ResultReceiver receiver) {
        mReceiver = receiver;
    }

    public final void cancel() { complete(false); }
    public final void confirm() { complete(true); }

    /** @hide */
    public final boolean getResult() { return mResult; }

    final void complete(boolean result) {
        if (mDone) return;
        mDone = true;
        mResult = result;
        mReceiver.onJsResultComplete(this);
    }
}
