package android.graphics;

/** A gradient sweeping clockwise around (cx, cy), starting at 3 o'clock. */
public class SweepGradient extends Shader {
    final float mCx, mCy;
    final int[] mColors;
    final float[] mPositions;

    public SweepGradient(float cx, float cy, int[] colors, float[] positions) {
        if (colors == null || colors.length < 2) throw new IllegalArgumentException("needs >= 2 number of colors");
        if (positions != null && colors.length != positions.length) {
            throw new IllegalArgumentException("color and position arrays must be of equal length");
        }
        mCx = cx;
        mCy = cy;
        mColors = colors.clone();
        mPositions = positions == null ? null : positions.clone();
    }

    public SweepGradient(float cx, float cy, int color0, int color1) {
        this(cx, cy, new int[] {color0, color1}, null);
    }

    public SweepGradient(float cx, float cy, long[] colors, float[] positions) {
        this(cx, cy, Color.toArgbArray(colors), positions);
    }

    public SweepGradient(float cx, float cy, long color0, long color1) {
        this(cx, cy, Color.toArgb(color0), Color.toArgb(color1));
    }

    @Override
    void fill(Canvas canvas) {
        canvas.drawGradient(2, mCx, mCy, 0, 0, 0, mColors, mPositions);
    }

    @Override
    int representativeColor() { return mColors[0]; }
}
