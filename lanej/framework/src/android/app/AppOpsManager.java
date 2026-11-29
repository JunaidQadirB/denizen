package android.app;

/** App operations: every operation an app asks about is allowed here. */
public class AppOpsManager {
    public static final int MODE_ALLOWED = 0;
    public static final int MODE_IGNORED = 1;
    public static final int MODE_ERRORED = 2;
    public static final int MODE_DEFAULT = 3;
    public static final String OPSTR_GET_USAGE_STATS = "android:get_usage_stats";
    public static final String OPSTR_SYSTEM_ALERT_WINDOW = "android:system_alert_window";
    public static final String OPSTR_PICTURE_IN_PICTURE = "android:picture_in_picture";

    /** @hide */
    public AppOpsManager() {}

    public static String permissionToOp(String permission) { return null; }
    public int checkOpNoThrow(String op, int uid, String packageName) { return MODE_ALLOWED; }
    public int unsafeCheckOpNoThrow(String op, int uid, String packageName) { return MODE_ALLOWED; }
    public int noteOpNoThrow(String op, int uid, String packageName) { return MODE_ALLOWED; }
    public int noteProxyOpNoThrow(String op, String proxiedPackageName) { return MODE_ALLOWED; }
    public int noteProxyOpNoThrow(String op, String proxiedPackageName, int proxiedUid) { return MODE_ALLOWED; }
}
