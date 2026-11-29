package android.os;

/** Posts work to a Looper (only the main looper exists on this framework). */
public class Handler {
    public interface Callback {
        boolean handleMessage(Message msg);
    }

    private final Looper looper;
    private final Callback callback;

    public Handler() {
        this(Looper.getMainLooper(), null);
    }

    public Handler(Looper looper) {
        this(looper, null);
    }

    public Handler(Looper looper, Callback callback) {
        if (looper == null) {
            throw new IllegalArgumentException("Looper must not be null");
        }
        this.looper = looper;
        this.callback = callback;
    }

    public final Looper getLooper() { return looper; }

    public void handleMessage(Message msg) {}

    public void dispatchMessage(Message msg) {
        if (msg.callback != null) {
            msg.callback.run();
        } else if (callback == null || !callback.handleMessage(msg)) {
            handleMessage(msg);
        }
    }

    public final boolean post(Runnable r) {
        return postDelayed(r, 0);
    }

    public final boolean postDelayed(Runnable r, long delayMillis) {
        Message m = new Message();
        m.callback = r;
        return sendMessageDelayed(m, delayMillis);
    }

    public final boolean sendMessage(Message msg) {
        return sendMessageDelayed(msg, 0);
    }

    public final boolean sendEmptyMessage(int what) {
        return sendMessage(Message.obtain(this, what));
    }

    public final boolean sendMessageDelayed(Message msg, long delayMillis) {
        msg.target = this;
        msg.when = SystemClock.uptimeMillis() + Math.max(0, delayMillis);
        looper.enqueue(msg);
        return true;
    }

    public final boolean postAtTime(Runnable r, long uptimeMillis) {
        Message m = new Message();
        m.callback = r;
        return sendMessageAtTime(m, uptimeMillis);
    }

    public final boolean sendEmptyMessageDelayed(int what, long delayMillis) {
        return sendMessageDelayed(Message.obtain(this, what), delayMillis);
    }

    public final boolean sendMessageAtTime(Message msg, long uptimeMillis) {
        msg.target = this;
        msg.when = uptimeMillis;
        looper.enqueue(msg);
        return true;
    }

    public final void removeMessages(int what) {
        looper.removeMessages(this, what);
    }

    public final boolean hasMessages(int what) {
        return looper.hasMessages(this, what);
    }

    public final void removeCallbacks(Runnable r) {
        looper.remove(this, r);
    }

    public final void removeCallbacksAndMessages(Object token) {
        looper.remove(this, null);
    }

    public final Message obtainMessage(int what) {
        return Message.obtain(this, what);
    }
}
