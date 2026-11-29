package android.app;

/** Why an earlier process of this app ended. None are recorded here, so none are ever reported. */
public final class ApplicationExitInfo {
    public static final int REASON_UNKNOWN = 0;
    public static final int REASON_EXIT_SELF = 1;
    public static final int REASON_SIGNALED = 2;
    public static final int REASON_LOW_MEMORY = 3;
    public static final int REASON_CRASH = 4;
    public static final int REASON_CRASH_NATIVE = 5;
    public static final int REASON_ANR = 6;
    public static final int REASON_USER_REQUESTED = 10;

    private ApplicationExitInfo() {}

    public int getReason() { return REASON_UNKNOWN; }
    public long getTimestamp() { return 0; }
    public int getPid() { return 0; }
    public String getDescription() { return null; }
    public String getProcessName() { return null; }
    public java.io.InputStream getTraceInputStream() { return null; }
}
