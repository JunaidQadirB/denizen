package android.content;

/** Receives broadcast Intents registered with Context.registerReceiver. */
public abstract class BroadcastReceiver {
    private int mResultCode;
    private String mResultData;
    private boolean mOrdered;

    public BroadcastReceiver() {}

    public abstract void onReceive(Context context, Intent intent);

    public final void setResultCode(int code) { mResultCode = code; }
    public final int getResultCode() { return mResultCode; }
    public final void setResultData(String data) { mResultData = data; }
    public final String getResultData() { return mResultData; }
    public final boolean isOrderedBroadcast() { return mOrdered; }
    public final boolean isInitialStickyBroadcast() { return false; }
    public final void abortBroadcast() {}
    public final void clearAbortBroadcast() {}

    /** Finishes an asynchronous receive. */
    public static class PendingResult {
        public final void finish() {}
    }

    public final PendingResult goAsync() { return new PendingResult(); }
}
