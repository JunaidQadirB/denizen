package android.app.backup;

/** Told how a restore goes. BackupManager never starts one here. */
public abstract class RestoreObserver {
    public RestoreObserver() {}

    public void restoreStarting(int numPackages) {}
    public void onUpdate(int nowBeingRestored, String currentPackage) {}
    public void restoreFinished(int error) {}
}
