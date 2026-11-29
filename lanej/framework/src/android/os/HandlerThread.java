package android.os;

/** A thread with a Looper of its own, for posting work to through a Handler. */
public class HandlerThread extends Thread {
    private final int mPriority;
    private Looper mLooper;
    private Handler mHandler;
    private int mTid = -1;

    public HandlerThread(String name) {
        this(name, Process.THREAD_PRIORITY_DEFAULT);
    }

    public HandlerThread(String name, int priority) {
        super(name);
        mPriority = priority;
    }

    /** Called on this thread after its Looper is ready, before it starts looping. */
    protected void onLooperPrepared() {}

    @Override
    public void run() {
        mTid = Process.myTid();
        Looper.prepare();
        synchronized (this) {
            mLooper = Looper.myLooper();
            notifyAll();
        }
        Process.setThreadPriority(mPriority);
        onLooperPrepared();
        Looper.loop();
        mTid = -1;
    }

    /** This thread's Looper, waiting for the thread to create it; null if the thread is not alive. */
    public Looper getLooper() {
        if (!isAlive()) return null;
        boolean interrupted = false;
        synchronized (this) {
            while (isAlive() && mLooper == null) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
        }
        if (interrupted) Thread.currentThread().interrupt();
        return mLooper;
    }

    public Handler getThreadHandler() {
        if (mHandler == null) mHandler = new Handler(getLooper());
        return mHandler;
    }

    public boolean quit() {
        Looper looper = getLooper();
        if (looper == null) return false;
        looper.quit();
        return true;
    }

    public boolean quitSafely() {
        Looper looper = getLooper();
        if (looper == null) return false;
        looper.quitSafely();
        return true;
    }

    public int getThreadId() { return mTid; }
}
