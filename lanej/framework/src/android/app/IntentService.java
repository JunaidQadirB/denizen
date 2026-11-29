package android.app;

import android.content.Intent;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;

/** Handles each start Intent in turn on a worker thread, then stops itself. Deprecated since API 30. */
@Deprecated
public abstract class IntentService extends Service {
    private final String mName;
    private volatile Looper mServiceLooper;
    private volatile Handler mServiceHandler;
    private boolean mRedelivery;

    public IntentService(String name) {
        mName = name;
    }

    public void setIntentRedelivery(boolean enabled) { mRedelivery = enabled; }

    @Override
    public void onCreate() {
        super.onCreate();
        HandlerThread thread = new HandlerThread("IntentService[" + mName + "]");
        thread.start();
        mServiceLooper = thread.getLooper();
        mServiceHandler = new Handler(mServiceLooper) {
            @Override
            public void handleMessage(Message msg) {
                onHandleIntent((Intent) msg.obj);
                stopSelf(msg.arg1);
            }
        };
    }

    @Override
    public void onStart(Intent intent, int startId) {
        Message msg = mServiceHandler.obtainMessage();
        msg.arg1 = startId;
        msg.obj = intent;
        mServiceHandler.sendMessage(msg);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        onStart(intent, startId);
        return mRedelivery ? START_REDELIVER_INTENT : START_NOT_STICKY;
    }

    @Override
    public void onDestroy() { mServiceLooper.quit(); }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    protected abstract void onHandleIntent(Intent intent);
}
