package android.graphics;

/** Rounds a path's sharp corners (strokes draw with plain corners here). */
public class CornerPathEffect extends PathEffect {
    final float mRadius;

    public CornerPathEffect(float radius) {
        mRadius = radius;
    }
}
