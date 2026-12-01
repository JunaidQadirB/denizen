package android.graphics;

/**
 * A color filter that transforms colors through a 4x5 color matrix (see {@link ColorMatrix}):
 * greyscale icons, faded or tinted images. Android's Skia applies it to every pixel drawn. Here
 * it applies to bitmaps (Canvas.drawBitmap with the paint, and BitmapDrawable / ImageView with
 * the filter set on the drawable), whose pixels are transformed once and cached, and to the
 * solid color of shapes and text. Gradients and shaders are drawn unfiltered.
 */
public class ColorMatrixColorFilter extends ColorFilter {
    private final ColorMatrix mMatrix = new ColorMatrix();

    /** The matrix is copied: later changes to it do not reach the filter. */
    public ColorMatrixColorFilter(ColorMatrix matrix) {
        mMatrix.set(matrix);
    }

    /** The first 20 entries are copied, as a 4x5 matrix in row order. */
    public ColorMatrixColorFilter(float[] array) {
        if (array.length < 20) {
            throw new ArrayIndexOutOfBoundsException();
        }
        mMatrix.set(array);
    }

    /** Copies the filter's matrix into colorMatrix. */
    public void getColorMatrix(ColorMatrix colorMatrix) {
        colorMatrix.set(mMatrix);
    }

    /** @hide Changes the matrix; null is the identity. */
    public void setColorMatrix(ColorMatrix matrix) {
        if (matrix == null) {
            mMatrix.reset();
        } else {
            mMatrix.set(matrix);
        }
    }

    /** @hide Changes the matrix from an array (null is the identity). */
    public void setColorMatrixArray(float[] array) {
        if (array == null) {
            mMatrix.reset();
            return;
        }
        if (array.length < 20) {
            throw new ArrayIndexOutOfBoundsException();
        }
        mMatrix.set(array);
    }

    @Override
    float[] colorMatrixArray() {
        return mMatrix.getArray().clone();
    }
}
