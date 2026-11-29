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
    public void getRectSize(android.graphics.Rect out) { out.set(0, 0, mMetrics.widthPixels, mMetrics.heightPixels); }
    public void getCurrentSizeRange(Point outSmallestSize, Point outLargestSize) {
        int small = Math.min(mMetrics.widthPixels, mMetrics.heightPixels);
        int large = Math.max(mMetrics.widthPixels, mMetrics.heightPixels);
        outSmallestSize.set(small, small);
        outLargestSize.set(large, large);
    }
    public int getFlags() { return 0; }
    public float[] getSupportedRefreshRates() { return new float[] {getRefreshRate()}; }
    public long getAppVsyncOffsetNanos() { return 0; }
    public long getPresentationDeadlineNanos() { return 0; }
    public DisplayCutout getCutout() { return null; }
    public boolean isHdr() { return false; }
    public boolean isWideColorGamut() { return false; }

    public Mode getMode() { return new Mode(1, mMetrics.widthPixels, mMetrics.heightPixels, getRefreshRate()); }
    public Mode[] getSupportedModes() { return new Mode[] {getMode()}; }

    /** One resolution and refresh rate the display can run at (the Mac's window has one). */
    public static final class Mode {
        private final int mModeId;
        private final int mWidth;
        private final int mHeight;
        private final float mRefreshRate;

        /** @hide */
        public Mode(int modeId, int width, int height, float refreshRate) {
            mModeId = modeId;
            mWidth = width;
            mHeight = height;
            mRefreshRate = refreshRate;
        }

        public int getModeId() { return mModeId; }
        public int getPhysicalWidth() { return mWidth; }
        public int getPhysicalHeight() { return mHeight; }
        public float getRefreshRate() { return mRefreshRate; }
        public float[] getAlternativeRefreshRates() { return new float[0]; }
    }
}
