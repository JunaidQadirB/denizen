package android.graphics;

/** A gradient spreading out from (centerX, centerY) to radius. */
public class RadialGradient extends Shader {
    final float mX, mY, mRadius;
    final int[] mColors;
    final float[] mPositions;

    public RadialGradient(float centerX, float centerY, float radius, int[] colors, float[] stops, TileMode tileMode) {
        if (radius <= 0) throw new IllegalArgumentException("radius must be > 0");
        if (colors == null || colors.length < 2) throw new IllegalArgumentException("needs >= 2 number of colors");
        if (stops != null && colors.length != stops.length) {
            throw new IllegalArgumentException("color and position arrays must be of equal length");
        }
        mX = centerX;
        mY = centerY;
        mRadius = radius;
        mColors = colors.clone();
        mPositions = stops == null ? null : stops.clone();
    }

    public RadialGradient(float centerX, float centerY, float radius, int centerColor, int edgeColor, TileMode tileMode) {
        this(centerX, centerY, radius, new int[] {centerColor, edgeColor}, null, tileMode);
    }

    public RadialGradient(float centerX, float centerY, float radius, long[] colors, float[] stops, TileMode tileMode) {
        this(centerX, centerY, radius, Color.toArgbArray(colors), stops, tileMode);
    }

    public RadialGradient(float centerX, float centerY, float radius, long centerColor, long edgeColor, TileMode tileMode) {
        this(centerX, centerY, radius, Color.toArgb(centerColor), Color.toArgb(edgeColor), tileMode);
    }

    @Override
    void fill(Canvas canvas) {
        canvas.drawGradient(1, mX, mY, 0, 0, mRadius, mColors, mPositions);
    }

    @Override
    int representativeColor() { return mColors[0]; }
}
