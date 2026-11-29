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
    private long nextSeq = 1;
    private long scheduledWake = Long.MAX_VALUE;  // uptime of the pending native wake, if any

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
        msg.seq = nextSeq++;
        int i = 0;
        while (i < queue.size() && queue.get(i).when <= msg.when) {
            i++;
        }
        queue.add(i, msg);
        if (msg.when < scheduledWake) scheduleWake(msg.when);
    }

    /** Sets the native wake for {@code when} (uptime ms); callers hold the lock. */
    private void scheduleWake(long when) {
        scheduledWake = when;
        nativeScheduleWake(Math.max(0, when - SystemClock.uptimeMillis()));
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

    /**
     * Runs the messages that were already queued and due when this pass began.
     * A message posted while it runs, even with no delay, waits for the next
     * pass: the run loop handles input and draws in between, as Android's
     * queue lets input and frames in between a runnable that reposts itself.
     */
    private void dispatchDue() {
        long now;
        long lastSeq;
        synchronized (this) {
            now = SystemClock.uptimeMillis();
            scheduledWake = Long.MAX_VALUE;  // the wake that started this pass has fired
            lastSeq = nextSeq - 1;
        }
        while (true) {
            Message next = null;
            synchronized (this) {
                for (int i = 0; i < queue.size(); i++) {
                    Message m = queue.get(i);
                    if (m.when > now) break;
                    if (m.seq <= lastSeq) {
                        next = queue.remove(i);
                        break;
                    }
                }
                if (next == null) {
                    if (!queue.isEmpty()) {
                        long first = queue.get(0).when;
                        if (first < scheduledWake) scheduleWake(first);
                    }
                    return;
                }
            }
            next.target.dispatchMessage(next);
        }
    }

    private static native void nativeScheduleWake(long delayMillis);
}
