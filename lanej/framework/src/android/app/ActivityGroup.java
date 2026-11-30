package android.app;

import android.os.Bundle;

/** An activity hosting other activities through a LocalActivityManager (TabActivity's base). */
@Deprecated
public class ActivityGroup extends Activity {
    private final LocalActivityManager mLocalActivityManager;

    public ActivityGroup() { this(true); }

    public ActivityGroup(boolean singleActivityMode) {
        mLocalActivityManager = new LocalActivityManager(this, singleActivityMode);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mLocalActivityManager.dispatchCreate(savedInstanceState);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mLocalActivityManager.dispatchDestroy(isFinishing());
    }

    public Activity getCurrentActivity() { return mLocalActivityManager.getCurrentActivity(); }
    public final LocalActivityManager getLocalActivityManager() { return mLocalActivityManager; }
}
