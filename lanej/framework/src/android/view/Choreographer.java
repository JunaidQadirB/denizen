package android.view;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;

/**
 * Frame timing for animations, as Android's Choreographer: callbacks run on
 * a 60 Hz grid of frame times. A frame is scheduled only while callbacks are
 * pending, so when animations end the clock stops and an idle app uses no CPU.
 */
public final class Choreographer {
    public static final int CALLBACK_INPUT = 0;
    public static final int CALLBACK_ANIMATION = 1;
    public static final int CALLBACK_INSETS_ANIMATION = 2;
    public static final int CALLBACK_TRAVERSAL = 3;
    public static final int CALLBACK_COMMIT = 4;
    private static final long FRAME_NANOS = 16_666_667L;

    /** Called with the frame's time, in System.nanoTime units. */
    public interface FrameCallback {
        void doFrame(long frameTimeNanos);
    }

    private static final class Entry {
        final int type;
        final Object action;  // Runnable or FrameCallback
        final Object token;
        final long dueNanos;

        Entry(int type, Object action, Object token, long dueNanos) {
            this.type = type;
            this.action = action;
            this.token = token;
            this.dueNanos = dueNanos;
        }
    }

    private static Choreographer sMain;

    private final Handler mHandler;
    private final List<Entry> mPending = new ArrayList<>();
    private boolean mScheduled;
    private long mLastFrameNanos;
    private final Runnable mFrame = this::doFrame;

    private Choreographer(Looper looper) {
        mHandler = new Handler(looper);
    }

    public static Choreographer getInstance() {
        if (sMain == null) {
            sMain = new Choreographer(Looper.getMainLooper());
        }
        return sMain;
    }

    public static Choreographer getMainThreadInstance() {
        return getInstance();
    }

    public void postFrameCallback(FrameCallback callback) {
        postFrameCallbackDelayed(callback, 0);
    }

    public void postFrameCallbackDelayed(FrameCallback callback, long delayMillis) {
        if (callback == null) throw new IllegalArgumentException("callback must not be null");
        add(new Entry(CALLBACK_ANIMATION, callback, null, System.nanoTime() + delayMillis * 1_000_000L));
    }

    public void removeFrameCallback(FrameCallback callback) {
        remove(-1, callback, null);
    }

    public void postCallback(int callbackType, Runnable action, Object token) {
        postCallbackDelayed(callbackType, action, token, 0);
    }

    public void postCallbackDelayed(int callbackType, Runnable action, Object token, long delayMillis) {
        if (action == null) throw new IllegalArgumentException("action must not be null");
        add(new Entry(callbackType, action, token, System.nanoTime() + delayMillis * 1_000_000L));
    }

    public void removeCallbacks(int callbackType, Runnable action, Object token) {
        remove(callbackType, action, token);
    }

    public long getFrameTime() { return mLastFrameNanos / 1_000_000L; }
    public long getFrameTimeNanos() { return mLastFrameNanos; }
    public long getFrameIntervalNanos() { return FRAME_NANOS; }

    private void add(Entry e) {
        mPending.add(e);
        schedule();
    }

    private void remove(int type, Object action, Object token) {
        for (int i = mPending.size() - 1; i >= 0; i--) {
            Entry e = mPending.get(i);
            if ((type < 0 || e.type == type) && (action == null || e.action == action)
                    && (token == null || e.token == token)) {
                mPending.remove(i);
            }
        }
        if (mPending.isEmpty() && mScheduled) {
            mHandler.removeCallbacks(mFrame);
            mScheduled = false;
        }
    }

    /** The next frame on the grid at or after the earliest due callback. */
    private void schedule() {
        if (mScheduled || mPending.isEmpty()) return;
        long due = Long.MAX_VALUE;
        for (Entry e : mPending) due = Math.min(due, e.dueNanos);
        long now = System.nanoTime();
        long next = Math.max(due, mLastFrameNanos + FRAME_NANOS);
        long delayMs = Math.max(0, (next - now) / 1_000_000L);
        mScheduled = true;
        mHandler.postAtTime(mFrame, SystemClock.uptimeMillis() + delayMs);
    }

    private void doFrame() {
        mScheduled = false;
        long now = System.nanoTime();
        mLastFrameNanos = now;
        List<Entry> due = new ArrayList<>();
        for (int type = CALLBACK_INPUT; type <= CALLBACK_COMMIT; type++) {
            for (int i = 0; i < mPending.size(); i++) {
                Entry e = mPending.get(i);
                if (e.type == type && e.dueNanos <= now) {
                    due.add(e);
                    mPending.remove(i--);
                }
            }
        }
        for (Entry e : due) {
            if (e.action instanceof FrameCallback) {
                ((FrameCallback) e.action).doFrame(now);
            } else {
                ((Runnable) e.action).run();
            }
        }
        schedule();  // callbacks posted during this frame wait for the next one
    }
}
