package android.os;

import java.util.ArrayDeque;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Background work with results delivered on the main thread, as on Android:
 * onPreExecute and onPostExecute (or onCancelled) run on the main looper,
 * doInBackground on an executor. execute() runs tasks one at a time
 * (SERIAL_EXECUTOR); THREAD_POOL_EXECUTOR runs them in parallel. Pool threads
 * end after 30 s idle, so an idle app keeps none.
 */
public abstract class AsyncTask<Params, Progress, Result> {
    public enum Status { PENDING, RUNNING, FINISHED }

    private static final int MESSAGE_POST_RESULT = 1;
    private static final int MESSAGE_POST_PROGRESS = 2;

    private static final ThreadFactory THREAD_FACTORY = new ThreadFactory() {
        private final AtomicInteger mCount = new AtomicInteger(1);

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "AsyncTask #" + mCount.getAndIncrement());
            t.setDaemon(true);
            return t;
        }
    };

    public static final Executor THREAD_POOL_EXECUTOR;

    static {
        BlockingQueue<Runnable> queue = new LinkedBlockingQueue<>();
        ThreadPoolExecutor pool = new ThreadPoolExecutor(4, 4, 30, TimeUnit.SECONDS, queue, THREAD_FACTORY);
        pool.allowCoreThreadTimeOut(true);
        THREAD_POOL_EXECUTOR = pool;
    }

    public static final Executor SERIAL_EXECUTOR = new SerialExecutor();

    private static volatile Executor sDefaultExecutor = SERIAL_EXECUTOR;
    private static Handler sHandler;

    private final Callable<Result> mWorker;
    private final FutureTask<Result> mFuture;
    private final Handler mHandler;
    private volatile Status mStatus = Status.PENDING;
    private final AtomicBoolean mCancelled = new AtomicBoolean();
    private final AtomicBoolean mTaskInvoked = new AtomicBoolean();
    private Params[] mParams;

    private static final class SerialExecutor implements Executor {
        private final ArrayDeque<Runnable> mTasks = new ArrayDeque<>();
        private Runnable mActive;

        @Override
        public synchronized void execute(Runnable r) {
            mTasks.offer(() -> {
                try {
                    r.run();
                } finally {
                    scheduleNext();
                }
            });
            if (mActive == null) scheduleNext();
        }

        private synchronized void scheduleNext() {
            mActive = mTasks.poll();
            if (mActive != null) THREAD_POOL_EXECUTOR.execute(mActive);
        }
    }

    private static synchronized Handler mainHandler() {
        if (sHandler == null) sHandler = new Handler(Looper.getMainLooper(), AsyncTask::handle);
        return sHandler;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean handle(Message msg) {
        Object[] payload = (Object[]) msg.obj;
        AsyncTask task = (AsyncTask) payload[0];
        switch (msg.what) {
            case MESSAGE_POST_RESULT:
                task.finish(payload[1]);
                return true;
            case MESSAGE_POST_PROGRESS:
                task.onProgressUpdate((Object[]) payload[1]);
                return true;
            default:
                return false;
        }
    }

    public AsyncTask() {
        this((Looper) null);
    }

    public AsyncTask(Handler handler) {
        this(handler != null ? handler.getLooper() : null);
    }

    public AsyncTask(Looper callbackLooper) {
        mHandler = callbackLooper == null || callbackLooper == Looper.getMainLooper()
                ? mainHandler() : new Handler(callbackLooper, AsyncTask::handle);
        mWorker = () -> {
            mTaskInvoked.set(true);
            Result result = null;
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                result = doInBackground(mParams);
            } catch (RuntimeException | Error t) {
                mCancelled.set(true);
                throw t;
            } finally {
                postResult(result);
            }
            return result;
        };
        mFuture = new FutureTask<Result>(mWorker) {
            @Override
            protected void done() {
                // A task cancelled before it started never ran its worker: deliver onCancelled now.
                if (!mTaskInvoked.get()) postResult(null);
            }
        };
    }

    private void postResult(Result result) {
        mHandler.obtainMessage(MESSAGE_POST_RESULT, new Object[] {this, result}).sendToTarget();
    }

    public final Status getStatus() {
        return mStatus;
    }

    protected abstract Result doInBackground(Params... params);

    protected void onPreExecute() {}

    protected void onPostExecute(Result result) {}

    protected void onProgressUpdate(Progress... values) {}

    protected void onCancelled(Result result) {
        onCancelled();
    }

    protected void onCancelled() {}

    public final boolean isCancelled() {
        return mCancelled.get();
    }

    public final boolean cancel(boolean mayInterruptIfRunning) {
        mCancelled.set(true);
        return mFuture.cancel(mayInterruptIfRunning);
    }

    public final Result get() throws InterruptedException, ExecutionException {
        return mFuture.get();
    }

    public final Result get(long timeout, TimeUnit unit)
            throws InterruptedException, ExecutionException, TimeoutException {
        return mFuture.get(timeout, unit);
    }

    @SafeVarargs
    public final AsyncTask<Params, Progress, Result> execute(Params... params) {
        return executeOnExecutor(sDefaultExecutor, params);
    }

    @SafeVarargs
    public final AsyncTask<Params, Progress, Result> executeOnExecutor(Executor exec, Params... params) {
        if (mStatus != Status.PENDING) {
            throw new IllegalStateException(mStatus == Status.RUNNING
                    ? "Cannot execute task: the task is already running."
                    : "Cannot execute task: the task has already been executed (a task can be executed only once)");
        }
        mStatus = Status.RUNNING;
        onPreExecute();
        mParams = params;
        exec.execute(mFuture);
        return this;
    }

    public static void execute(Runnable runnable) {
        sDefaultExecutor.execute(runnable);
    }

    @SafeVarargs
    protected final void publishProgress(Progress... values) {
        if (!isCancelled()) {
            mHandler.obtainMessage(MESSAGE_POST_PROGRESS, new Object[] {this, values}).sendToTarget();
        }
    }

    private void finish(Result result) {
        if (mStatus == Status.FINISHED) return;  // delivered once, by the worker or by done()
        if (isCancelled()) {
            onCancelled(result);
        } else {
            onPostExecute(result);
        }
        mStatus = Status.FINISHED;
    }
}
