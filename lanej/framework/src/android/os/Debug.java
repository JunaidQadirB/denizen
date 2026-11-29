package android.os;

/** Debugging and memory figures. No Java debugger attaches to an app here. */
public final class Debug {
    private Debug() {}

    public static boolean isDebuggerConnected() { return false; }
    public static boolean waitingForDebugger() { return false; }
    public static void waitForDebugger() {}
    /** As Android where thread CPU time is not available: -1. */
    public static long threadCpuTimeNanos() { return -1; }
    public static long getNativeHeapSize() { return Runtime.getRuntime().totalMemory(); }
    public static long getNativeHeapAllocatedSize() { return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory(); }
    public static long getNativeHeapFreeSize() { return Runtime.getRuntime().freeMemory(); }
    public static long getPss() { return getNativeHeapAllocatedSize() / 1024; }

    public static void getMemoryInfo(MemoryInfo memoryInfo) {
        memoryInfo.dalvikPss = (int) (getNativeHeapAllocatedSize() / 1024);
    }

    /** Memory use by category, in kB. */
    public static class MemoryInfo {
        public int dalvikPss;
        public int nativePss;
        public int otherPss;

        public MemoryInfo() {}

        public int getTotalPss() { return dalvikPss + nativePss + otherPss; }
        public int getTotalPrivateDirty() { return getTotalPss(); }
        public String getMemoryStat(String statName) { return null; }
    }
}
