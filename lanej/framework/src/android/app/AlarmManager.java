package android.app;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;

/**
 * Alarms, delivered in-process: an alarm fires through the main looper at its time while the
 * app runs (its PendingIntent is sent, or its listener called on the given handler). Nothing
 * wakes or starts a stopped app on the Mac, so alarms end with the process; a repeating alarm
 * re-arms itself after each delivery.
 */
public class AlarmManager {
    public static final int RTC_WAKEUP = 0;
    public static final int RTC = 1;
    public static final int ELAPSED_REALTIME_WAKEUP = 2;
    public static final int ELAPSED_REALTIME = 3;
    public static final long INTERVAL_FIFTEEN_MINUTES = 15 * 60 * 1000L;
    public static final long INTERVAL_HALF_HOUR = 2 * INTERVAL_FIFTEEN_MINUTES;
    public static final long INTERVAL_HOUR = 2 * INTERVAL_HALF_HOUR;
    public static final long INTERVAL_HALF_DAY = 12 * INTERVAL_HOUR;
    public static final long INTERVAL_DAY = 2 * INTERVAL_HALF_DAY;
    public static final String ACTION_NEXT_ALARM_CLOCK_CHANGED = "android.app.action.NEXT_ALARM_CLOCK_CHANGED";
    public static final String ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED";

    public interface OnAlarmListener {
        void onAlarm();
    }

    public static final class AlarmClockInfo {
        private final long mTriggerTime;
        private final PendingIntent mShowIntent;

        public AlarmClockInfo(long triggerTime, PendingIntent showIntent) {
            mTriggerTime = triggerTime;
            mShowIntent = showIntent;
        }

        public long getTriggerTime() { return mTriggerTime; }
        public PendingIntent getShowIntent() { return mShowIntent; }
    }

    /** One scheduled alarm: a PendingIntent or a listener, at a time, maybe repeating. */
    private final class Alarm implements Runnable {
        final int type;
        long triggerAt;
        final long interval;  // 0: once
        final PendingIntent operation;
        final OnAlarmListener listener;
        final Handler listenerHandler;
        final AlarmClockInfo clock;

        Alarm(int type, long triggerAt, long interval, PendingIntent operation, OnAlarmListener listener,
                Handler listenerHandler, AlarmClockInfo clock) {
            this.type = type;
            this.triggerAt = triggerAt;
            this.interval = interval;
            this.operation = operation;
            this.listener = listener;
            this.listenerHandler = listenerHandler;
            this.clock = clock;
        }

        @Override
        public void run() {
            synchronized (AlarmManager.this) {
                if (!mAlarms.contains(this)) return;  // canceled meanwhile
                if (interval > 0) {
                    triggerAt += interval;
                    schedule(this);
                } else {
                    mAlarms.remove(this);
                }
            }
            if (listener != null) {
                Handler h = listenerHandler != null ? listenerHandler : mHandler;
                h.post(listener::onAlarm);
            } else if (operation != null) {
                try {
                    operation.send();
                } catch (PendingIntent.CanceledException e) {
                    Log.w("AlarmManager", "alarm's PendingIntent was canceled", e);
                }
            }
        }
    }

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final List<Alarm> mAlarms = new ArrayList<>();

    AlarmManager() {}

    /** Delay in ms until triggerAt, in the clock its type uses. */
    private static long delayUntil(int type, long triggerAt) {
        long now = type == RTC || type == RTC_WAKEUP ? System.currentTimeMillis() : SystemClock.elapsedRealtime();
        return Math.max(0, triggerAt - now);
    }

    private void schedule(Alarm a) {
        mHandler.removeCallbacks(a);
        mHandler.postDelayed(a, delayUntil(a.type, a.triggerAt));
    }

    /** As on Android: a new alarm for the same PendingIntent (or listener) replaces the old one. */
    private synchronized void add(Alarm a) {
        removeMatching(a.operation, a.listener);
        mAlarms.add(a);
        schedule(a);
    }

    private void removeMatching(PendingIntent operation, OnAlarmListener listener) {
        for (int i = mAlarms.size() - 1; i >= 0; i--) {
            Alarm a = mAlarms.get(i);
            boolean same = operation != null ? operation.equals(a.operation) : listener != null && listener == a.listener;
            if (same) {
                mHandler.removeCallbacks(a);
                mAlarms.remove(i);
            }
        }
    }

    public void set(int type, long triggerAtMillis, PendingIntent operation) {
        add(new Alarm(type, triggerAtMillis, 0, operation, null, null, null));
    }

    public void set(int type, long triggerAtMillis, String tag, OnAlarmListener listener, Handler targetHandler) {
        add(new Alarm(type, triggerAtMillis, 0, null, listener, targetHandler, null));
    }

    public void setExact(int type, long triggerAtMillis, PendingIntent operation) { set(type, triggerAtMillis, operation); }

    public void setExact(int type, long triggerAtMillis, String tag, OnAlarmListener listener, Handler targetHandler) {
        set(type, triggerAtMillis, tag, listener, targetHandler);
    }

    public void setAndAllowWhileIdle(int type, long triggerAtMillis, PendingIntent operation) {
        set(type, triggerAtMillis, operation);
    }

    public void setExactAndAllowWhileIdle(int type, long triggerAtMillis, PendingIntent operation) {
        set(type, triggerAtMillis, operation);
    }

    public void setWindow(int type, long windowStartMillis, long windowLengthMillis, PendingIntent operation) {
        set(type, windowStartMillis, operation);
    }

    public void setWindow(int type, long windowStartMillis, long windowLengthMillis, String tag,
            OnAlarmListener listener, Handler targetHandler) {
        set(type, windowStartMillis, tag, listener, targetHandler);
    }

    public void setRepeating(int type, long triggerAtMillis, long intervalMillis, PendingIntent operation) {
        add(new Alarm(type, triggerAtMillis, Math.max(1, intervalMillis), operation, null, null, null));
    }

    public void setInexactRepeating(int type, long triggerAtMillis, long intervalMillis, PendingIntent operation) {
        setRepeating(type, triggerAtMillis, intervalMillis, operation);
    }

    public void setAlarmClock(AlarmClockInfo info, PendingIntent operation) {
        add(new Alarm(RTC_WAKEUP, info.getTriggerTime(), 0, operation, null, null, info));
    }

    public synchronized void cancel(PendingIntent operation) { removeMatching(operation, null); }
    public synchronized void cancel(OnAlarmListener listener) { removeMatching(null, listener); }

    public synchronized AlarmClockInfo getNextAlarmClock() {
        AlarmClockInfo next = null;
        for (Alarm a : mAlarms) {
            if (a.clock != null && (next == null || a.clock.getTriggerTime() < next.getTriggerTime())) next = a.clock;
        }
        return next;
    }

    /** Exact alarms need no special permission here. */
    public boolean canScheduleExactAlarms() { return true; }

    public void setTimeZone(String timeZone) {}
    public void setTime(long millis) {}
}
