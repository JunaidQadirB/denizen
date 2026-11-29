package android.view;

/**
 * Tracks the pointer's velocity from the motion events added to it: a
 * least-squares line through the samples of the last 100 ms, as long as the
 * pointer never paused for more than 40 ms in between (a pause means it
 * stopped, and older samples no longer say where it is going). One pointer:
 * input here is a mouse.
 */
public final class VelocityTracker {
    private static final int SAMPLES = 20;
    private static final long HORIZON_MS = 100;
    private static final long STOPPED_MS = 40;

    private final float[] mX = new float[SAMPLES];
    private final float[] mY = new float[SAMPLES];
    private final long[] mTime = new long[SAMPLES];
    private int mCount;  // samples held, at most SAMPLES
    private int mNewest = -1;  // index of the newest sample
    private float mXVelocity;
    private float mYVelocity;

    private VelocityTracker() {}

    public static VelocityTracker obtain() {
        return new VelocityTracker();
    }

    public void recycle() {
        clear();
    }

    public void clear() {
        mCount = 0;
        mNewest = -1;
        mXVelocity = 0;
        mYVelocity = 0;
    }

    public void addMovement(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            clear();
        } else if (action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_UP) {
            return;  // hover, scroll and cancel say nothing about a drag's speed
        }
        long time = event.getEventTime();
        if (mCount > 0 && time < mTime[mNewest]) clear();  // time went back: a new gesture
        mNewest = (mNewest + 1) % SAMPLES;
        mX[mNewest] = event.getX();
        mY[mNewest] = event.getY();
        mTime[mNewest] = time;
        if (mCount < SAMPLES) mCount++;
    }

    public void computeCurrentVelocity(int units) {
        computeCurrentVelocity(units, Float.MAX_VALUE);
    }

    /** Velocity in pixels per {@code units} milliseconds, each axis clamped to +-maxVelocity. */
    public void computeCurrentVelocity(int units, float maxVelocity) {
        mXVelocity = 0;
        mYVelocity = 0;
        if (mCount < 2) return;
        long newest = mTime[mNewest];
        // Walk back from the newest sample while it stays recent and unbroken.
        int used = 1;
        long later = newest;
        for (int k = 1; k < mCount; k++) {
            int i = (mNewest - k + SAMPLES) % SAMPLES;
            long t = mTime[i];
            if (newest - t > HORIZON_MS || later - t > STOPPED_MS) break;
            later = t;
            used++;
        }
        if (used < 2) return;
        double sumT = 0, sumX = 0, sumY = 0;
        for (int k = 0; k < used; k++) {
            int i = (mNewest - k + SAMPLES) % SAMPLES;
            sumT += mTime[i] - newest;
            sumX += mX[i];
            sumY += mY[i];
        }
        double meanT = sumT / used, meanX = sumX / used, meanY = sumY / used;
        double stt = 0, stx = 0, sty = 0;
        for (int k = 0; k < used; k++) {
            int i = (mNewest - k + SAMPLES) % SAMPLES;
            double dt = (mTime[i] - newest) - meanT;
            stt += dt * dt;
            stx += dt * (mX[i] - meanX);
            sty += dt * (mY[i] - meanY);
        }
        if (stt == 0) return;  // every sample at the same instant: no direction in time
        mXVelocity = clamp((float) (stx / stt * units), maxVelocity);
        mYVelocity = clamp((float) (sty / stt * units), maxVelocity);
    }

    private static float clamp(float v, float max) {
        return Math.max(-max, Math.min(max, v));
    }

    public float getXVelocity() { return mXVelocity; }
    public float getYVelocity() { return mYVelocity; }
    public float getXVelocity(int id) { return id == 0 ? mXVelocity : 0; }
    public float getYVelocity(int id) { return id == 0 ? mYVelocity : 0; }
}
