package android.view;

/** Controls system bars; there are none to control in a desktop window. */
public interface WindowInsetsController {
    int APPEARANCE_LIGHT_STATUS_BARS = 1 << 3;
    int APPEARANCE_LIGHT_NAVIGATION_BARS = 1 << 4;
    int BEHAVIOR_DEFAULT = 1;
    int BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE = 2;

    void show(int types);
    void hide(int types);
    void setSystemBarsAppearance(int appearance, int mask);
    int getSystemBarsAppearance();
    void setSystemBarsBehavior(int behavior);
    int getSystemBarsBehavior();

    /** Told when which insets the app can control changes. */
    interface OnControllableInsetsChangedListener {
        void onControllableInsetsChanged(WindowInsetsController controller, int typeMask);
    }

    default void addOnControllableInsetsChangedListener(OnControllableInsetsChangedListener listener) {}

    default void removeOnControllableInsetsChangedListener(OnControllableInsetsChangedListener listener) {}
}
