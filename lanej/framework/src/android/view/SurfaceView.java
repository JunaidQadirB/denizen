package android.view;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Looper;
import android.util.AttributeSet;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

/**
 * A view with its own drawing surface, drawn from any thread. Here the surface
 * is a bitmap the size of the view (or the fixed size), drawn into the view
 * tree: lockCanvas hands out a canvas on it and holds the surface lock until
 * unlockCanvasAndPost, which invalidates the view. The surface exists while the
 * view is attached and laid out; its callbacks run on the UI thread, created
 * and changed after layout, destroyed on detach. An opaque surface starts
 * black. A producer thread's posts are paced to 60 a second, as a display's
 * buffer queue paces them, so a drawing loop does not spin a core.
 */
public class SurfaceView extends View {
    private static final long FRAME_NANOS = 16_666_667L;

    private final Holder mHolder = new Holder();
    private final Surface mSurface = new Surface(mHolder);
    private final ArrayList<SurfaceHolder.Callback> mCallbacks = new ArrayList<>();
    private final ReentrantLock mSurfaceLock = new ReentrantLock();
    private final AtomicBoolean mInvalidatePending = new AtomicBoolean();
    private final Rect mSurfaceFrame = new Rect();
    private Bitmap mBitmap;      // guarded by mSurfaceLock
    private Canvas mCanvas;      // guarded by mSurfaceLock
    private int mLockSaveCount;  // guarded by mSurfaceLock
    private volatile boolean mCreated;
    private boolean mCreating;
    private boolean mWindowAttached;
    private boolean mUpdatePosted;
    private int mFormat = PixelFormat.RGB_565;
    private int mFixedWidth = -1;
    private int mFixedHeight = -1;
    private long mLastPostNanos;  // touched only by the posting thread

    private final Runnable mUpdate = () -> {
        mUpdatePosted = false;
        updateSurface();
    };

    private final Runnable mInvalidate = () -> {
        mInvalidatePending.set(false);
        invalidate();
    };

    public SurfaceView(Context context) {
        this(context, null);
    }

    public SurfaceView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SurfaceView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public SurfaceView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public SurfaceHolder getHolder() {
        return mHolder;
    }

    public void setZOrderOnTop(boolean onTop) {}
    public void setZOrderMediaOverlay(boolean isMediaOverlay) {}
    public void setSecure(boolean isSecure) {}
    public boolean gatherTransparentRegion(android.graphics.Region region) { return true; }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mWindowAttached = true;
        postUpdate();
    }

    @Override
    protected void onDetachedFromWindow() {
        mWindowAttached = false;
        if (mUpdatePosted) {
            removeCallbacks(mUpdate);
            mUpdatePosted = false;
        }
        updateSurface();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        postUpdate();
    }

    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        postUpdate();
    }

    /** Runs updateSurface after the current traversal, so callbacks never run inside layout. */
    private void postUpdate() {
        if (mUpdatePosted || !mWindowAttached) return;
        mUpdatePosted = true;
        post(mUpdate);
    }

    private int surfaceWidth() { return mFixedWidth > 0 ? mFixedWidth : getWidth(); }
    private int surfaceHeight() { return mFixedHeight > 0 ? mFixedHeight : getHeight(); }

    /** Creates, resizes or destroys the surface to match the view, telling the callbacks. */
    private void updateSurface() {
        int w = surfaceWidth();
        int h = surfaceHeight();
        boolean wanted = mWindowAttached && getVisibility() == VISIBLE && w > 0 && h > 0;
        if (!wanted) {
            if (!mCreated) return;
            mCreated = false;
            for (SurfaceHolder.Callback c : callbacks()) c.surfaceDestroyed(mHolder);
            mSurfaceLock.lock();
            try {
                mBitmap = null;
                mCanvas = null;
            } finally {
                mSurfaceLock.unlock();
            }
            return;
        }
        boolean resized = mCreated && (mSurfaceFrame.width() != w || mSurfaceFrame.height() != h);
        if (mCreated && !resized) return;
        mSurfaceLock.lock();
        try {
            mBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            mCanvas = new Canvas(mBitmap);
            if (!PixelFormat.formatHasAlpha(mFormat)) mCanvas.drawColor(Color.BLACK);
            mSurfaceFrame.set(0, 0, w, h);
        } finally {
            mSurfaceLock.unlock();
        }
        if (!mCreated) {
            mCreated = true;
            mCreating = true;
            try {
                for (SurfaceHolder.Callback c : callbacks()) c.surfaceCreated(mHolder);
            } finally {
                mCreating = false;
            }
        }
        for (SurfaceHolder.Callback c : callbacks()) c.surfaceChanged(mHolder, mFormat, w, h);
        for (SurfaceHolder.Callback c : callbacks()) {
            if (c instanceof SurfaceHolder.Callback2) ((SurfaceHolder.Callback2) c).surfaceRedrawNeeded(mHolder);
        }
        invalidate();
    }

    private SurfaceHolder.Callback[] callbacks() {
        synchronized (mCallbacks) {
            return mCallbacks.toArray(new SurfaceHolder.Callback[0]);
        }
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        mSurfaceLock.lock();
        try {
            if (mBitmap == null) {
                if (!PixelFormat.formatHasAlpha(mFormat)) canvas.drawColor(Color.BLACK);
            } else if (mBitmap.getWidth() == getWidth() && mBitmap.getHeight() == getHeight()) {
                canvas.drawBitmap(mBitmap, 0, 0, null);
            } else {
                canvas.drawBitmap(mBitmap, null, new Rect(0, 0, getWidth(), getHeight()), null);
            }
        } finally {
            mSurfaceLock.unlock();
        }
    }

    private Canvas lockCanvasInternal(Rect dirty) {
        mSurfaceLock.lock();
        if (mCanvas == null) {
            mSurfaceLock.unlock();
            return null;
        }
        mLockSaveCount = mCanvas.save();
        if (dirty != null) {
            dirty.intersect(mSurfaceFrame);
            mCanvas.clipRect(dirty);
        }
        return mCanvas;
    }

    private void unlockCanvasAndPostInternal(Canvas canvas) {
        if (!mSurfaceLock.isHeldByCurrentThread()) {
            throw new IllegalStateException("Surface was not locked");
        }
        try {
            if (canvas != mCanvas) throw new IllegalArgumentException("canvas object must be the same instance that "
                    + "was previously returned by lockCanvas");
            mCanvas.restoreToCount(mLockSaveCount);
        } finally {
            mSurfaceLock.unlock();
        }
        if (mInvalidatePending.compareAndSet(false, true)) post(mInvalidate);
        if (Looper.myLooper() != Looper.getMainLooper()) pace();
    }

    /** Holds a producer thread to one post per frame interval. */
    private void pace() {
        long now = System.nanoTime();
        long wait = mLastPostNanos + FRAME_NANOS - now;
        if (wait > 0) {
            try {
                Thread.sleep(wait / 1_000_000L, (int) (wait % 1_000_000L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            now = System.nanoTime();
        }
        mLastPostNanos = now;
    }

    /** The holder SurfaceView hands out. */
    final class Holder implements SurfaceHolder {
        boolean isValid() { return mCreated; }

        @Override
        public void addCallback(Callback callback) {
            synchronized (mCallbacks) {
                if (!mCallbacks.contains(callback)) mCallbacks.add(callback);
            }
        }

        @Override
        public void removeCallback(Callback callback) {
            synchronized (mCallbacks) {
                mCallbacks.remove(callback);
            }
        }

        @Override
        public boolean isCreating() { return mCreating; }

        @Override
        public void setType(int type) {}

        @Override
        public void setFixedSize(int width, int height) {
            if (mFixedWidth == width && mFixedHeight == height) return;
            mFixedWidth = width;
            mFixedHeight = height;
            requestLayout();
            postUpdate();
        }

        @Override
        public void setSizeFromLayout() {
            if (mFixedWidth < 0 && mFixedHeight < 0) return;
            mFixedWidth = -1;
            mFixedHeight = -1;
            requestLayout();
            postUpdate();
        }

        @Override
        public void setFormat(int format) {
            mFormat = format == PixelFormat.OPAQUE ? PixelFormat.RGB_565 : format;
        }

        @Override
        public void setKeepScreenOn(boolean screenOn) {
            SurfaceView.this.setKeepScreenOn(screenOn);
        }

        @Override
        public Canvas lockCanvas() { return lockCanvasInternal(null); }

        @Override
        public Canvas lockCanvas(Rect dirty) { return lockCanvasInternal(dirty); }

        @Override
        public Canvas lockHardwareCanvas() { return lockCanvasInternal(null); }

        @Override
        public void unlockCanvasAndPost(Canvas canvas) { unlockCanvasAndPostInternal(canvas); }

        @Override
        public Rect getSurfaceFrame() {
            return new Rect(mSurfaceFrame);
        }

        @Override
        public Surface getSurface() { return mSurface; }
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return SurfaceView.class.getName();
    }
}
