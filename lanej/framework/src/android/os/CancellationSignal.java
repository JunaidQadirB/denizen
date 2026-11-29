package android.os;

/** Lets a caller cancel an operation in progress (a query); the listener hears about it. */
public final class CancellationSignal {
    public interface OnCancelListener {
        void onCancel();
    }

    private boolean mCanceled;
    private OnCancelListener mListener;

    public CancellationSignal() {}

    public synchronized boolean isCanceled() { return mCanceled; }

    public void throwIfCanceled() {
        if (isCanceled()) throw new OperationCanceledException();
    }

    public void cancel() {
        OnCancelListener listener;
        synchronized (this) {
            if (mCanceled) return;
            mCanceled = true;
            listener = mListener;
        }
        if (listener != null) listener.onCancel();
    }

    public void setOnCancelListener(OnCancelListener listener) {
        boolean canceled;
        synchronized (this) {
            mListener = listener;
            canceled = mCanceled;
        }
        if (canceled && listener != null) listener.onCancel();
    }
}
