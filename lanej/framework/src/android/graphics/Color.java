package android.graphics;

/** ARGB color helpers, as in Android. */
public class Color {
    public static final int BLACK = 0xFF000000;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int TRANSPARENT = 0;
    public static final int RED = 0xFFFF0000;
    public static final int GREEN = 0xFF00FF00;
    public static final int BLUE = 0xFF0000FF;
    public static final int GRAY = 0xFF888888;

    public static int alpha(int color) { return color >>> 24; }
    public static int red(int color) { return (color >> 16) & 0xFF; }
    public static int green(int color) { return (color >> 8) & 0xFF; }
    public static int blue(int color) { return color & 0xFF; }

    public static int argb(int alpha, int red, int green, int blue) {
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    public static int rgb(int red, int green, int blue) {
        return argb(0xFF, red, green, blue);
    }

    // Android's 64-bit colors: sRGB ones (color space id 0 in the low 6 bits) carry an ARGB int
    // in their top 32 bits; others carry half-float R, G, B and a 10-bit alpha. Wide-gamut colors
    // are taken as sRGB here (clamped), which is how a display without wide gamut shows them.
    public static int toArgb(long color) {
        if ((color & 0x3fL) == 0) return (int) (color >> 32);
        float r = half((short) (color >> 48)), g = half((short) (color >> 32)), b = half((short) (color >> 16));
        float a = ((color >> 6) & 0x3ff) / 1023f;
        return argb(clamp255(a), clamp255(r), clamp255(g), clamp255(b));
    }

    public static long pack(int color) { return ((long) color) << 32; }

    public static float alpha(long color) {
        return (color & 0x3fL) == 0 ? ((color >> 56) & 0xff) / 255f : ((color >> 6) & 0x3ff) / 1023f;
    }

    /** @hide */
    static int[] toArgbArray(long[] colors) {
        int[] out = new int[colors.length];
        for (int i = 0; i < colors.length; i++) out[i] = toArgb(colors[i]);
        return out;
    }

    private static int clamp255(float v) { return Math.round(Math.max(0f, Math.min(1f, v)) * 255f); }

    private static float half(short h) {
        int bits = h & 0xffff, sign = bits >>> 15, exp = (bits >>> 10) & 0x1f, mant = bits & 0x3ff;
        float v = exp == 0 ? mant / 1024f * (float) Math.pow(2, -14)
                : exp == 31 ? (mant == 0 ? Float.POSITIVE_INFINITY : Float.NaN)
                : (1 + mant / 1024f) * (float) Math.pow(2, exp - 15);
        return sign == 0 ? v : -v;
    }

    /** Parses #RRGGBB or #AARRGGBB. */
    public static int parseColor(String colorString) {
        if (colorString.length() > 0 && colorString.charAt(0) == '#') {
            long color = Long.parseLong(colorString.substring(1), 16);
            if (colorString.length() == 7) {
                color |= 0x00000000FF000000L;
            } else if (colorString.length() != 9) {
                throw new IllegalArgumentException("Unknown color " + colorString);
            }
            return (int) color;
        }
        throw new IllegalArgumentException("Unknown color " + colorString);
    }

    /** Relative luminance (sRGB, as WCAG defines it): 0 for black, 1 for white. */
    public static float luminance(int color) {
        double r = linear(red(color) / 255.0), g = linear(green(color) / 255.0), b = linear(blue(color) / 255.0);
        return (float) (0.2126 * r + 0.7152 * g + 0.0722 * b);
    }

    private static double linear(double c) { return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4); }

    public static void RGBToHSV(int red, int green, int blue, float[] hsv) {
        float r = red / 255f, g = green / 255f, b = blue / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h = 0;
        if (d != 0) {
            if (max == r) h = 60 * (((g - b) / d) % 6);
            else if (max == g) h = 60 * (((b - r) / d) + 2);
            else h = 60 * (((r - g) / d) + 4);
        }
        if (h < 0) h += 360;
        hsv[0] = h;
        hsv[1] = max == 0 ? 0 : d / max;
        hsv[2] = max;
    }

    public static void colorToHSV(int color, float[] hsv) { RGBToHSV(red(color), green(color), blue(color), hsv); }

    public static int HSVToColor(float[] hsv) { return HSVToColor(0xFF, hsv); }

    public static int HSVToColor(int alpha, float[] hsv) {
        float h = ((hsv[0] % 360) + 360) % 360, s = Math.max(0, Math.min(1, hsv[1])), v = Math.max(0, Math.min(1, hsv[2]));
        float c = v * s, x = c * (1 - Math.abs((h / 60) % 2 - 1)), m = v - c;
        float r, g, b;
        if (h < 60) { r = c; g = x; b = 0; } else if (h < 120) { r = x; g = c; b = 0; }
        else if (h < 180) { r = 0; g = c; b = x; } else if (h < 240) { r = 0; g = x; b = c; }
        else if (h < 300) { r = x; g = 0; b = c; } else { r = c; g = 0; b = x; }
        return argb(alpha, Math.round((r + m) * 255), Math.round((g + m) * 255), Math.round((b + m) * 255));
    }
}
