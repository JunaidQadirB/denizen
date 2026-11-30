package android.content;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** A Loader whose loadInBackground runs on a worker thread; results arrive on the main thread. */
public abstract class AsyncTaskLoader<D> extends Loader<D> {
    private static final Executor sExecutor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "AsyncTaskLoader");
        t.setDaemon(true);
        return t;
    });

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private volatile Task mTask;
    private volatile Task mCancellingTask;
    private long mUpdateThrottle;
    private long mLastLoadComplete = -10000;

    private final class Task implements Runnable {
        volatile boolean cancelled;
        D result;

        @Override
        public void run() {
            D data = null;
            try {
                if (!cancelled) data = onLoadInBackground();
            } catch (android.os.OperationCanceledException e) {
                cancelled = true;
            }
            result = data;
            mHandler.post(() -> finished(this));
        }
    }

    public AsyncTaskLoader(Context context) {
        super(context);
    }

    public void setUpdateThrottle(long delayMs) { mUpdateThrottle = delayMs; }

    @Override
    protected void onForceLoad() {
        super.onForceLoad();
        cancelLoad();
        mTask = new Task();
        executeTask();
    }

    private void executeTask() {
        Task t = mTask;
        if (t == null || mCancellingTask != null) return;
        long wait = mLastLoadComplete + mUpdateThrottle - SystemClock.uptimeMillis();
        if (mUpdateThrottle > 0 && wait > 0) {
            mHandler.postDelayed(this::executeTask, wait);
            return;
        }
        sExecutor.execute(t);
    }

    @Override
    protected boolean onCancelLoad() {
        Task t = mTask;
        if (t == null) return false;
        t.cancelled = true;
        if (mCancellingTask == null) mCancellingTask = t;
        mTask = null;
        cancelLoadInBackground();
        return true;
    }

    private void finished(Task t) {
        if (t == mCancellingTask) {
            mCancellingTask = null;
            rollbackContentChanged();
            mLastLoadComplete = SystemClock.uptimeMillis();
            if (t.result != null) onCanceled(t.result);
            deliverCancellation();
            executeTask();
        } else if (t == mTask) {
            mTask = null;
            if (t.cancelled || isAbandoned()) {
                if (t.result != null) onCanceled(t.result);
            } else {
                commitContentChanged();
                mLastLoadComplete = SystemClock.uptimeMillis();
                deliverResult(t.result);
            }
        } else if (t.result != null) {
            onCanceled(t.result);
        }
    }

    public void onCanceled(D data) {}

    public abstract D loadInBackground();

    protected D onLoadInBackground() { return loadInBackground(); }

    public void cancelLoadInBackground() {}

    public boolean isLoadInBackgroundCanceled() { return mCancellingTask != null; }
}
