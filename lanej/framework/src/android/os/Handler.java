package android.os;

/** Posts work to a Looper. */
public class Handler {
    public interface Callback {
        boolean handleMessage(Message msg);
    }

    private final Looper looper;
    private final Callback callback;

    public Handler() {
        this(currentOrMainLooper(), null);
    }

    public Handler(Callback callback) {
        this(currentOrMainLooper(), callback);
    }

    /** This thread's looper. Android throws on a thread without one; the main looper is used here. */
    private static Looper currentOrMainLooper() {
        Looper mine = Looper.myLooper();
        return mine != null ? mine : Looper.getMainLooper();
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

    public final boolean postAtTime(Runnable r, Object token, long uptimeMillis) {
        Message m = Message.obtain(this, r);
        m.obj = token;
        return sendMessageAtTime(m, uptimeMillis);
    }

    public final boolean postDelayed(Runnable r, Object token, long delayMillis) {
        Message m = Message.obtain(this, r);
        m.obj = token;
        return sendMessageDelayed(m, delayMillis);
    }

    /** Runs r before everything already queued. */
    public final boolean postAtFrontOfQueue(Runnable r) {
        return sendMessageAtFrontOfQueue(Message.obtain(this, r));
    }

    public final boolean sendMessageAtFrontOfQueue(Message msg) {
        return sendMessageAtTime(msg, 0);
    }

    public final boolean sendEmptyMessageAtTime(int what, long uptimeMillis) {
        return sendMessageAtTime(Message.obtain(this, what), uptimeMillis);
    }

    public final void removeMessages(int what) {
        looper.removeMessages(this, what, null);
    }

    public final void removeMessages(int what, Object object) {
        looper.removeMessages(this, what, object);
    }

    public final boolean hasMessages(int what) {
        return looper.hasMessages(this, what, null);
    }

    public final boolean hasMessages(int what, Object object) {
        return looper.hasMessages(this, what, object);
    }

    public final boolean hasCallbacks(Runnable r) {
        return looper.hasCallbacks(this, r);
    }

    public final void removeCallbacks(Runnable r) {
        looper.remove(this, r, null);
    }

    public final void removeCallbacks(Runnable r, Object token) {
        looper.remove(this, r, token);
    }

    /** Removes every message and callback whose obj is token; all of them when token is null. */
    public final void removeCallbacksAndMessages(Object token) {
        looper.removeAll(this, token);
    }

    public final Message obtainMessage() { return Message.obtain(this); }
    public final Message obtainMessage(int what) { return Message.obtain(this, what); }
    public final Message obtainMessage(int what, Object obj) { return Message.obtain(this, what, obj); }
    public final Message obtainMessage(int what, int arg1, int arg2) { return Message.obtain(this, what, arg1, arg2); }
    public final Message obtainMessage(int what, int arg1, int arg2, Object obj) { return Message.obtain(this, what, arg1, arg2, obj); }

    public String getMessageName(Message message) {
        return message.callback != null ? message.callback.getClass().getName() : "0x" + Integer.toHexString(message.what);
    }

    /** A Handler whose messages are not held back by sync barriers (there are none here). */
    public static Handler createAsync(Looper looper) { return new Handler(looper); }
    public static Handler createAsync(Looper looper, Callback callback) { return new Handler(looper, callback); }

    @Override
    public String toString() {
        return "Handler (" + getClass().getName() + ") {" + Integer.toHexString(System.identityHashCode(this)) + "}";
    }
}
