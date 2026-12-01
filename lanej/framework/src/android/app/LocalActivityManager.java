package android.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Window;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Activities living inside another activity (an ActivityGroup such as TabActivity): each is
 * created, started and resumed in place, and its window's decor view is shown by the parent
 * (a TabHost tab). They are destroyed with the parent.
 */
@Deprecated
public class LocalActivityManager {
    private final Activity mParent;
    private final Map<String, Activity> mActivities = new LinkedHashMap<>();
    private String mCurrentId;

    public LocalActivityManager(Activity parent, boolean singleMode) {
        mParent = parent;
    }

    /** Starts (or brings back) the activity for id; returns its window, whose decor view the caller shows. */
    public Window startActivity(String id, Intent intent) {
        Activity a = mActivities.get(id);
        if (a != null && intent != null && !sameComponent(a.getIntent(), intent)) {
            destroyActivity(id, true);
            a = null;
        }
        if (a == null) {
            try {
                a = mParent.thread().embed(intent, mParent);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("Unable to start activity " + intent, e);
            }
            mActivities.put(id, a);
        }
        mCurrentId = id;
        return a.getWindow();
    }

    private static boolean sameComponent(Intent a, Intent b) {
        return a != null && b != null && a.getComponent() != null && a.getComponent().equals(b.getComponent());
    }

    public Window destroyActivity(String id, boolean finish) {
        Activity a = mActivities.remove(id);
        if (a == null) return null;
        mParent.thread().destroyEmbedded(a);
        return a.getWindow();
    }

    public Activity getCurrentActivity() { return mCurrentId == null ? null : mActivities.get(mCurrentId); }
    public String getCurrentId() { return mCurrentId; }
    public Activity getActivity(String id) { return mActivities.get(id); }

    public void dispatchCreate(Bundle state) {}
    public Bundle saveInstanceState() { return null; }
    public void dispatchResume() {}
    public void dispatchPause(boolean finishing) {}
    public void dispatchStop() {}

    public void removeAllActivities() {
        for (String id : new java.util.ArrayList<>(mActivities.keySet())) destroyActivity(id, true);
    }

    public void dispatchDestroy(boolean finishing) { removeAllActivities(); }
}
