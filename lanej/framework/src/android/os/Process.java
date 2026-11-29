package android.os;

/** This process. Android's uid model does not exist here: the app has one fixed uid. */
public class Process {
    public static final int SYSTEM_UID = 1000;
    public static final int FIRST_APPLICATION_UID = 10000;
    public static final int THREAD_PRIORITY_DEFAULT = 0;
    public static final int THREAD_PRIORITY_BACKGROUND = 10;
    public static final int THREAD_PRIORITY_DISPLAY = -4;
    public static final int THREAD_PRIORITY_URGENT_DISPLAY = -8;
    public static final int THREAD_PRIORITY_LOWEST = 19;

    public static int myPid() { return android.system.Os.getpid(); }
    public static int myTid() { return android.system.Os.gettid(); }
    public static int myUid() { return FIRST_APPLICATION_UID; }
    public static UserHandle myUserHandle() { return UserHandle.OWNER; }
    public static boolean is64Bit() { return true; }
    public static long getElapsedCpuTime() { return SystemClock.elapsedRealtime(); }
    public static long getStartElapsedRealtime() { return 0; }
    public static long getStartUptimeMillis() { return 0; }
    public static long getStartRequestedUptimeMillis() { return 0; }
    /** No isolated (sandboxed service) processes here: an app is one process. */
    public static boolean isIsolated() { return false; }
    public static void setThreadPriority(int priority) {}
    public static void setThreadPriority(int tid, int priority) {}
    public static int getThreadPriority(int tid) { return THREAD_PRIORITY_DEFAULT; }
    public static void killProcess(int pid) { if (pid == myPid()) System.exit(0); }
    public static void sendSignal(int pid, int signal) {}
}
