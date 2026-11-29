package android.app.job;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The job scheduler. Jobs are recorded, so getAllPendingJobs and cancel behave, but not run:
 * Android runs them when the app is not running, which an app on the Mac cannot be woken for.
 * Libraries that also run work while the app is open (WorkManager's in-process scheduler) keep
 * doing so.
 */
public abstract class JobScheduler {
    public static final int RESULT_FAILURE = 0;
    public static final int RESULT_SUCCESS = 1;

    /** @hide */
    public JobScheduler() {}

    public abstract int schedule(JobInfo job);
    public abstract int enqueue(JobInfo job, JobWorkItem work);
    public abstract void cancel(int jobId);
    public abstract void cancelAll();
    public abstract List<JobInfo> getAllPendingJobs();
    public abstract JobInfo getPendingJob(int jobId);

    public JobScheduler forNamespace(String namespace) { return new Recorded(); }
    public String getNamespace() { return null; }
    public void cancelInAllNamespaces() { cancelAll(); }

    /** @hide The app's scheduler (Context.JOB_SCHEDULER_SERVICE). */
    public static JobScheduler create() { return new Recorded(); }

    private static final class Recorded extends JobScheduler {
        private final Map<Integer, JobInfo> mJobs = new LinkedHashMap<>();

        @Override
        public synchronized int schedule(JobInfo job) {
            mJobs.put(job.getId(), job);
            return RESULT_SUCCESS;
        }

        @Override
        public int enqueue(JobInfo job, JobWorkItem work) { return schedule(job); }

        @Override
        public synchronized void cancel(int jobId) { mJobs.remove(jobId); }

        @Override
        public synchronized void cancelAll() { mJobs.clear(); }

        @Override
        public synchronized List<JobInfo> getAllPendingJobs() { return new ArrayList<>(mJobs.values()); }

        @Override
        public synchronized JobInfo getPendingJob(int jobId) { return mJobs.get(jobId); }
    }
}
