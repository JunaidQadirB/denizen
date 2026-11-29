package android.view;

import android.graphics.Canvas;
import android.graphics.PorterDuff;

/**
 * @hide A native macOS view (an NSView: a WKWebView, later a map or a video layer) shown inside
 * the window at the place of the View that owns it.
 *
 * The NSView sits behind the window's drawn tiles. The owner calls punch() from onDraw, which
 * clears its bounds in the tiles to transparent, under the clip its parents set; views drawn
 * after it cover the hole again. So z-order and clipping come from the tree's own drawing, and
 * the native side only needs the owner's rect and whether it is shown, which this class sends
 * before each frame when they change. Clicks reach the NSView only where its hole is open (the
 * content view tests the tile pixel), so a drawn view over it still gets them.
 */
public final class NativeOverlay {
    private final View mOwner;
    private final long mNativeView;  // the NSView, retained by the native side until release()
    private long mWindow;            // the window it is placed in, 0 while not attached
    private final int[] mFrame = new int[4];
    private boolean mShown;

    private final ViewTreeObserver.OnPreDrawListener mPreDraw = () -> {
        update();
        return true;
    };

    /** nativeView: an NSView pointer the client's own native code created (it keeps a reference). */
    public NativeOverlay(View owner, long nativeView) {
        mOwner = owner;
        mNativeView = nativeView;
    }

    /** From the owner's onAttachedToWindow: place the NSView in the owner's window. */
    public void attach() {
        ViewRootImpl root = root();
        if (root == null || root.windowHandle() == 0 || mWindow != 0) return;
        mWindow = root.windowHandle();
        nativeAttach(mWindow, mNativeView);
        mOwner.getViewTreeObserver().addOnPreDrawListener(mPreDraw);
        mShown = false;
        update();
    }

    /** From the owner's onDetachedFromWindow: take the NSView out of the window. */
    public void detach() {
        if (mWindow == 0) return;
        mOwner.getViewTreeObserver().removeOnPreDrawListener(mPreDraw);
        nativeDetach(mNativeView);
        mWindow = 0;
    }

    /** From the owner's onDraw: open the hole the NSView shows through. */
    public void punch(Canvas canvas) {
        canvas.drawColor(0, PorterDuff.Mode.CLEAR);
    }

    /** Sends the owner's window rect and visibility when they changed since the last frame. */
    private void update() {
        if (mWindow == 0) return;
        boolean shown = mOwner.isShown() && mOwner.getWidth() > 0 && mOwner.getHeight() > 0;
        int[] f = windowRect();
        if (shown == mShown && (!shown || java.util.Arrays.equals(f, mFrame))) return;
        mShown = shown;
        System.arraycopy(f, 0, mFrame, 0, 4);
        nativeSetFrame(mNativeView, f[0], f[1], f[2], f[3], shown);
    }

    /** {left, top, width, height} of the owner in window pixels: offsets, translations, scrolls. */
    private int[] windowRect() {
        float x = 0;
        float y = 0;
        View v = mOwner;
        while (true) {
            x += v.mLeft + v.getTranslationX();
            y += v.mTop + v.getTranslationY();
            ViewParent p = v.mParent;
            if (!(p instanceof View)) break;
            View parent = (View) p;
            x -= parent.mScrollX;
            y -= parent.mScrollY;
            v = parent;
        }
        return new int[] {Math.round(x), Math.round(y), mOwner.getWidth(), mOwner.getHeight()};
    }

    private ViewRootImpl root() {
        ViewParent p = mOwner.mParent;
        while (p instanceof View) p = ((View) p).mParent;
        return p instanceof ViewRootImpl ? (ViewRootImpl) p : null;
    }

    private static native void nativeAttach(long window, long nativeView);
    private static native void nativeSetFrame(long nativeView, int left, int top, int width, int height, boolean shown);
    private static native void nativeDetach(long nativeView);
}
