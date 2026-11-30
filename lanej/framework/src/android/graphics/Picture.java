package android.graphics;

/**
 * A recording of drawing calls, replayed by Canvas.drawPicture. Kept as a bitmap of what was
 * drawn (the recording is rasterized at its own size), which replays the same at 1:1.
 */
public class Picture {
    private Bitmap mBitmap;
    private int mWidth, mHeight;

    public Picture() {}

    public Picture(Picture src) {
        if (src.mBitmap != null) mBitmap = src.mBitmap.copy(Bitmap.Config.ARGB_8888, false);
        mWidth = src.mWidth;
        mHeight = src.mHeight;
    }

    public Canvas beginRecording(int width, int height) {
        mWidth = width;
        mHeight = height;
        mBitmap = Bitmap.createBitmap(Math.max(1, width), Math.max(1, height), Bitmap.Config.ARGB_8888);
        return new Canvas(mBitmap);
    }

    public void endRecording() {}
    public int getWidth() { return mWidth; }
    public int getHeight() { return mHeight; }
    public boolean requiresHardwareAcceleration() { return false; }

    public void draw(Canvas canvas) {
        if (mBitmap != null) canvas.drawBitmap(mBitmap, 0, 0, null);
    }
}
