package android.graphics;

/**
 * An immutable decoded image (a CGImage in the launcher). Pixel access and
 * mutable bitmaps are not supported yet.
 */
public final class Bitmap {
    public enum Config { ALPHA_8, RGB_565, ARGB_4444, ARGB_8888 }

    private long nativeImage;
    private final int width;
    private final int height;
    private int density = 160;
    private byte[] ninePatchChunk;

    Bitmap(long nativeImage, int width, int height) {
        this.nativeImage = nativeImage;
        this.width = width;
        this.height = height;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getDensity() { return density; }
    public void setDensity(int density) { this.density = density; }
    public boolean isRecycled() { return nativeImage == 0; }
    public Config getConfig() { return Config.ARGB_8888; }
    public boolean hasAlpha() { return true; }

    /** Width scaled from the bitmap's density to targetDensity, as Android computes it. */
    public int getScaledWidth(int targetDensity) {
        return scale(width, density, targetDensity);
    }

    public int getScaledHeight(int targetDensity) {
        return scale(height, density, targetDensity);
    }

    static int scale(int size, int sdensity, int tdensity) {
        if (sdensity == 0 || tdensity == 0 || sdensity == tdensity) return size;
        return (size * tdensity + (sdensity >> 1)) / sdensity;
    }

    public byte[] getNinePatchChunk() { return ninePatchChunk; }
    void setNinePatchChunk(byte[] chunk) { ninePatchChunk = chunk; }

    long nativeHandle() {
        if (nativeImage == 0) {
            throw new IllegalStateException("Canvas: trying to use a recycled bitmap " + this);
        }
        return nativeImage;
    }

    public void recycle() {
        if (nativeImage != 0) {
            nativeRelease(nativeImage);
            nativeImage = 0;
        }
    }

    @Override
    protected void finalize() throws Throwable {
        try {
            recycle();
        } finally {
            super.finalize();
        }
    }

    static native long nativeDecode(byte[] data, int offset, int length, int[] outSize);
    private static native void nativeRelease(long image);
}
