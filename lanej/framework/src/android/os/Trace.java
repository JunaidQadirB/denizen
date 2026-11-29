package android.os;

/**
 * Systrace sections. There is no system tracer here; the calls do nothing. The hidden tag API
 * (TRACE_TAG_APP, isTagEnabled, traceBegin...) is here too, because androidx.tracing calls it
 * by reflection before API 29.
 */
public final class Trace {
    /** @hide */
    public static final long TRACE_TAG_APP = 1L << 12;
    /** @hide */
    public static final long TRACE_TAG_DATABASE = 1L << 20;

    private Trace() {}

    public static boolean isEnabled() { return false; }
    public static void beginSection(String sectionName) {}
    public static void endSection() {}
    public static void beginAsyncSection(String methodName, int cookie) {}
    public static void endAsyncSection(String methodName, int cookie) {}
    public static void setCounter(String counterName, long counterValue) {}

    /** @hide */
    public static boolean isTagEnabled(long traceTag) { return false; }
    /** @hide */
    public static void traceBegin(long traceTag, String methodName) {}
    /** @hide */
    public static void traceEnd(long traceTag) {}
    /** @hide */
    public static void asyncTraceBegin(long traceTag, String methodName, int cookie) {}
    /** @hide */
    public static void asyncTraceEnd(long traceTag, String methodName, int cookie) {}
    /** @hide */
    public static void traceCounter(long traceTag, String counterName, int counterValue) {}
}
