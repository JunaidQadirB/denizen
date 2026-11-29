package android.os;

/** Systrace sections. There is no system tracer here; the calls do nothing. */
public final class Trace {
    private Trace() {}

    public static boolean isEnabled() { return false; }
    public static void beginSection(String sectionName) {}
    public static void endSection() {}
    public static void beginAsyncSection(String methodName, int cookie) {}
    public static void endAsyncSection(String methodName, int cookie) {}
    public static void setCounter(String counterName, long counterValue) {}
}
