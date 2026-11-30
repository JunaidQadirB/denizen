package android.widget;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;

/**
 * Filters data by a constraint off the calling thread. performFiltering runs
 * on a worker thread, publishResults on the thread that made the filter; a
 * new request drops any request still waiting. As on Android, the worker
 * thread quits after 3 s without work, so an idle filter holds no thread.
 */
public abstract class Filter {
    private static final String TAG = "Filter";
    private static final long IDLE_QUIT_MS = 3000;
    private static final Object REQUEST_TOKEN = new Object();

    /** Told, on the filter's thread, when a filtering request has published its results. */
    public interface FilterListener {
        void onFilterComplete(int count);
    }

    /** What performFiltering returns: the values and their count. */
    protected static class FilterResults {
        public Object values;
        public int count;

        public FilterResults() {}
    }

    private final Object mLock = new Object();
    private final Handler mResultHandler;
    private HandlerThread mThread;    // guarded by mLock
    private Handler mThreadHandler;   // guarded by mLock

    private final Runnable mQuit = new Runnable() {
        @Override
        public void run() {
            synchronized (mLock) {
                if (mThread != null) {
                    mThread.quit();
                    mThread = null;
                    mThreadHandler = null;
                }
            }
        }
    };

    public Filter() {
        Looper looper = Looper.myLooper();
        mResultHandler = new Handler(looper != null ? looper : Looper.getMainLooper());
    }

    public final void filter(CharSequence constraint) {
        filter(constraint, null);
    }

    public final void filter(CharSequence constraint, FilterListener listener) {
        final CharSequence c = constraint != null ? constraint.toString() : null;
        synchronized (mLock) {
            if (mThreadHandler == null) {
                mThread = new HandlerThread("Filter");
                mThread.start();
                mThreadHandler = new Handler(mThread.getLooper());
            }
            final Handler worker = mThreadHandler;
            worker.removeCallbacks(mQuit);
            worker.removeCallbacksAndMessages(REQUEST_TOKEN);
            worker.postDelayed(() -> {
                FilterResults results;
                try {
                    results = performFiltering(c);
                } catch (RuntimeException e) {
                    Log.w(TAG, "An exception occurred during performFiltering()!", e);
                    results = new FilterResults();
                }
                final FilterResults published = results == null ? new FilterResults() : results;
                mResultHandler.post(() -> {
                    publishResults(c, published);
                    if (listener != null) listener.onFilterComplete(published.count);
                });
                synchronized (mLock) {
                    if (mThreadHandler == worker) worker.postDelayed(mQuit, IDLE_QUIT_MS);
                }
            }, REQUEST_TOKEN, 0);
        }
    }

    /** Runs on the worker thread: the values matching constraint. */
    protected abstract FilterResults performFiltering(CharSequence constraint);

    /** Runs on the filter's thread with performFiltering's results. */
    protected abstract void publishResults(CharSequence constraint, FilterResults results);

    /** The text an item puts in an AutoCompleteTextView: its toString, or "" for null. */
    public CharSequence convertResultToString(Object resultValue) {
        return resultValue == null ? "" : resultValue.toString();
    }
}
