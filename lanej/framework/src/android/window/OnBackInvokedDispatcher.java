package android.window;

/** Where Back callbacks are registered (API 33), highest priority first. */
public interface OnBackInvokedDispatcher {
    int PRIORITY_DEFAULT = 0;
    int PRIORITY_OVERLAY = 1000000;
    int PRIORITY_SYSTEM_NAVIGATION_OBSERVER = -2;

    void registerOnBackInvokedCallback(int priority, OnBackInvokedCallback callback);

    void unregisterOnBackInvokedCallback(OnBackInvokedCallback callback);
}
