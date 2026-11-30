package android.graphics;

/** A gradient along the line (x0,y0) to (x1,y1). */
public class LinearGradient extends Shader {
    final float mX0, mY0, mX1, mY1;
    final int[] mColors;
    final float[] mPositions;
    final TileMode mTileMode;

    public LinearGradient(float x0, float y0, float x1, float y1, int[] colors, float[] positions, TileMode tile) {
        if (colors == null || colors.length < 2) throw new IllegalArgumentException("needs >= 2 number of colors");
        if (positions != null && colors.length != positions.length) {
            throw new IllegalArgumentException("color and position arrays must be of equal length");
        }
        mX0 = x0;
        mY0 = y0;
        mX1 = x1;
        mY1 = y1;
        mColors = colors.clone();
        mPositions = positions == null ? null : positions.clone();
        mTileMode = tile;
    }

    public LinearGradient(float x0, float y0, float x1, float y1, int color0, int color1, TileMode tile) {
        this(x0, y0, x1, y1, new int[] {color0, color1}, null, tile);
    }

    public LinearGradient(float x0, float y0, float x1, float y1, long[] colors, float[] positions, TileMode tile) {
        this(x0, y0, x1, y1, Color.toArgbArray(colors), positions, tile);
    }

    public LinearGradient(float x0, float y0, float x1, float y1, long color0, long color1, TileMode tile) {
        this(x0, y0, x1, y1, Color.toArgb(color0), Color.toArgb(color1), tile);
    }

    @Override
    void fill(Canvas canvas) {
        canvas.drawGradient(0, mX0, mY0, mX1, mY1, 0, mColors, mPositions);
    }

    @Override
    int representativeColor() { return mColors[0]; }
}
