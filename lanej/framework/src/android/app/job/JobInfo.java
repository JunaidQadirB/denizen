package android.app.job;

import android.content.ComponentName;
import android.net.NetworkRequest;
import android.net.Uri;
import android.os.PersistableBundle;
import java.util.ArrayList;
import java.util.List;

/** A job to schedule: its id, its JobService and its conditions. */
public class JobInfo {
    public static final int NETWORK_TYPE_NONE = 0;
    public static final int NETWORK_TYPE_ANY = 1;
    public static final int NETWORK_TYPE_UNMETERED = 2;
    public static final int NETWORK_TYPE_NOT_ROAMING = 3;
    public static final int NETWORK_TYPE_CELLULAR = 4;
    public static final int BACKOFF_POLICY_LINEAR = 0;
    public static final int BACKOFF_POLICY_EXPONENTIAL = 1;
    public static final long DEFAULT_INITIAL_BACKOFF_MILLIS = 30_000L;
    public static final long MAX_BACKOFF_DELAY_MILLIS = 5 * 60 * 60 * 1000L;
    public static final int PRIORITY_MIN = 100;
    public static final int PRIORITY_LOW = 200;
    public static final int PRIORITY_DEFAULT = 300;
    public static final int PRIORITY_HIGH = 400;
    public static final int PRIORITY_MAX = 500;

    private final int mId;
    private final ComponentName mService;
    private final PersistableBundle mExtras;
    private final long mMinLatency;
    private final long mIntervalMillis;
    private final boolean mPersisted;
    private final int mNetworkType;
    private final List<TriggerContentUri> mTriggerUris;

    private JobInfo(Builder b) {
        mId = b.mId;
        mService = b.mService;
        mExtras = b.mExtras;
        mMinLatency = b.mMinLatency;
        mIntervalMillis = b.mIntervalMillis;
        mPersisted = b.mPersisted;
        mNetworkType = b.mNetworkType;
        mTriggerUris = new ArrayList<>(b.mTriggerUris);
    }

    public int getId() { return mId; }
    public ComponentName getService() { return mService; }
    public PersistableBundle getExtras() { return mExtras; }
    public long getMinLatencyMillis() { return mMinLatency; }
    public long getIntervalMillis() { return mIntervalMillis; }
    public boolean isPeriodic() { return mIntervalMillis > 0; }
    public boolean isPersisted() { return mPersisted; }
    public int getNetworkType() { return mNetworkType; }
    public TriggerContentUri[] getTriggerContentUris() { return mTriggerUris.toArray(new TriggerContentUri[0]); }

    public static long getMinPeriodMillis() { return 15 * 60 * 1000L; }
    public static long getMinFlexMillis() { return 5 * 60 * 1000L; }

    public static final class TriggerContentUri {
        public static final int FLAG_NOTIFY_FOR_DESCENDANTS = 1;

        private final Uri mUri;
        private final int mFlags;

        public TriggerContentUri(Uri uri, int flags) {
            mUri = uri;
            mFlags = flags;
        }

        public Uri getUri() { return mUri; }
        public int getFlags() { return mFlags; }
    }

    public static final class Builder {
        private final int mId;
        private final ComponentName mService;
        private PersistableBundle mExtras = new PersistableBundle();
        private long mMinLatency;
        private long mIntervalMillis;
        private boolean mPersisted;
        private int mNetworkType = NETWORK_TYPE_NONE;
        private final List<TriggerContentUri> mTriggerUris = new ArrayList<>();

        public Builder(int jobId, ComponentName jobService) {
            mId = jobId;
            mService = jobService;
        }

        public Builder setExtras(PersistableBundle extras) {
            mExtras = extras;
            return this;
        }

        public Builder setEstimatedNetworkBytes(long downloadBytes, long uploadBytes) { return this; }
        public Builder setMinimumNetworkChunkBytes(long chunkSizeBytes) { return this; }
        public Builder setUserInitiated(boolean userInitiated) { return this; }

        public Builder setMinimumLatency(long minLatencyMillis) {
            mMinLatency = minLatencyMillis;
            return this;
        }

        public Builder setPeriodic(long intervalMillis) {
            mIntervalMillis = intervalMillis;
            return this;
        }

        public Builder setPeriodic(long intervalMillis, long flexMillis) { return setPeriodic(intervalMillis); }

        public Builder setPersisted(boolean isPersisted) {
            mPersisted = isPersisted;
            return this;
        }

        public Builder setRequiredNetworkType(int networkType) {
            mNetworkType = networkType;
            return this;
        }

        public Builder setRequiredNetwork(NetworkRequest networkRequest) {
            mNetworkType = networkRequest == null ? NETWORK_TYPE_NONE : NETWORK_TYPE_ANY;
            return this;
        }

        public Builder addTriggerContentUri(TriggerContentUri uri) {
            mTriggerUris.add(uri);
            return this;
        }

        public Builder setTriggerContentUpdateDelay(long durationMs) { return this; }
        public Builder setTriggerContentMaxDelay(long durationMs) { return this; }
        public Builder setOverrideDeadline(long maxExecutionDelayMillis) { return this; }
        public Builder setBackoffCriteria(long initialBackoffMillis, int backoffPolicy) { return this; }
        public Builder setExpedited(boolean expedited) { return this; }
        public Builder setImportantWhileForeground(boolean importantWhileForeground) { return this; }
        public Builder setPrefetch(boolean prefetch) { return this; }
        public Builder setPriority(int priority) { return this; }
        public Builder setRequiresCharging(boolean requiresCharging) { return this; }
        public Builder setRequiresBatteryNotLow(boolean batteryNotLow) { return this; }
        public Builder setRequiresDeviceIdle(boolean requiresDeviceIdle) { return this; }
        public Builder setRequiresStorageNotLow(boolean storageNotLow) { return this; }
        public Builder setTraceTag(String traceTag) { return this; }

        public JobInfo build() {
            if (mService == null) throw new IllegalArgumentException("You're trying to build a job with no service");
            return new JobInfo(this);
        }
    }
}
