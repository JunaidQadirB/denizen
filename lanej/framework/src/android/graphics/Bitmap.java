package android.graphics;

import java.io.IOException;
import java.io.OutputStream;

/**
 * A decoded image (an immutable CGImage) or a mutable pixel buffer (a CGBitmap
 * context a Canvas can draw into). Drawing a mutable bitmap uses a snapshot of
 * its pixels taken at that moment.
 */
public final class Bitmap implements android.os.Parcelable {
    public enum Config { ALPHA_8, RGB_565, ARGB_4444, ARGB_8888, RGBA_F16, HARDWARE }

    /** Parcels stay in this process, so a bitmap travels as itself (in Bundles, Intents, MediaMetadata). */
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeValue(this); }

    public static final android.os.Parcelable.Creator<Bitmap> CREATOR = new android.os.Parcelable.Creator<Bitmap>() {
        @Override public Bitmap createFromParcel(android.os.Parcel in) { return (Bitmap) in.readValue(null); }
        @Override public Bitmap[] newArray(int size) { return new Bitmap[size]; }
    };

    /** Encodings for compress(). */
    public enum CompressFormat { JPEG, PNG, WEBP, WEBP_LOSSY, WEBP_LOSSLESS }

    public static final int DENSITY_NONE = 0;

    private long nativeImage;    // CGImageRef (immutable bitmaps, or the last snapshot)
    private long nativeContext;  // CGContextRef (mutable bitmaps)
    private final int width;
    private final int height;
    private int density = 160;
    private byte[] ninePatchChunk;

    Bitmap(long nativeImage, int width, int height) {
        this.nativeImage = nativeImage;
        this.width = width;
        this.height = height;
    }

    private Bitmap(int width, int height, long context) {
        this.nativeContext = context;
        this.width = width;
        this.height = height;
    }

    public static Bitmap createBitmap(int width, int height, Config config) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("width and height must be > 0");
        long ctx = nativeCreateContext(width, height);
        if (ctx == 0) throw new OutOfMemoryError("Cannot allocate a " + width + "x" + height + " bitmap");
        return new Bitmap(width, height, ctx);
    }

    /** Bitmaps are sRGB here; the color space is accepted and reported back. */
    public static Bitmap createBitmap(int width, int height, Config config, boolean hasAlpha, ColorSpace colorSpace) {
        return createBitmap(width, height, config);
    }

    public static Bitmap createBitmap(int width, int height, Config config, boolean hasAlpha) {
        return createBitmap(width, height, config);
    }

    public static Bitmap createBitmap(android.util.DisplayMetrics display, int width, int height, Config config,
            boolean hasAlpha, ColorSpace colorSpace) {
        return createBitmap(display, width, height, config);
    }

    public ColorSpace getColorSpace() { return ColorSpace.get(ColorSpace.Named.SRGB); }
    public void setColorSpace(ColorSpace colorSpace) {}

    public static Bitmap createBitmap(android.util.DisplayMetrics display, int width, int height, Config config) {
        Bitmap b = createBitmap(width, height, config);
        if (display != null) b.density = display.densityDpi;
        return b;
    }

    public static Bitmap createBitmap(Bitmap src) {
        return createBitmap(src, 0, 0, src.width, src.height);
    }

    public static Bitmap createBitmap(Bitmap source, int x, int y, int width, int height) {
        Bitmap b = createBitmap(width, height, Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawBitmap(source, new Rect(x, y, x + width, y + height), new RectF(0, 0, width, height), null);
        b.density = source.density;
        return b;
    }

    public static Bitmap createBitmap(Bitmap source, int x, int y, int width, int height, Matrix m, boolean filter) {
        return createBitmap(source, x, y, width, height);
    }

    public static Bitmap createBitmap(int[] colors, int width, int height, Config config) {
        Bitmap b = createBitmap(width, height, config);
        b.setPixels(colors, 0, width, 0, 0, width, height);
        return b;
    }

    public static Bitmap createScaledBitmap(Bitmap src, int dstWidth, int dstHeight, boolean filter) {
        Bitmap b = createBitmap(dstWidth, dstHeight, Config.ARGB_8888);
        new Canvas(b).drawBitmap(src, null, new RectF(0, 0, dstWidth, dstHeight), null);
        b.density = src.density;
        return b;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getDensity() { return density; }
    public void setDensity(int density) { this.density = density; }
    public boolean isRecycled() { return nativeImage == 0 && nativeContext == 0; }
    public boolean isMutable() { return nativeContext != 0; }
    public Config getConfig() { return Config.ARGB_8888; }
    public boolean hasAlpha() { return true; }
    public void setHasAlpha(boolean hasAlpha) {}
    public boolean isPremultiplied() { return true; }
    public int getRowBytes() { return width * 4; }
    public int getByteCount() { return width * height * 4; }
    public int getAllocationByteCount() { return getByteCount(); }
    public int getGenerationId() { return System.identityHashCode(this); }
    public void prepareToDraw() {}

    /** Width scaled from the bitmap's density to targetDensity, as Android computes it. */
    public int getScaledWidth(int targetDensity) { return scale(width, density, targetDensity); }
    public int getScaledHeight(int targetDensity) { return scale(height, density, targetDensity); }
    public int getScaledWidth(Canvas canvas) { return width; }
    public int getScaledHeight(Canvas canvas) { return height; }

    static int scale(int size, int sdensity, int tdensity) {
        if (sdensity == 0 || tdensity == 0 || sdensity == tdensity) return size;
        return (size * tdensity + (sdensity >> 1)) / sdensity;
    }

    public byte[] getNinePatchChunk() { return ninePatchChunk; }
    void setNinePatchChunk(byte[] chunk) { ninePatchChunk = chunk; }

    /** @hide The CGContext a Canvas draws into (mutable bitmaps only). */
    long contextHandle() {
        if (nativeContext == 0) throw new IllegalStateException("Immutable bitmap passed to Canvas constructor");
        return nativeContext;
    }

    /** @hide The image to draw: for a mutable bitmap, a fresh snapshot of its pixels. */
    long nativeHandle() {
        if (isRecycled()) throw new IllegalStateException("Canvas: trying to use a recycled bitmap " + this);
        if (nativeContext != 0) {
            if (nativeImage != 0) nativeRelease(nativeImage);
            nativeImage = nativeSnapshot(nativeContext);
        }
        return nativeImage;
    }

    public void eraseColor(int color) {
        new Canvas(this).drawColor(color);
    }

    public int getPixel(int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) throw new IllegalArgumentException("x/y out of bounds");
        int[] out = new int[1];
        nativeGetPixels(nativeHandle(), out, x, y, 1, 1);
        return out[0];
    }

    public void getPixels(int[] pixels, int offset, int stride, int x, int y, int w, int h) {
        int[] tmp = new int[w * h];
        nativeGetPixels(nativeHandle(), tmp, x, y, w, h);
        for (int row = 0; row < h; row++) System.arraycopy(tmp, row * w, pixels, offset + row * stride, w);
    }

    public void setPixel(int x, int y, int color) {
        setPixels(new int[] {color}, 0, 1, x, y, 1, 1);
    }

    public void setPixels(int[] pixels, int offset, int stride, int x, int y, int w, int h) {
        int[] tmp = new int[w * h];
        for (int row = 0; row < h; row++) System.arraycopy(pixels, offset + row * stride, tmp, row * w, w);
        nativeSetPixels(contextHandle(), tmp, x, y, w, h, height);
    }

    /** @hide Makes this bitmap immutable: its pixels as they are now, its drawing context released. */
    void freeze() {
        if (nativeContext == 0) return;
        nativeHandle();  // snapshots the context into nativeImage
        nativeReleaseContext(nativeContext);
        nativeContext = 0;
    }

    public Bitmap copy(Config config, boolean isMutable) {
        Bitmap b = createBitmap(this);
        return b;
    }

    /** PNG or JPEG through ImageIO (WebP is written as PNG). */
    public boolean compress(CompressFormat format, int quality, OutputStream stream) {
        byte[] data = nativeEncode(nativeHandle(), format == CompressFormat.JPEG ? 1 : 0, quality);
        if (data == null) return false;
        try {
            stream.write(data);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public void recycle() {
        if (nativeImage != 0) {
            nativeRelease(nativeImage);
            nativeImage = 0;
        }
        if (nativeContext != 0) {
            nativeReleaseContext(nativeContext);
            nativeContext = 0;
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
    private static native long nativeCreateContext(int width, int height);
    private static native void nativeReleaseContext(long context);
    private static native long nativeSnapshot(long context);
    private static native void nativeGetPixels(long image, int[] out, int x, int y, int w, int h);
    private static native void nativeSetPixels(long context, int[] pixels, int x, int y, int w, int h, int height);
    private static native byte[] nativeEncode(long image, int format, int quality);
}
