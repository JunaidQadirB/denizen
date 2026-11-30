package android.view;

import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;

/**
 * A buffer a producer draws into. A SurfaceView's surface draws through its
 * holder (a bitmap the view shows); a surface made from a SurfaceTexture has
 * no consumer here and is never valid.
 */
public class Surface {
    public static final int ROTATION_0 = 0;
    public static final int ROTATION_90 = 1;
    public static final int ROTATION_180 = 2;
    public static final int ROTATION_270 = 3;

    /** Thrown when a surface cannot be locked. */
    public static class OutOfResourcesException extends RuntimeException {
        public OutOfResourcesException() {}

        public OutOfResourcesException(String name) {
            super(name);
        }
    }

    private final SurfaceHolder mHolder;  // null: no consumer
    private boolean mReleased;

    /** @hide A SurfaceView's surface. */
    Surface(SurfaceHolder holder) {
        mHolder = holder;
    }

    public Surface(SurfaceTexture surfaceTexture) {
        if (surfaceTexture == null) throw new IllegalArgumentException("surfaceTexture must not be null");
        mHolder = null;
    }

    /** True while the SurfaceView's surface exists (between surfaceCreated and surfaceDestroyed). */
    public boolean isValid() {
        return !mReleased && mHolder instanceof SurfaceView.Holder && ((SurfaceView.Holder) mHolder).isValid();
    }

    public void release() {
        mReleased = true;
    }

    public Canvas lockCanvas(Rect inOutDirty) throws OutOfResourcesException, IllegalArgumentException {
        Canvas c = isValid() ? mHolder.lockCanvas(inOutDirty) : null;
        if (c == null) throw new OutOfResourcesException("Surface is not valid");
        return c;
    }

    public Canvas lockHardwareCanvas() {
        return lockCanvas(null);
    }

    public void unlockCanvasAndPost(Canvas canvas) {
        if (mHolder == null) throw new IllegalStateException("Surface was not locked");
        mHolder.unlockCanvasAndPost(canvas);
    }

    @Override
    public String toString() {
        return "Surface(valid=" + isValid() + ")";
    }
}
