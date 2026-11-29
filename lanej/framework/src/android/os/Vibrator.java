package android.os;

/**
 * The device's vibrator. A Mac has none (trackpad haptics answer only while a
 * finger is on the trackpad), so this is the one an Android device without a
 * vibrator gets: hasVibrator() is false and every vibration is a no-op.
 */
public abstract class Vibrator {
    public Vibrator() {}

    public abstract boolean hasVibrator();

    public boolean hasAmplitudeControl() { return false; }

    @Deprecated
    public void vibrate(long milliseconds) {
        vibrate(VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    @Deprecated
    public void vibrate(long[] pattern, int repeat) {
        vibrate(VibrationEffect.createWaveform(pattern, repeat));
    }

    public abstract void vibrate(VibrationEffect effect);

    public abstract void cancel();

    /** The vibrator getSystemService(VIBRATOR_SERVICE) returns. */
    public static final class None extends Vibrator {
        @Override public boolean hasVibrator() { return false; }
        @Override public void vibrate(VibrationEffect effect) {}
        @Override public void cancel() {}
    }
}
