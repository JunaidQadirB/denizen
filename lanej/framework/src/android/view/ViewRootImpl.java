package android.view;

import android.graphics.Canvas;

/**
 * Connects a View tree to one macOS window (an NSWindow with a flipped
 * NSView, created by the aom-art launcher). The native view calls draw() from
 * drawRect: on the main thread; invalidate() and requestLayout() mark the
 * NSView dirty, so nothing runs while the window is idle.
 * @hide
 */
public final class ViewRootImpl implements ViewParent {
    private final View mView;
    private long mWindow;  // native window handle
    private int mWidth = -1;
    private int mHeight = -1;
    private boolean mLayoutRequested = true;
    private Runnable mOnClosed;

    public ViewRootImpl(View view) {
        mView = view;
        view.mParent = this;
    }

    public void open(String title, int width, int height, Runnable onClosed) {
        mOnClosed = onClosed;
        mWindow = nativeCreateWindow(this, title, width, height);
        if (mWindow == 0) {
            throw new IllegalStateException("Could not create a window");
        }
    }

    public void setTitle(CharSequence title) {
        if (mWindow != 0) {
            nativeSetTitle(mWindow, title == null ? "" : title.toString());
        }
    }

    /** Runs the macOS event loop until the window closes or close() is called. */
    public void runUntilClosed() {
        nativeRunUntilClosed(mWindow);
    }

    public void close() {
        if (mWindow != 0) {
            nativeClose(mWindow);
        }
    }

    @Override
    public ViewParent getParent() { return null; }

    @Override
    public void requestLayout() {
        mLayoutRequested = true;
        scheduleDraw();
    }

    @Override
    public void invalidateChild(View child) {
        scheduleDraw();
    }

    private void scheduleDraw() {
        if (mWindow != 0) {
            nativeInvalidate(mWindow);
        }
    }

    /** Called by the native view (main thread) with a CGContext for one frame. */
    private void onDraw(long cgContext, int width, int height) {
        if (width != mWidth || height != mHeight || mLayoutRequested) {
            mWidth = width;
            mHeight = height;
            mLayoutRequested = false;
            mView.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            mView.layout(0, 0, mView.getMeasuredWidth(), mView.getMeasuredHeight());
        }
        Canvas canvas = new Canvas(cgContext);
        mView.draw(canvas);
    }

    /** Called by the native window when the user closes it. */
    private void onClosed() {
        mWindow = 0;
        if (mOnClosed != null) {
            mOnClosed.run();
        }
    }

    private static native long nativeCreateWindow(ViewRootImpl root, String title, int width,
            int height);
    private static native void nativeSetTitle(long window, String title);
    private static native void nativeInvalidate(long window);
    private static native void nativeRunUntilClosed(long window);
    private static native void nativeClose(long window);
}
