package android.os;

import java.util.ArrayList;
import java.util.List;

/**
 * A thread's message loop. The main looper is driven by the macOS run loop: the launcher
 * calls dispatch() from a CFRunLoopTimer when the earliest message is due, so an idle app has
 * no timer and uses no CPU. Other threads (HandlerThread, or prepare() and loop() in app code)
 * run loop(), which waits on the looper until its earliest message is due.
 */
public final class Looper {
    private static final Looper MAIN = new Looper();
    private static final ThreadLocal<Looper> sThreadLocal = new ThreadLocal<>();

    private final List<Message> queue = new ArrayList<>();
    private Thread thread;
    private long nextSeq = 1;
    private long scheduledWake = Long.MAX_VALUE;  // uptime of the pending native wake, if any
    private boolean quitting;  // a background looper asked to stop (quit or quitSafely)

    private Looper() {}

    /** @hide Called once by ActivityThread on the main thread. */
    public static void prepareMainLooper() {
        MAIN.thread = Thread.currentThread();
    }

    public static Looper getMainLooper() { return MAIN; }

    public static Looper myLooper() {
        return MAIN.thread == Thread.currentThread() ? MAIN : sThreadLocal.get();
    }

    /** Gives this thread a looper; loop() then runs it. */
    public static void prepare() {
        if (myLooper() != null) throw new RuntimeException("Only one Looper may be created per thread");
        Looper looper = new Looper();
        looper.thread = Thread.currentThread();
        sThreadLocal.set(looper);
    }

    /**
     * Runs this thread's looper until quit() or quitSafely(). The main looper never runs here:
     * the Mac run loop drives it.
     */
    public static void loop() {
        Looper me = myLooper();
        if (me == null) throw new RuntimeException("No Looper; Looper.prepare() wasn't called on this thread.");
        if (me == MAIN) throw new IllegalStateException("The main looper is driven by the Mac run loop");
        me.loopBackground();
    }

    /** Stops a background looper; messages still queued are dropped. */
    public void quit() {
        if (this == MAIN) throw new IllegalStateException("Main thread not allowed to quit.");
        synchronized (this) {
            quitting = true;
            queue.clear();
            notifyAll();
        }
    }

    /** Stops a background looper once the messages already due have run; later ones are dropped. */
    public void quitSafely() {
        if (this == MAIN) throw new IllegalStateException("Main thread not allowed to quit.");
        synchronized (this) {
            quitting = true;
            long now = SystemClock.uptimeMillis();
            queue.removeIf(m -> m.when > now);
            notifyAll();
        }
    }

    public Thread getThread() { return thread; }

    public boolean isCurrentThread() { return thread == Thread.currentThread(); }

    synchronized void enqueue(Message msg) {
        if (quitting) return;  // as Android: a quitting looper takes no more messages
        msg.seq = nextSeq++;
        int i = 0;
        while (i < queue.size() && queue.get(i).when <= msg.when) {
            i++;
        }
        queue.add(i, msg);
        if (this != MAIN) {
            notifyAll();  // loopBackground re-reads the earliest message
        } else if (msg.when < scheduledWake) {
            scheduleWake(msg.when);
        }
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

    /** A background looper: runs each message when due, waiting on this looper in between. */
    private void loopBackground() {
        while (true) {
            Message next;
            synchronized (this) {
                while (true) {
                    long now = SystemClock.uptimeMillis();
                    if (!queue.isEmpty() && queue.get(0).when <= now) {
                        next = queue.remove(0);
                        break;
                    }
                    if (quitting) return;
                    try {
                        if (queue.isEmpty()) {
                            wait();
                        } else {
                            wait(Math.max(1, queue.get(0).when - now));
                        }
                    } catch (InterruptedException e) {
                        // Woken early: look at the queue again.
                    }
                }
            }
            next.target.dispatchMessage(next);
        }
    }

    private static native void nativeScheduleWake(long delayMillis);
}
