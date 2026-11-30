package android.graphics;

/** Dashed strokes: intervals alternate on and off lengths, starting phase into the pattern. */
public class DashPathEffect extends PathEffect {
    final float[] mIntervals;
    final float mPhase;

    public DashPathEffect(float[] intervals, float phase) {
        if (intervals.length < 2 || intervals.length % 2 != 0) {
            throw new ArrayIndexOutOfBoundsException("intervals must have an even number of entries >= 2");
        }
        mIntervals = intervals.clone();
        mPhase = phase;
    }
}
