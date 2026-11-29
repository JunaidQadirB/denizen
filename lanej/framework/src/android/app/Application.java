package android.app;

import android.content.Context;
import android.content.ContextWrapper;

/** The app's process-wide state; onCreate runs before the first Activity. */
public class Application extends ContextWrapper {
    public Application() {
        super(null);
    }

    final void attach(Context base) {
        attachBaseContext(base);
    }

    public void onCreate() {}

    public void onTerminate() {}
}
