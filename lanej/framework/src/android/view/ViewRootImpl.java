package android.view;

import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;

/**
 * Connects a View tree to one macOS window (an NSWindow with a flipped NSView,
 * created by the aom-art launcher). Sizes and coordinates are Android pixels
 * (backing-store pixels); the launcher scales them to points. The native view
 * calls onDraw() from drawRect: on the main thread; invalidate() and
 * requestLayout() mark the NSView dirty, so nothing runs while the window is
 * idle. Mouse, wheel and key events arrive through the on* callbacks; keys go
 * to the WindowCallback (the Activity) first, which hands them to the
 * focused view.
 * @hide
 */
public final class ViewRootImpl implements ViewParent {
    /** Where key events and the window's close go (Activity, via ActivityThread). */
    public interface WindowCallback {
        boolean dispatchKeyEvent(KeyEvent event);
        void onWindowClosed();
    }

    private View mView;
    private long mWindow;  // native window handle
    private int mWidth = -1;
    private int mHeight = -1;
    private boolean mLayoutRequested = true;
    private View mFocused;
    private WindowCallback mCallback;
    private long mDownTime;

    // The toast overlay: drawn over the tree, gone after its duration.
    private Object mToastToken;
    private View mToastView;
    private int mToastGravity;
    private int mToastX;
    private int mToastY;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mHideToast = this::hideToast;

    /** The main screen's backing scale (2 on Retina), before any window exists. */
    public static float screenBackingScale() {
        return nativeScreenScale();
    }

    public void setCallback(WindowCallback callback) {
        mCallback = callback;
    }

    /** Shows view as the window's content (each Activity's decor in turn). */
    public void setView(View view) {
        if (mView == view) return;
        if (mFocused != null) {
            View old = mFocused;
            mFocused = null;
            old.dispatchFocusChanged(false);
        }
        if (mView != null) {
            mView.dispatchAttachedToWindow(false);
            mView.mParent = null;
        }
        mView = view;
        view.mParent = this;
        view.dispatchAttachedToWindow(true);
        requestLayout();
    }

    public View getView() { return mView; }

    /** Opens the window; width and height are in points (dp). */
    public void open(String title, int widthDp, int heightDp) {
        mWindow = nativeCreateWindow(this, title, widthDp, heightDp);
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

    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {}

    private void scheduleDraw() {
        if (mWindow != 0) {
            nativeInvalidate(mWindow);
        }
    }

    // ---------------------------------------------------------------- focus

    public View getFocusedView() { return mFocused; }

    /** @hide Moves focus to v (null clears it), telling both views. */
    public void setFocusedView(View v) {
        if (mFocused == v) return;
        View old = mFocused;
        mFocused = v;
        if (old != null) old.dispatchFocusChanged(false);
        if (v != null) v.dispatchFocusChanged(true);
    }

    /** Gives focus to the first view that takes focus in touch mode (an EditText), as Android does. */
    public void focusFirstTouchFocusable() {
        if (mFocused != null || !(mView instanceof ViewGroup)) return;
        List<View> all = new ArrayList<>();
        ((ViewGroup) mView).addFocusables(all);
        for (View v : all) {
            if (v.isFocusableInTouchMode() && v.requestFocus()) return;
        }
    }

    /** Tab and Shift-Tab: the next or previous focusable view in tree order. */
    public void moveFocus(boolean forward) {
        if (!(mView instanceof ViewGroup)) return;
        List<View> all = new ArrayList<>();
        ((ViewGroup) mView).addFocusables(all);
        if (all.isEmpty()) return;
        int i = all.indexOf(mFocused);
        int n = all.size();
        for (int step = 1; step <= n; step++) {
            View next = all.get(((i < 0 ? (forward ? -1 : 0) : i) + (forward ? step : -step) + n * 2) % n);
            if (next.requestFocus()) return;
        }
    }

    // ---------------------------------------------------------------- toast

    public void showToast(Object token, View view, int gravity, int x, int y, long durationMs) {
        hideToast();
        mToastToken = token;
        mToastView = view;
        mToastGravity = gravity;
        mToastX = x;
        mToastY = y;
        view.mParent = this;
        view.dispatchAttachedToWindow(true);
        mHandler.postDelayed(mHideToast, durationMs);
        scheduleDraw();
    }

    public void cancelToast(Object token) {
        if (mToastToken == token) hideToast();
    }

    private void hideToast() {
        mHandler.removeCallbacks(mHideToast);
        if (mToastView != null) {
            mToastView.dispatchAttachedToWindow(false);
            mToastView.mParent = null;
            mToastView = null;
            mToastToken = null;
            scheduleDraw();
        }
    }

    // ---------------------------------------------------------------- native callbacks

    /** Called by the native view (main thread) with a CGContext for one frame, sizes in pixels. */
    private void onDraw(long cgContext, int width, int height) {
        if (mView == null) return;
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
        if (mToastView != null) {
            drawToast(canvas, width, height);
        }
    }

    private void drawToast(Canvas canvas, int width, int height) {
        int margin = Math.round(24 * mView.getResources().getDisplayMetrics().density);
        mToastView.measure(View.MeasureSpec.makeMeasureSpec(width - 2 * margin, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
        int w = mToastView.getMeasuredWidth();
        int h = mToastView.getMeasuredHeight();
        int left = Gravity.offsetX(mToastGravity, width, w) + mToastX;
        int top;
        switch (mToastGravity & Gravity.VERTICAL_GRAVITY_MASK) {
            case Gravity.TOP: top = mToastY; break;
            case Gravity.CENTER_VERTICAL: top = (height - h) / 2 + mToastY; break;
            default: top = height - h - mToastY; break;
        }
        mToastView.layout(left, top, left + w, top + h);
        canvas.save();
        canvas.translate(left, top);
        mToastView.draw(canvas);
        canvas.restore();
    }

    /** Mouse button 1 as a finger: action is ACTION_DOWN, ACTION_MOVE or ACTION_UP; pixels. */
    private void onMouse(int action, float x, float y) {
        if (mView == null) return;
        long now = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) mDownTime = now;
        MotionEvent ev = MotionEvent.obtain(mDownTime, now, action, x, y, 0);
        mView.dispatchTouchEvent(ev);
    }

    /** Wheel or trackpad: deltas in pixels, positive dy scrolls content up (toward the top). */
    private void onScroll(float x, float y, float dx, float dy) {
        if (mView == null) return;
        float factor = mView.getVerticalScrollFactor();
        MotionEvent ev = MotionEvent.obtainScroll(SystemClock.uptimeMillis(), x, y, dx / factor, dy / factor);
        mView.dispatchGenericMotionEvent(ev);
    }

    /** A key: Android key code, the character it typed (0 for none), META_* state. */
    private void onKey(int action, int keyCode, int unicodeChar, int metaState) {
        long now = SystemClock.uptimeMillis();
        KeyEvent ev = new KeyEvent(now, now, action, keyCode, 0, metaState, unicodeChar);
        if (mCallback != null && mCallback.dispatchKeyEvent(ev)) {
            return;
        }
        if (keyCode == KeyEvent.KEYCODE_TAB && action == KeyEvent.ACTION_DOWN) {
            moveFocus((metaState & KeyEvent.META_SHIFT_ON) == 0);
        } else if (keyCode == KeyEvent.KEYCODE_ESCAPE && mCallback != null) {
            // Android's fallback: an unhandled Escape is Back.
            mCallback.dispatchKeyEvent(new KeyEvent(now, now, action, KeyEvent.KEYCODE_BACK, 0, metaState));
        }
    }

    /** Called by the native window when the user closes it. */
    private void onClosed() {
        mWindow = 0;
        hideToast();
        if (mCallback != null) {
            mCallback.onWindowClosed();
        }
    }

    private static native float nativeScreenScale();
    private static native long nativeCreateWindow(ViewRootImpl root, String title, int width,
            int height);
    private static native void nativeSetTitle(long window, String title);
    private static native void nativeInvalidate(long window);
    private static native void nativeRunUntilClosed(long window);
    private static native void nativeClose(long window);
}
