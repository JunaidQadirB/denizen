package android.view.animation;

/** A cubic Bezier easing from (0,0) to (1,1), solved for x by bisection. */
public class PathInterpolator extends BaseInterpolator {
    private final float mX1, mY1, mX2, mY2;

    public PathInterpolator(float controlX, float controlY) {
        this(controlX * 2 / 3, controlY * 2 / 3, 1 - (1 - controlX) * 2 / 3, 1 - (1 - controlY) * 2 / 3);
    }

    public PathInterpolator(float controlX1, float controlY1, float controlX2, float controlY2) {
        mX1 = controlX1;
        mY1 = controlY1;
        mX2 = controlX2;
        mY2 = controlY2;
    }

    private static float bezier(float t, float p1, float p2) {
        float u = 1 - t;
        return 3 * u * u * t * p1 + 3 * u * t * t * p2 + t * t * t;
    }

    @Override
    public float getInterpolation(float x) {
        if (x <= 0) return 0;
        if (x >= 1) return 1;
        float lo = 0, hi = 1, t = x;
        for (int i = 0; i < 24; i++) {
            t = (lo + hi) / 2;
            if (bezier(t, mX1, mX2) < x) lo = t;
            else hi = t;
        }
        return bezier(t, mY1, mY2);
    }
}
