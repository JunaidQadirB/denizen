package android.media;

/** A frame position and the System.nanoTime() at which it was played. */
public final class AudioTimestamp {
    public static final int TIMEBASE_MONOTONIC = 0;
    public static final int TIMEBASE_BOOTTIME = 1;

    public long framePosition;
    public long nanoTime;

    public AudioTimestamp() {}
}
