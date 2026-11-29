package android.print;

/** A print job. Printing is not wired to the Mac's print system yet: every job has failed. */
public final class PrintJob {
    private final String mLabel;

    PrintJob(String label) { mLabel = label; }

    public String getLabel() { return mLabel; }
    public boolean isFailed() { return true; }
    public boolean isCompleted() { return false; }
    public boolean isCancelled() { return false; }
    public boolean isQueued() { return false; }
    public boolean isStarted() { return false; }
    public boolean isBlocked() { return false; }
    public void cancel() {}
}
