package android.app;

import android.content.ComponentName;
import android.content.Intent;
import android.system.Os;
import android.system.OsConstants;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The activity service. An app here is one process with one task, so the lists it reports hold
 * that process at most, and the memory figures are the Mac's.
 */
public class ActivityManager {
    /** Megabytes an app may use for its Java heap, as a large-memory Android device reports. */
    private static final int MEMORY_CLASS_MB = 512;

    /** @hide */
    public ActivityManager() {}

    public boolean isLowRamDevice() { return false; }
    /** @hide */
    public static boolean isLowRamDeviceStatic() { return false; }
    public int getMemoryClass() { return MEMORY_CLASS_MB; }
    public int getLargeMemoryClass() { return MEMORY_CLASS_MB; }
    public int getLauncherLargeIconSize() { return 192; }
    public int getLauncherLargeIconDensity() { return 640; }
    public static boolean isRunningInTestHarness() { return false; }
    public static boolean isUserAMonkey() { return false; }
    public boolean isBackgroundRestricted() { return false; }
    public boolean clearApplicationUserData() { return false; }

    public void getMemoryInfo(MemoryInfo outInfo) {
        long page = sysconf(OsConstants._SC_PAGESIZE);
        long total = page * sysconf(OsConstants._SC_PHYS_PAGES);
        long avail = page * sysconf(OsConstants._SC_AVPHYS_PAGES);
        outInfo.totalMem = total;
        outInfo.availMem = avail > 0 ? avail : total / 2;  // macOS has no _SC_AVPHYS_PAGES figure
        outInfo.threshold = total / 16;
        outInfo.lowMemory = outInfo.availMem < outInfo.threshold;
    }

    private static long sysconf(int name) {
        try {
            return Math.max(0, Os.sysconf(name));
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** This process, in the foreground while it runs. */
    public List<RunningAppProcessInfo> getRunningAppProcesses() {
        RunningAppProcessInfo info = new RunningAppProcessInfo(ActivityThread.currentPackageName(),
                android.os.Process.myPid(), new String[] {ActivityThread.currentPackageName()});
        info.uid = android.os.Process.myUid();
        return new ArrayList<>(Collections.singletonList(info));
    }

    public static void getMyMemoryState(RunningAppProcessInfo outState) {
        outState.processName = ActivityThread.currentPackageName();
        outState.pid = android.os.Process.myPid();
        outState.uid = android.os.Process.myUid();
        outState.importance = RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
        outState.lastTrimLevel = 0;
    }

    /**
     * Memory of each pid: this process's figures for its own pid, empty figures for others (no
     * other app's process is visible here), as Android reports pids it cannot read.
     */
    public android.os.Debug.MemoryInfo[] getProcessMemoryInfo(int[] pids) {
        android.os.Debug.MemoryInfo[] out = new android.os.Debug.MemoryInfo[pids.length];
        for (int i = 0; i < pids.length; i++) {
            out[i] = new android.os.Debug.MemoryInfo();
            if (pids[i] == android.os.Process.myPid()) android.os.Debug.getMemoryInfo(out[i]);
        }
        return out;
    }

    public List<AppTask> getAppTasks() { return new ArrayList<>(); }
    @Deprecated public List<RunningServiceInfo> getRunningServices(int maxNum) { return new ArrayList<>(); }
    public List<ApplicationExitInfo> getHistoricalProcessExitReasons(String packageName, int pid, int maxNum) { return new ArrayList<>(); }
    public List<ApplicationStartInfo> getHistoricalProcessStartReasons(int maxNum) { return new ArrayList<>(); }
    public void killBackgroundProcesses(String packageName) {}

    public static class MemoryInfo {
        public long availMem;
        public long totalMem;
        public long threshold;
        public boolean lowMemory;

        public MemoryInfo() {}
    }

    public static class RunningAppProcessInfo {
        public static final int IMPORTANCE_FOREGROUND = 100;
        public static final int IMPORTANCE_FOREGROUND_SERVICE = 125;
        public static final int IMPORTANCE_VISIBLE = 200;
        public static final int IMPORTANCE_PERCEPTIBLE = 230;
        public static final int IMPORTANCE_SERVICE = 300;
        public static final int IMPORTANCE_CACHED = 400;
        public static final int IMPORTANCE_GONE = 1000;

        public String processName;
        public int pid;
        public int uid;
        public String[] pkgList;
        public int importance = IMPORTANCE_FOREGROUND;
        public int lastTrimLevel;
        public int importanceReasonCode;

        public RunningAppProcessInfo() {}

        public RunningAppProcessInfo(String processName, int pid, String[] pkgList) {
            this.processName = processName;
            this.pid = pid;
            this.pkgList = pkgList;
        }
    }

    public static class RunningServiceInfo {
        public ComponentName service;
        public int pid;
        public int uid;
        public String process;
        public boolean foreground;
        public boolean started;

        public RunningServiceInfo() {}
    }

    public static class RecentTaskInfo {
        public int id;
        public int persistentId;
        public Intent baseIntent;
        public ComponentName origActivity;
        public ComponentName baseActivity;
        public ComponentName topActivity;
        public int numActivities;

        public RecentTaskInfo() {}
    }

    /** The app's one task; it cannot be removed from a Recents list that does not exist here. */
    public static class AppTask {
        AppTask() {}

        public RecentTaskInfo getTaskInfo() { return new RecentTaskInfo(); }
        public void finishAndRemoveTask() {}
        public void setExcludeFromRecents(boolean exclude) {}
        public void moveToFront() {}
    }

    /** Recents label, icon and color; kept, since there is no Recents screen to show them. */
    public static class TaskDescription {
        private final String mLabel;
        private final int mPrimaryColor;

        public TaskDescription() { this(null, 0); }
        public TaskDescription(String label) { this(label, 0); }
        public TaskDescription(String label, int iconRes, int colorPrimary) { this(label, colorPrimary); }
        public TaskDescription(String label, android.graphics.Bitmap icon, int colorPrimary) { this(label, colorPrimary); }
        public TaskDescription(String label, android.graphics.Bitmap icon) { this(label, 0); }

        private TaskDescription(String label, int primaryColor) {
            mLabel = label;
            mPrimaryColor = primaryColor;
        }

        public String getLabel() { return mLabel; }
        public int getPrimaryColor() { return mPrimaryColor; }
    }
}
