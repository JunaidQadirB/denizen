package android.os;

import java.util.ArrayList;
import java.util.List;

/**
 * The main thread's message loop, driven by the macOS run loop: the launcher
 * calls dispatch() from a CFRunLoopTimer when the earliest message is due, so
 * an idle app has no timer and uses no CPU. Only the main looper exists.
 */
public final class Looper {
    private static final Looper MAIN = new Looper();

    private final List<Message> queue = new ArrayList<>();
    private Thread thread;

    private Looper() {}

    /** @hide Called once by ActivityThread on the main thread. */
    public static void prepareMainLooper() {
        MAIN.thread = Thread.currentThread();
    }

    public static Looper getMainLooper() { return MAIN; }

    public static Looper myLooper() {
        return MAIN.thread == Thread.currentThread() ? MAIN : null;
    }

    public Thread getThread() { return thread; }

    public boolean isCurrentThread() { return thread == Thread.currentThread(); }

    synchronized void enqueue(Message msg) {
        int i = 0;
        while (i < queue.size() && queue.get(i).when <= msg.when) {
            i++;
        }
        queue.add(i, msg);
        if (i == 0) {
            nativeScheduleWake(Math.max(0, msg.when - SystemClock.uptimeMillis()));
        }
    }

    synchronized void remove(Handler handler, Runnable r, Object token) {
        for (int i = queue.size() - 1; i >= 0; i--) {
            Message m = queue.get(i);
            if (m.target == handler && m.callback == r && (token == null || m.obj == token)) {
                queue.remove(i);
            }
        }
    }

    synchronized void removeAll(Handler handler, Object token) {
        for (int i = queue.size() - 1; i >= 0; i--) {
            Message m = queue.get(i);
            if (m.target == handler && (token == null || m.obj == token)) {
                queue.remove(i);
            }
        }
    }

    synchronized void removeMessages(Handler handler, int what, Object object) {
        for (int i = queue.size() - 1; i >= 0; i--) {
            Message m = queue.get(i);
            if (m.target == handler && m.callback == null && m.what == what && (object == null || m.obj == object)) {
                queue.remove(i);
            }
        }
    }

    synchronized boolean hasMessages(Handler handler, int what, Object object) {
        for (Message m : queue) {
            if (m.target == handler && m.callback == null && m.what == what && (object == null || m.obj == object)) {
                return true;
            }
        }
        return false;
    }

    synchronized boolean hasCallbacks(Handler handler, Runnable r) {
        for (Message m : queue) {
            if (m.target == handler && m.callback == r) return true;
        }
        return false;
    }

    /** @hide Runs every due message; called by the launcher on the main thread. */
    public static void dispatch() {
        MAIN.dispatchDue();
    }

    private void dispatchDue() {
        while (true) {
            Message next;
            synchronized (this) {
                if (queue.isEmpty()) {
                    return;
                }
                next = queue.get(0);
                long delay = next.when - SystemClock.uptimeMillis();
                if (delay > 0) {
                    nativeScheduleWake(delay);
                    return;
                }
                queue.remove(0);
            }
            next.target.dispatchMessage(next);
        }
    }

    private static native void nativeScheduleWake(long delayMillis);
}
