package android.app;

import android.content.ComponentCallbacks;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Configuration;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;

/** The app's process-wide state; onCreate runs before the first Activity. */
public class Application extends ContextWrapper implements ComponentCallbacks {
    /** Told about every Activity's lifecycle. */
    public interface ActivityLifecycleCallbacks {
        void onActivityCreated(Activity activity, Bundle savedInstanceState);
        void onActivityStarted(Activity activity);
        void onActivityResumed(Activity activity);
        void onActivityPaused(Activity activity);
        void onActivityStopped(Activity activity);
        void onActivitySaveInstanceState(Activity activity, Bundle outState);
        void onActivityDestroyed(Activity activity);
    }

    private final List<ActivityLifecycleCallbacks> mCallbacks = new ArrayList<>();
    private final List<ComponentCallbacks> mComponentCallbacks = new ArrayList<>();

    public Application() {
        super(null);
    }

    final void attach(Context base) {
        attachBaseContext(base);
    }

    public void onCreate() {}
    public void onTerminate() {}
    @Override public void onConfigurationChanged(Configuration newConfig) {}
    @Override public void onLowMemory() {}
    public void onTrimMemory(int level) {}

    public static String getProcessName() { return ActivityThread.currentPackageName(); }

    public void registerActivityLifecycleCallbacks(ActivityLifecycleCallbacks callback) { mCallbacks.add(callback); }
    public void unregisterActivityLifecycleCallbacks(ActivityLifecycleCallbacks callback) { mCallbacks.remove(callback); }
    @Override public void registerComponentCallbacks(ComponentCallbacks callback) { mComponentCallbacks.add(callback); }
    @Override public void unregisterComponentCallbacks(ComponentCallbacks callback) { mComponentCallbacks.remove(callback); }

    private ActivityLifecycleCallbacks[] callbacks() {
        return mCallbacks.toArray(new ActivityLifecycleCallbacks[0]);
    }

    void dispatchActivityCreated(Activity a, Bundle state) { for (ActivityLifecycleCallbacks c : callbacks()) c.onActivityCreated(a, state); }
    void dispatchActivityStarted(Activity a) { for (ActivityLifecycleCallbacks c : callbacks()) c.onActivityStarted(a); }
    void dispatchActivityResumed(Activity a) { for (ActivityLifecycleCallbacks c : callbacks()) c.onActivityResumed(a); }
    void dispatchActivityPaused(Activity a) { for (ActivityLifecycleCallbacks c : callbacks()) c.onActivityPaused(a); }
    void dispatchActivityStopped(Activity a) { for (ActivityLifecycleCallbacks c : callbacks()) c.onActivityStopped(a); }
    void dispatchActivityDestroyed(Activity a) { for (ActivityLifecycleCallbacks c : callbacks()) c.onActivityDestroyed(a); }
}
