package android.os;

/**
 * Counts down to a time in the future, calling onTick every countDownInterval and
 * onFinish at the end, on the thread that started it (its Looper). A tick that would
 * land after the end is skipped; a slow onTick delays the next tick rather than
 * stacking them, as on Android.
 */
public abstract class CountDownTimer {
    private final long mMillisInFuture;
    private final long mCountdownInterval;
    private long mStopTimeInFuture;
    private boolean mCancelled;
    private Handler mHandler;

    public CountDownTimer(long millisInFuture, long countDownInterval) {
        mMillisInFuture = millisInFuture;
        mCountdownInterval = countDownInterval;
    }

    public final synchronized void cancel() {
        mCancelled = true;
        if (mHandler != null) mHandler.removeCallbacks(mTick);
    }

    public final synchronized CountDownTimer start() {
        mCancelled = false;
        if (mMillisInFuture <= 0) {
            onFinish();
            return this;
        }
        mStopTimeInFuture = SystemClock.elapsedRealtime() + mMillisInFuture;
        if (mHandler == null) {
            Looper looper = Looper.myLooper();
            mHandler = new Handler(looper != null ? looper : Looper.getMainLooper());
        }
        mHandler.removeCallbacks(mTick);
        mHandler.post(mTick);
        return this;
    }

    public abstract void onTick(long millisUntilFinished);

    public abstract void onFinish();

    private final Runnable mTick = new Runnable() {
        @Override
        public void run() {
            synchronized (CountDownTimer.this) {
                if (mCancelled) return;
                final long millisLeft = mStopTimeInFuture - SystemClock.elapsedRealtime();
                if (millisLeft <= 0) {
                    onFinish();
                    return;
                }
                long lastTickStart = SystemClock.elapsedRealtime();
                onTick(millisLeft);
                long lastTickDuration = SystemClock.elapsedRealtime() - lastTickStart;
                long delay;
                if (millisLeft < mCountdownInterval) {
                    // Just wait until done.
                    delay = millisLeft - lastTickDuration;
                    if (delay < 0) delay = 0;
                } else {
                    delay = mCountdownInterval - lastTickDuration;
                    // A tick longer than the interval skips to the next interval.
                    while (delay < 0) delay += mCountdownInterval;
                }
                if (!mCancelled) mHandler.postDelayed(this, delay);
            }
        }
    };
}
