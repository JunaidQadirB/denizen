package android.accessibilityservice;

/**
 * An accessibility service. Lane J does not run them (macOS has its own accessibility
 * system); the class exists so apps that ship one start, and the service is never bound.
 */
public abstract class AccessibilityService extends android.app.Service {
    public static final String SERVICE_INTERFACE = "android.accessibilityservice.AccessibilityService";
    public static final String SERVICE_META_DATA = "android.accessibilityservice";
    public static final int GLOBAL_ACTION_BACK = 1;
    public static final int GLOBAL_ACTION_HOME = 2;
    public static final int GLOBAL_ACTION_RECENTS = 3;
    public static final int GLOBAL_ACTION_NOTIFICATIONS = 4;
    public static final int GLOBAL_ACTION_QUICK_SETTINGS = 5;
    public static final int GLOBAL_ACTION_POWER_DIALOG = 6;
    public static final int GLOBAL_ACTION_LOCK_SCREEN = 8;
    public static final int GLOBAL_ACTION_TAKE_SCREENSHOT = 9;

    public abstract void onAccessibilityEvent(android.view.accessibility.AccessibilityEvent event);
    public abstract void onInterrupt();

    protected void onServiceConnected() {}
    protected boolean onKeyEvent(android.view.KeyEvent event) { return false; }
    public final boolean performGlobalAction(int action) { return false; }
    public android.view.accessibility.AccessibilityNodeInfo getRootInActiveWindow() { return null; }
    public final void disableSelf() {}
    public final AccessibilityServiceInfo getServiceInfo() { return null; }
    public final void setServiceInfo(AccessibilityServiceInfo info) {}

    @Override
    public final android.os.IBinder onBind(android.content.Intent intent) { return null; }
}
