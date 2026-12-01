package android.os;

import java.util.HashMap;
import java.util.Map;

/**
 * Debugging and memory figures. No Java debugger attaches to an app here. Memory comes from the
 * Mac's accounting of this process (task_info): Android's PSS is approximated by the footprint
 * Activity Monitor shows, split into the Java heap, the malloc heap and the rest.
 */
public final class Debug {
    private Debug() {}

    public static boolean isDebuggerConnected() { return false; }
    public static boolean waitingForDebugger() { return false; }
    public static void waitForDebugger() {}
    /** As Android where thread CPU time is not available: -1. */
    public static long threadCpuTimeNanos() { return -1; }

    /** The malloc heap, as Android's native heap is bionic's malloc. */
    public static long getNativeHeapSize() { return taskMemoryKb()[2] * 1024; }
    public static long getNativeHeapAllocatedSize() { return taskMemoryKb()[2] * 1024; }
    public static long getNativeHeapFreeSize() { return 0; }
    /** The process's footprint, in kB. */
    public static long getPss() { return taskMemoryKb()[0]; }

    /** This process's figures (ActivityManager.getProcessMemoryInfo reports the same). */
    public static void getMemoryInfo(MemoryInfo memoryInfo) {
        long[] kb = taskMemoryKb();
        Runtime rt = Runtime.getRuntime();
        int javaKb = (int) ((rt.totalMemory() - rt.freeMemory()) / 1024);
        int nativeKb = (int) kb[2];
        int footprint = (int) kb[0];
        memoryInfo.dalvikPss = javaKb;
        memoryInfo.dalvikPrivateDirty = javaKb;
        memoryInfo.nativePss = nativeKb;
        memoryInfo.nativePrivateDirty = nativeKb;
        memoryInfo.otherPss = Math.max(0, footprint - javaKb - nativeKb);
        memoryInfo.otherPrivateDirty = memoryInfo.otherPss;
        memoryInfo.dalvikSharedDirty = 0;
        memoryInfo.nativeSharedDirty = 0;
        memoryInfo.otherSharedDirty = 0;
    }

    /** {footprint, resident, malloc in use} in kB, zeros when the Mac does not say. */
    private static long[] taskMemoryKb() {
        long[] kb = new long[3];
        nativeGetTaskMemory(kb);
        return kb;
    }

    private static native void nativeGetTaskMemory(long[] outKb);

    /** Memory use by category, in kB. */
    public static class MemoryInfo implements Parcelable {
        public int dalvikPss;
        public int dalvikSwappablePss;
        public int dalvikPrivateDirty;
        public int dalvikSharedDirty;
        public int dalvikPrivateClean;
        public int dalvikSharedClean;
        public int nativePss;
        public int nativeSwappablePss;
        public int nativePrivateDirty;
        public int nativeSharedDirty;
        public int nativePrivateClean;
        public int nativeSharedClean;
        public int otherPss;
        public int otherSwappablePss;
        public int otherPrivateDirty;
        public int otherSharedDirty;
        public int otherPrivateClean;
        public int otherSharedClean;

        public MemoryInfo() {}

        public int getTotalPss() { return dalvikPss + nativePss + otherPss; }
        public int getTotalUss() { return getTotalPrivateDirty() + getTotalPrivateClean(); }
        public int getTotalSwappablePss() { return dalvikSwappablePss + nativeSwappablePss + otherSwappablePss; }
        public int getTotalPrivateDirty() { return dalvikPrivateDirty + nativePrivateDirty + otherPrivateDirty; }
        public int getTotalSharedDirty() { return dalvikSharedDirty + nativeSharedDirty + otherSharedDirty; }
        public int getTotalPrivateClean() { return dalvikPrivateClean + nativePrivateClean + otherPrivateClean; }
        public int getTotalSharedClean() { return dalvikSharedClean + nativeSharedClean + otherSharedClean; }
        public int getTotalSwappedOut() { return 0; }
        public int getTotalSwappedOutPss() { return 0; }

        /** Android's summary.* figures, in kB as decimal strings; null for other names. */
        public String getMemoryStat(String statName) {
            return getMemoryStats().get(statName);
        }

        public Map<String, String> getMemoryStats() {
            Map<String, String> stats = new HashMap<>();
            stats.put("summary.java-heap", Integer.toString(dalvikPrivateDirty));
            stats.put("summary.native-heap", Integer.toString(nativePrivateDirty));
            stats.put("summary.code", "0");
            stats.put("summary.stack", "0");
            stats.put("summary.graphics", "0");
            stats.put("summary.private-other", Integer.toString(otherPrivateDirty));
            stats.put("summary.system", "0");
            stats.put("summary.total-pss", Integer.toString(getTotalPss()));
            stats.put("summary.total-swap", "0");
            return stats;
        }

        @Override public int describeContents() { return 0; }

        @Override
        public void writeToParcel(Parcel dest, int flags) {
            int[] v = {dalvikPss, dalvikSwappablePss, dalvikPrivateDirty, dalvikSharedDirty, dalvikPrivateClean,
                    dalvikSharedClean, nativePss, nativeSwappablePss, nativePrivateDirty, nativeSharedDirty,
                    nativePrivateClean, nativeSharedClean, otherPss, otherSwappablePss, otherPrivateDirty,
                    otherSharedDirty, otherPrivateClean, otherSharedClean};
            dest.writeIntArray(v);
        }

        public void readFromParcel(Parcel source) {
            int[] v = source.createIntArray();
            if (v == null || v.length < 18) return;
            dalvikPss = v[0]; dalvikSwappablePss = v[1]; dalvikPrivateDirty = v[2]; dalvikSharedDirty = v[3];
            dalvikPrivateClean = v[4]; dalvikSharedClean = v[5]; nativePss = v[6]; nativeSwappablePss = v[7];
            nativePrivateDirty = v[8]; nativeSharedDirty = v[9]; nativePrivateClean = v[10];
            nativeSharedClean = v[11]; otherPss = v[12]; otherSwappablePss = v[13]; otherPrivateDirty = v[14];
            otherSharedDirty = v[15]; otherPrivateClean = v[16]; otherSharedClean = v[17];
        }

        public static final Creator<MemoryInfo> CREATOR = new Creator<MemoryInfo>() {
            @Override
            public MemoryInfo createFromParcel(Parcel source) {
                MemoryInfo m = new MemoryInfo();
                m.readFromParcel(source);
                return m;
            }

            @Override
            public MemoryInfo[] newArray(int size) { return new MemoryInfo[size]; }
        };
    }
}
