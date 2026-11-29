package android.app;

/** Night mode and UI type: a normal, light-mode device (macOS dark mode is not followed yet). */
public class UiModeManager {
    public static final int MODE_NIGHT_AUTO = 0;
    public static final int MODE_NIGHT_NO = 1;
    public static final int MODE_NIGHT_YES = 2;

    private int mNightMode = MODE_NIGHT_NO;

    UiModeManager() {}

    public int getNightMode() { return mNightMode; }
    public void setNightMode(int mode) { mNightMode = mode; }
    public int getCurrentModeType() { return android.content.res.Configuration.UI_MODE_TYPE_NORMAL; }
}
