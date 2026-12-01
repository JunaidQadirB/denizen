package android.graphics;

/** Changes the colors a paint or drawable draws with. */
public class ColorFilter {
    /**
     * @hide The filter as a 4x5 color matrix (ColorMatrix's layout), for the filters that are
     * one (ColorMatrixColorFilter, LightingColorFilter); null for the rest. A new array each call.
     */
    float[] colorMatrixArray() {
        return null;
    }
}
