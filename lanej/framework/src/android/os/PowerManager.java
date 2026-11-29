package android.os;

import java.util.concurrent.Executor;

/**
 * Power state. A Mac app is never put in Doze or battery restrictions, so the app counts as
 * exempt from battery optimizations and the device as interactive. Wake locks are counted but
 * hold nothing: macOS keeps a running app's process going while it has work.
 */
public final class PowerManager {
    public static final int PARTIAL_WAKE_LOCK = 0x00000001;
    public static final int SCREEN_DIM_WAKE_LOCK = 0x00000006;
    public static final int SCREEN_BRIGHT_WAKE_LOCK = 0x0000000a;
    public static final int FULL_WAKE_LOCK = 0x0000001a;
    public static final int PROXIMITY_SCREEN_OFF_WAKE_LOCK = 0x00000020;
    public static final int ACQUIRE_CAUSES_WAKEUP = 0x10000000;
    public static final int ON_AFTER_RELEASE = 0x20000000;
    public static final int THERMAL_STATUS_NONE = 0;
    public static final int THERMAL_STATUS_LIGHT = 1;
    public static final int THERMAL_STATUS_MODERATE = 2;
    public static final int THERMAL_STATUS_SEVERE = 3;
    public static final String ACTION_POWER_SAVE_MODE_CHANGED = "android.os.action.POWER_SAVE_MODE_CHANGED";
    public static final String ACTION_DEVICE_IDLE_MODE_CHANGED = "android.os.action.DEVICE_IDLE_MODE_CHANGED";

    public interface OnThermalStatusChangedListener {
        void onThermalStatusChanged(int status);
    }

    public final class WakeLock {
        private final String mTag;
        private boolean mRefCounted = true;
        private int mCount;

        WakeLock(String tag) {
            mTag = tag;
        }

        public synchronized void acquire() {
            if (mRefCounted || mCount == 0) mCount++;
        }

        /** The timeout ends the hold, as on Android. */
        public void acquire(long timeoutMs) {
            acquire();
            new Handler(Looper.getMainLooper()).postDelayed(this::release, timeoutMs);
        }

        public synchronized void release() {
            if (mCount > 0 && (mRefCounted || mCount == 1)) mCount--;
        }

        public void release(int flags) { release(); }
        public synchronized boolean isHeld() { return mCount > 0; }
        public void setReferenceCounted(boolean value) { mRefCounted = value; }
        public void setWorkSource(Object ws) {}

        @Override
        public String toString() { return "WakeLock{" + mTag + " held=" + isHeld() + "}"; }
    }

    /** @hide */
    public PowerManager() {}

    public WakeLock newWakeLock(int levelAndFlags, String tag) { return new WakeLock(tag); }
    public boolean isWakeLockLevelSupported(int level) { return level == PARTIAL_WAKE_LOCK; }
    public boolean isInteractive() { return true; }
    @Deprecated public boolean isScreenOn() { return true; }
    public boolean isPowerSaveMode() { return false; }
    public boolean isDeviceIdleMode() { return false; }
    public boolean isLowPowerStandbyEnabled() { return false; }
    public boolean isIgnoringBatteryOptimizations(String packageName) { return true; }
    public boolean isSustainedPerformanceModeSupported() { return false; }
    public int getCurrentThermalStatus() { return THERMAL_STATUS_NONE; }
    public float getThermalHeadroom(int forecastSeconds) { return Float.NaN; }
    public void addThermalStatusListener(OnThermalStatusChangedListener listener) {}
    public void addThermalStatusListener(Executor executor, OnThermalStatusChangedListener listener) {}
    public void removeThermalStatusListener(OnThermalStatusChangedListener listener) {}
    public int getLocationPowerSaveMode() { return 0; }
    public boolean isRebootingUserspaceSupported() { return false; }
}
