package android.app.job;

import android.net.Network;
import android.net.Uri;
import android.os.PersistableBundle;

/** What a running job is given. */
public class JobParameters {
    public static final int STOP_REASON_UNDEFINED = 0;
    public static final int STOP_REASON_CANCELLED_BY_APP = 1;

    private final int mJobId;
    private final PersistableBundle mExtras;

    /** @hide */
    public JobParameters(int jobId, PersistableBundle extras) {
        mJobId = jobId;
        mExtras = extras;
    }

    public int getJobId() { return mJobId; }
    public PersistableBundle getExtras() { return mExtras; }
    public Network getNetwork() { return null; }
    public Uri[] getTriggeredContentUris() { return null; }
    public String[] getTriggeredContentAuthorities() { return null; }
    public int getStopReason() { return STOP_REASON_UNDEFINED; }
    public boolean isOverrideDeadlineExpired() { return false; }
    public boolean isExpeditedJob() { return false; }
}
