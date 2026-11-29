package android.os;

/** Policy checks for slow work on the main thread; not enforced here. */
public final class StrictMode {
    /** @hide Whether a leaked (unclosed) SQLite object is reported; it is not, as with no VmPolicy. */
    public static boolean vmSqliteObjectLeaksEnabled() { return false; }

    /** @hide */
    public static void onSqliteObjectLeaked(String message, Throwable originStack) {
        android.util.Log.w("StrictMode", message, originStack);
    }
    private StrictMode() {}

    /** A thread policy (ignored). */
    public static final class ThreadPolicy {
        public static final ThreadPolicy LAX = new ThreadPolicy();

        /** Builds a ThreadPolicy. */
        public static final class Builder {
            public Builder() {}
            public Builder(ThreadPolicy policy) {}
            public Builder detectAll() { return this; }
            public Builder detectDiskReads() { return this; }
            public Builder detectDiskWrites() { return this; }
            public Builder detectNetwork() { return this; }
            public Builder permitAll() { return this; }
            public Builder permitDiskReads() { return this; }
            public Builder permitDiskWrites() { return this; }
            public Builder penaltyLog() { return this; }
            public Builder penaltyDeath() { return this; }
            public ThreadPolicy build() { return LAX; }
        }
    }

    /** A VM policy (ignored). */
    public static final class VmPolicy {
        public static final VmPolicy LAX = new VmPolicy();

        /** Builds a VmPolicy. */
        public static final class Builder {
            public Builder() {}
            public Builder(VmPolicy policy) {}
            public Builder detectAll() { return this; }
            public Builder detectLeakedClosableObjects() { return this; }
            public Builder detectActivityLeaks() { return this; }
            public Builder penaltyLog() { return this; }
            public Builder penaltyDeath() { return this; }
            public VmPolicy build() { return LAX; }
        }
    }

    public static ThreadPolicy getThreadPolicy() { return ThreadPolicy.LAX; }
    public static void setThreadPolicy(ThreadPolicy policy) {}
    public static ThreadPolicy allowThreadDiskReads() { return ThreadPolicy.LAX; }
    public static ThreadPolicy allowThreadDiskWrites() { return ThreadPolicy.LAX; }
    public static VmPolicy getVmPolicy() { return VmPolicy.LAX; }
    public static void setVmPolicy(VmPolicy policy) {}
}
