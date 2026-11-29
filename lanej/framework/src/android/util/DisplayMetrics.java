package android.util;

/**
 * Display metrics. On macOS one Android pixel is one point (the window's
 * backing store handles Retina scaling), so density is 1 and dp == px.
 */
public class DisplayMetrics {
    public static final int DENSITY_DEFAULT = 160;

    public int widthPixels;
    public int heightPixels;
    public float density = 1f;
    public int densityDpi = DENSITY_DEFAULT;
    public float scaledDensity = 1f;
    public float xdpi = DENSITY_DEFAULT;
    public float ydpi = DENSITY_DEFAULT;

    public void setToDefaults() {
        density = 1f;
        densityDpi = DENSITY_DEFAULT;
        scaledDensity = 1f;
        xdpi = ydpi = DENSITY_DEFAULT;
    }
}
