package android.util;

/** @hide Android's system-log variant of Log; here it writes to the app's log like Log. */
public final class Slog {
    private Slog() {}

    public static int v(String tag, String msg) { return Log.v(tag, msg); }
    public static int d(String tag, String msg) { return Log.d(tag, msg); }
    public static int i(String tag, String msg) { return Log.i(tag, msg); }
    public static int w(String tag, String msg) { return Log.w(tag, msg); }
    public static int w(String tag, String msg, Throwable tr) { return Log.w(tag, msg, tr); }
    public static int e(String tag, String msg) { return Log.e(tag, msg); }
    public static int e(String tag, String msg, Throwable tr) { return Log.e(tag, msg, tr); }
    public static int wtf(String tag, String msg) { return Log.wtf(tag, msg); }
    public static int wtf(String tag, String msg, Throwable tr) { return Log.wtf(tag, msg, tr); }
    public static int wtf(String tag, Throwable tr) { return Log.wtf(tag, tr); }
}
