package android.graphics;

import java.util.Arrays;
import java.util.WeakHashMap;

/**
 * @hide Applies a 4x5 color matrix in Java, where Core Graphics has no color matrix to draw
 * with: to one color (a shape's or text's fill) or to every pixel of a bitmap. A filtered
 * immutable bitmap is kept, per source bitmap, for the last matrix it was drawn with, so an icon
 * drawn greyscale every frame is converted once. Mutable bitmaps can change under the cache
 * (Canvas draws into them natively), so they are converted at each draw.
 */
final class ColorMatrixPixels {
    private ColorMatrixPixels() {}

    /** The largest bitmap converted, in pixels; larger ones draw unfiltered rather than stall a frame. */
    private static final int MAX_PIXELS = 4096 * 4096;

    private static final class Entry {
        final float[] matrix;
        final Bitmap filtered;

        Entry(float[] matrix, Bitmap filtered) {
            this.matrix = matrix;
            this.filtered = filtered;
        }
    }

    private static final WeakHashMap<Bitmap, Entry> sCache = new WeakHashMap<>();

    /** argb (not premultiplied) through m: each channel is a row's weighted sum plus offset, clamped. */
    static int apply(float[] m, int argb) {
        int a = argb >>> 24, r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        int r2 = clamp(m[0] * r + m[1] * g + m[2] * b + m[3] * a + m[4]);
        int g2 = clamp(m[5] * r + m[6] * g + m[7] * b + m[8] * a + m[9]);
        int b2 = clamp(m[10] * r + m[11] * g + m[12] * b + m[13] * a + m[14]);
        int a2 = clamp(m[15] * r + m[16] * g + m[17] * b + m[18] * a + m[19]);
        return (a2 << 24) | (r2 << 16) | (g2 << 8) | b2;
    }

    private static int clamp(float v) {
        int i = (int) (v + 0.5f);
        return i < 0 ? 0 : i > 255 ? 255 : i;
    }

    /** source with every pixel through m: a new immutable bitmap, or source when too big to convert. */
    static Bitmap filter(Bitmap source, float[] m) {
        int w = source.getWidth(), h = source.getHeight();
        if (w <= 0 || h <= 0 || (long) w * h > MAX_PIXELS) return source;
        boolean cacheable = !source.isMutable();
        if (cacheable) {
            synchronized (sCache) {
                Entry e = sCache.get(source);
                if (e != null && Arrays.equals(e.matrix, m)) return e.filtered;
            }
        }
        int[] px = new int[w * h];
        source.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) px[i] = apply(m, px[i]);
        Bitmap out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
        out.setDensity(source.getDensity());
        out.freeze();  // one image, not a context snapshotted at every draw
        if (cacheable) {
            synchronized (sCache) {
                sCache.put(source, new Entry(m.clone(), out));
            }
        }
        return out;
    }
}
