package android.util;

/**
 * Display metrics. On macOS one Android pixel is one backing-store pixel, so
 * a Retina display (backing scale 2) is xhdpi: density 2, densityDpi 320, and
 * one dp is one point. ActivityThread fills these in from the main screen.
 */
public class DisplayMetrics {
    public static final int DENSITY_LOW = 120;
    public static final int DENSITY_MEDIUM = 160;
    public static final int DENSITY_DEFAULT = DENSITY_MEDIUM;
    public static final int DENSITY_HIGH = 240;
    public static final int DENSITY_XHIGH = 320;
    public static final int DENSITY_XXHIGH = 480;
    public static final int DENSITY_XXXHIGH = 640;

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

    public void setTo(DisplayMetrics o) {
        widthPixels = o.widthPixels;
        heightPixels = o.heightPixels;
        density = o.density;
        densityDpi = o.densityDpi;
        scaledDensity = o.scaledDensity;
        xdpi = o.xdpi;
        ydpi = o.ydpi;
    }
}
