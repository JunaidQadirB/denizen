package android.app;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.IBinder;

/**
 * A background component, run in this process while the app runs: started
 * services get onCreate and onStartCommand, bound ones onBind. Foreground
 * notifications are accepted and not shown yet. Services stop when the app's
 * window closes (there is no process left to run them in).
 */
public abstract class Service extends ContextWrapper {
    public static final int START_STICKY_COMPATIBILITY = 0;
    public static final int START_STICKY = 1;
    public static final int START_NOT_STICKY = 2;
    public static final int START_REDELIVER_INTENT = 3;
    public static final int START_FLAG_REDELIVERY = 1;
    public static final int START_FLAG_RETRY = 2;
    public static final int STOP_FOREGROUND_REMOVE = 1;
    public static final int STOP_FOREGROUND_DETACH = 2;

    private ActivityThread mThread;
    private Application mApplication;
    private int mLastStartId;

    public Service() {
        super(null);
    }

    final void attach(Context base, ActivityThread thread, Application application) {
        attachBaseContext(base);
        mThread = thread;
        mApplication = application;
    }

    final int nextStartId() { return ++mLastStartId; }

    public final Application getApplication() { return mApplication; }

    public void onCreate() {}

    @Deprecated
    public void onStart(Intent intent, int startId) {}

    public int onStartCommand(Intent intent, int flags, int startId) {
        onStart(intent, startId);
        return START_STICKY;
    }

    public void onDestroy() {}
    public void onConfigurationChanged(Configuration newConfig) {}
    public void onLowMemory() {}
    public void onTrimMemory(int level) {}
    public abstract IBinder onBind(Intent intent);
    public boolean onUnbind(Intent intent) { return false; }
    public void onRebind(Intent intent) {}
    public void onTaskRemoved(Intent rootIntent) {}

    public final void stopSelf() { mThread.stopService(this); }
    public final void stopSelf(int startId) { if (startId == mLastStartId) stopSelf(); }
    public final boolean stopSelfResult(int startId) { stopSelf(startId); return startId == mLastStartId; }
    public final void startForeground(int id, Notification notification) {}
    public final void startForeground(int id, Notification notification, int foregroundServiceType) {}
    public final void stopForeground(boolean removeNotification) {}
    public final void stopForeground(int flags) {}
}
