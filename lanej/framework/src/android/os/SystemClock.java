package android.os;

/** Monotonic clocks, as in Android. */
public final class SystemClock {
    private SystemClock() {}

    public static long uptimeMillis() { return System.nanoTime() / 1000000L; }
    public static long elapsedRealtime() { return System.nanoTime() / 1000000L; }
    public static long elapsedRealtimeNanos() { return System.nanoTime(); }

    public static void sleep(long ms) {
        long end = uptimeMillis() + ms;
        while (true) {
            long left = end - uptimeMillis();
            if (left <= 0) return;
            try {
                Thread.sleep(left);
            } catch (InterruptedException e) {
                // Android's SystemClock.sleep ignores interrupts; keep sleeping.
            }
        }
    }
}
