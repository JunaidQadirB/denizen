package android.graphics;

/**
 * What a Paint fills with instead of a flat color: gradients and bitmaps. Canvas draws a
 * shaded shape by clipping to the shape and asking the shader to fill the clip.
 */
public class Shader {
    /** What a shader draws outside its own bounds. Only CLAMP is exact here; the others clamp. */
    public enum TileMode { CLAMP, REPEAT, MIRROR, DECAL }

    private final Matrix mLocalMatrix = new Matrix();

    public Shader() {}

    public boolean getLocalMatrix(Matrix localM) {
        localM.set(mLocalMatrix);
        return !mLocalMatrix.isIdentity();
    }

    public void setLocalMatrix(Matrix localM) {
        mLocalMatrix.set(localM == null ? new Matrix() : localM);
    }

    /** @hide Fills the canvas's current clip; the canvas has already applied the paint's alpha. */
    void fill(Canvas canvas) {}

    /** @hide Applies the local matrix, fills, and undoes it. */
    final void fillWithLocalMatrix(Canvas canvas) {
        boolean local = !mLocalMatrix.isIdentity();
        if (local) {
            canvas.save();
            canvas.concat(mLocalMatrix);
        }
        fill(canvas);
        if (local) canvas.restore();
    }

    /** @hide A single color standing in for the shader (e.g. for text, which can't be clipped to). */
    int representativeColor() { return Color.BLACK; }
}
