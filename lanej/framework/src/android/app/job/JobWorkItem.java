package android.app.job;

import android.content.Intent;

/** One unit of work enqueued to a job. */
public final class JobWorkItem {
    private final Intent mIntent;

    public JobWorkItem(Intent intent) {
        mIntent = intent;
    }

    public Intent getIntent() { return mIntent; }
}
