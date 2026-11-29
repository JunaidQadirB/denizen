package android.view;

import android.graphics.Point;
import android.util.DisplayMetrics;

/** The display the app's window is on (its size is the window's). */
public final class Display {
    public static final int DEFAULT_DISPLAY = 0;
    public static final int STATE_ON = 2;

    private final DisplayMetrics mMetrics;

    /** @hide */
    public Display(DisplayMetrics metrics) {
        mMetrics = metrics;
    }

    public int getDisplayId() { return DEFAULT_DISPLAY; }
    public String getName() { return "Mac"; }
    public void getMetrics(DisplayMetrics out) { out.setTo(mMetrics); }
    public void getRealMetrics(DisplayMetrics out) { out.setTo(mMetrics); }
    public void getSize(Point out) { out.set(mMetrics.widthPixels, mMetrics.heightPixels); }
    public void getRealSize(Point out) { getSize(out); }
    public int getWidth() { return mMetrics.widthPixels; }
    public int getHeight() { return mMetrics.heightPixels; }
    public int getRotation() { return Surface.ROTATION_0; }
    public int getOrientation() { return Surface.ROTATION_0; }
    public float getRefreshRate() { return 60f; }
    public int getState() { return STATE_ON; }
    public boolean isValid() { return true; }
}
