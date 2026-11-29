package android.database.sqlite;

/**
 * @hide The aconfig flags AOSP's SQLite code reads (generated on Android). Each takes its
 * long-standing behaviour: the newer paths behind them are off.
 */
public final class Flags {
    public static final String FLAG_SQLITE_APIS_35 = "android.database.sqlite.sqlite_apis_35";
    public static final String FLAG_CONCURRENT_OPEN_HELPER = "android.database.sqlite.concurrent_open_helper";
    public static final String FLAG_NO_CHECKPOINT_ON_FINALIZE = "android.database.sqlite.no_checkpoint_on_finalize";

    private Flags() {}

    public static boolean sqliteApis35() { return true; }
    public static boolean concurrentOpenHelper() { return false; }
    public static boolean noCheckpointOnFinalize() { return false; }
}
