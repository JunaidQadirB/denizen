package android.content;

/** Told about configuration changes and memory pressure. */
public interface ComponentCallbacks {
    void onConfigurationChanged(android.content.res.Configuration newConfig);
    void onLowMemory();
}
