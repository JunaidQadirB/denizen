package android.view;

import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;

/**
 * Connects a View tree to one macOS window (an NSWindow with a flipped NSView,
 * created by the denizen-art launcher). Sizes and coordinates are Android pixels
 * (backing-store pixels); the launcher scales them to points. Each frame the native
 * view calls beginFrame() and then onDraw(), clipped to what changed; invalidate() and
 * requestLayout() mark the NSView dirty, so nothing runs while the window is
 * idle. Mouse, wheel and key events arrive through the on* callbacks; keys go
 * to the WindowCallback (the Activity) first, which hands them to the
 * focused view.
 * @hide
 */
public final class ViewRootImpl implements ViewParent {
    /** The window token views hand out (getWindowToken); identity only. */
    final android.os.IBinder token = new android.os.Binder();
    /** Read by AndroidX through reflection (visible insets: none on a Mac window). */
    final View.AttachInfo mAttachInfo = new View.AttachInfo();
    /** Where key events and the window's close go (Activity, via ActivityThread). */
    public interface WindowCallback {
        boolean dispatchKeyEvent(KeyEvent event);
        void onWindowClosed();
    }

    private View mView;
    private long mWindow;  // native window handle

    /** @hide The native window (for NativeOverlay), 0 before the window opens. */
    long windowHandle() { return mWindow; }
    private int mWidth = -1;
    private int mHeight = -1;
    private boolean mLayoutRequested = true;
    private final android.graphics.Rect mDirty = new android.graphics.Rect();
    private View mFocused;
    private WindowCallback mCallback;
    private long mDownTime;

    // The toast overlay: drawn over the tree, gone after its duration.
    private Object mToastToken;
    private View mToastView;
    private boolean mToastNeedsLayout;
    private int mToastGravity;
    private int mToastX;
    private int mToastY;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final ViewTreeObserver mTreeObserver = new ViewTreeObserver();

    /** @hide The window's tree observer (View.getViewTreeObserver). */
    public ViewTreeObserver getTreeObserver() { return mTreeObserver; }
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
        damageAll();  // a new tree: nothing on screen is current, even where frames match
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
    public boolean isLayoutRequested() { return mLayoutRequested; }

    @Override
    public void invalidateChild(View child) {
        child.invalidate();
    }

    /** Window pixels to redraw at the next frame (views report them through View.damage). */
    void damage(float l, float t, float r, float b) {
        mDirty.union((int) Math.floor(l), (int) Math.floor(t), (int) Math.ceil(r), (int) Math.ceil(b));
        scheduleDraw();
    }

    /** The whole window: popups and toasts coming or going, a transformed root. */
    void damageAll() {
        mDirty.set(0, 0, Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2);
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

    // ---------------------------------------------------------------- panels (WindowManager.addView)

    /** A window added through WindowManager (popups, menus): drawn and hit first, topmost last. */
    private static final class Panel {
        final View view;
        final WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
        boolean needsLayout = true;  // added or its parameters changed

        Panel(View view, WindowManager.LayoutParams lp) {
            this.view = view;
            this.lp.copyFrom(lp);
        }
    }

    private final List<Panel> mPanels = new ArrayList<>();
    private Panel mTouchPanel;  // the panel that took this gesture's ACTION_DOWN

    /** @hide WindowManager.addView for this window. */
    public void addPanel(View view, ViewGroup.LayoutParams params) {
        if (view.mParent != null) {
            throw new IllegalStateException("View " + view + " has already been added to the window manager.");
        }
        WindowManager.LayoutParams lp = params instanceof WindowManager.LayoutParams
                ? (WindowManager.LayoutParams) params : new WindowManager.LayoutParams();
        if (!(params instanceof WindowManager.LayoutParams)) {
            lp.width = params.width;
            lp.height = params.height;
        }
        mPanels.add(new Panel(view, lp));
        view.mParent = this;
        view.dispatchAttachedToWindow(true);
        if ((lp.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0) {
            view.requestFocus();
        }
        damageAll();
    }

    /** @hide WindowManager.updateViewLayout. */
    public void updatePanel(View view, ViewGroup.LayoutParams params) {
        for (Panel p : mPanels) {
            if (p.view == view && params instanceof WindowManager.LayoutParams) {
                p.lp.copyFrom((WindowManager.LayoutParams) params);
                p.needsLayout = true;
                damageAll();
                return;
            }
        }
        throw new IllegalArgumentException("View=" + view + " not attached to window manager");
    }

    /** @hide WindowManager.removeView. */
    public void removePanel(View view) {
        for (int i = 0; i < mPanels.size(); i++) {
            Panel p = mPanels.get(i);
            if (p.view == view) {
                mPanels.remove(i);
                if (mTouchPanel == p) mTouchPanel = null;
                if (mFocused != null && isDescendant(mFocused, view)) setFocusedView(null);
                view.dispatchAttachedToWindow(false);
                view.mParent = null;
                damageAll();
                return;
            }
        }
        throw new IllegalArgumentException("View=" + view + " not attached to window manager");
    }

    private static boolean isDescendant(View v, View ancestor) {
        while (v != null) {
            if (v == ancestor) return true;
            v = v.mParent instanceof View ? (View) v.mParent : null;
        }
        return false;
    }

    private void layoutPanel(Panel p, int width, int height) {
        View v = p.view;
        v.measure(panelSpec(p.lp.width, width), panelSpec(p.lp.height, height));
        int w = v.getMeasuredWidth();
        int h = v.getMeasuredHeight();
        int gravity = p.lp.gravity == 0 ? Gravity.TOP | Gravity.START : p.lp.gravity;
        int left;
        switch (Gravity.getAbsoluteGravity(gravity, 0) & Gravity.HORIZONTAL_GRAVITY_MASK) {
            case Gravity.CENTER_HORIZONTAL: left = (width - w) / 2 + p.lp.x; break;
            case Gravity.RIGHT: left = width - w - p.lp.x; break;
            default: left = p.lp.x; break;
        }
        int top;
        switch (gravity & Gravity.VERTICAL_GRAVITY_MASK) {
            case Gravity.CENTER_VERTICAL: top = (height - h) / 2 + p.lp.y; break;
            case Gravity.BOTTOM: top = height - h - p.lp.y; break;
            default: top = p.lp.y; break;
        }
        v.layout(left, top, left + w, top + h);
        p.needsLayout = false;
    }

    private static int panelSpec(int size, int available) {
        if (size >= 0) return View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY);
        if (size == ViewGroup.LayoutParams.MATCH_PARENT) {
            return View.MeasureSpec.makeMeasureSpec(available, View.MeasureSpec.EXACTLY);
        }
        return View.MeasureSpec.makeMeasureSpec(available, View.MeasureSpec.AT_MOST);
    }

    private void drawPanels(Canvas canvas, int width, int height) {
        for (Panel p : mPanels) {
            if ((p.lp.flags & WindowManager.LayoutParams.FLAG_DIM_BEHIND) != 0 && p.lp.dimAmount > 0) {
                android.graphics.Paint dim = new android.graphics.Paint();
                dim.setColor(Math.round(Math.min(1f, p.lp.dimAmount) * 255) << 24);
                canvas.drawRect(0, 0, width, height, dim);
            }
            canvas.save();
            canvas.translate(p.view.getLeft(), p.view.getTop());
            if (p.view.getZ() > 0) p.view.drawElevationShadow(canvas, p.view.getZ());
            canvas.clipRect(0, 0, p.view.getWidth(), p.view.getHeight());
            p.view.draw(canvas);
            canvas.restore();
        }
    }

    private static boolean modal(Panel p) {
        return (p.lp.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL) == 0
                && (p.lp.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) == 0;
    }

    private static boolean dispatchToPanel(Panel p, MotionEvent ev) {
        float dx = -p.view.getLeft();
        float dy = -p.view.getTop();
        ev.offsetLocation(dx, dy);
        boolean handled = p.view.dispatchTouchEvent(ev);
        ev.offsetLocation(-dx, -dy);
        return handled;
    }

    /** Touches go to the topmost panel they hit; a modal panel takes every touch. */
    private boolean dispatchTouchToPanels(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action != MotionEvent.ACTION_DOWN) {
            if (mTouchPanel == null) return false;
            Panel p = mTouchPanel;
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) mTouchPanel = null;
            dispatchToPanel(p, ev);
            return true;
        }
        mTouchPanel = null;
        for (int i = mPanels.size() - 1; i >= 0; i--) {
            Panel p = mPanels.get(i);
            if ((p.lp.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0) continue;
            boolean inside = ev.getX() >= p.view.getLeft() && ev.getX() < p.view.getRight()
                    && ev.getY() >= p.view.getTop() && ev.getY() < p.view.getBottom();
            if (inside || modal(p)) {
                mTouchPanel = p;
                dispatchToPanel(p, ev);
                return true;
            }
            if ((p.lp.flags & WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH) != 0) {
                MotionEvent outside = MotionEvent.obtain(ev);
                outside.setAction(MotionEvent.ACTION_OUTSIDE);
                dispatchToPanel(p, outside);
            }
        }
        return false;
    }

    /** The topmost focusable panel's root, which sees keys before the Activity. */
    private View keyPanel() {
        for (int i = mPanels.size() - 1; i >= 0; i--) {
            Panel p = mPanels.get(i);
            if ((p.lp.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0) return p.view;
        }
        return null;
    }

    // ---------------------------------------------------------------- toast

    public void showToast(Object token, View view, int gravity, int x, int y, long durationMs) {
        hideToast();
        mToastToken = token;
        mToastView = view;
        mToastNeedsLayout = true;
        mToastGravity = gravity;
        mToastX = x;
        mToastY = y;
        view.mParent = this;
        view.dispatchAttachedToWindow(true);
        mHandler.postDelayed(mHideToast, durationMs);
        damageAll();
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
            damageAll();
        }
    }

    // ---------------------------------------------------------------- native callbacks

    /**
     * Called by the native view (main thread) before each frame, sizes in pixels: lays the
     * tree out if needed, runs pre-draw listeners, and returns the window rect that changed
     * since the last frame ({left, top, right, bottom}), or null when nothing did. The native
     * side redraws that rect, plus whatever the buffer it draws into missed, through onDraw.
     */
    private int[] beginFrame(int width, int height) {
        if (mView == null) return null;
        boolean sizeChanged = width != mWidth || height != mHeight;
        if (sizeChanged || mLayoutRequested) {
            if (sizeChanged) damageAll();
            mWidth = width;
            mHeight = height;
            // Requests that reach this root during the pass are taken into it (isLayoutRequested
            // stays true, as Android's root keeps its force-layout flag), and a tree that asks
            // again by the end gets another pass, two at most, like Android's second layout
            // pass; still asking after that, it gets the next frame.
            for (int pass = 0; pass < 3; pass++) {
                mLayoutRequested = true;
                mView.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
                mView.layout(0, 0, mView.getMeasuredWidth(), mView.getMeasuredHeight());
                mLayoutRequested = false;
                if (!mView.isLayoutRequested()) break;
            }
            if (mView.isLayoutRequested()) requestLayout();
            mTreeObserver.dispatchOnGlobalLayout();
        }
        // Popups and the toast, laid out here (not while drawing, where a layout that moves
        // anything would damage, and so ask for, another frame) when new, resized or asking.
        for (Panel p : mPanels) {
            if (sizeChanged || p.needsLayout || p.view.isLayoutRequested()) layoutPanel(p, width, height);
        }
        if (mToastView != null && (sizeChanged || mToastNeedsLayout || mToastView.isLayoutRequested())) {
            layoutToast(width, height);
        }
        mTreeObserver.dispatchOnPreDraw();
        mTreeObserver.dispatchOnDraw();  // as on Android, just before the tree is drawn
        boolean changed = mDirty.intersect(0, 0, width, height);
        int[] rect = changed ? new int[] {mDirty.left, mDirty.top, mDirty.right, mDirty.bottom} : null;
        mDirty.setEmpty();
        return rect;
    }

    /** Draws the frame into a CGContext the native side has clipped to what it redraws (once per tile). */
    private void onDraw(long cgContext, int width, int height) {
        if (mView == null) return;
        Canvas canvas = new Canvas(cgContext);
        mView.draw(canvas);
        drawPanels(canvas, width, height);
        if (mToastView != null) {
            drawToast(canvas);
        }
    }

    private void layoutToast(int width, int height) {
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
        mToastNeedsLayout = false;
    }

    private void drawToast(Canvas canvas) {
        canvas.save();
        canvas.translate(mToastView.getLeft(), mToastView.getTop());
        mToastView.draw(canvas);
        canvas.restore();
    }

    /** Script step "tree": the view hierarchy on stderr, for diagnosing layout and drawing. */
    private void dumpTree() {
        StringBuilder sb = new StringBuilder("denizen-art: view tree\n");
        if (mView != null) dumpView(sb, mView, 0);
        System.err.print(sb);
        System.err.flush();
    }

    private static void dumpView(StringBuilder sb, View v, int depth) {
        for (int i = 0; i < depth; i++) sb.append("  ");
        int[] at = new int[2];
        v.getLocationInWindow(at);
        sb.append(v.getClass().getName());
        if (v.getId() != View.NO_ID) {
            try {
                sb.append(" #").append(v.getResources().getResourceEntryName(v.getId()));
            } catch (RuntimeException e) {
                sb.append(" #0x").append(Integer.toHexString(v.getId()));
            }
        }
        sb.append(' ').append(at[0]).append(',').append(at[1]).append(' ')
                .append(v.getWidth()).append('x').append(v.getHeight());
        if (v.getVisibility() != View.VISIBLE) sb.append(v.getVisibility() == View.GONE ? " GONE" : " INVISIBLE");
        if (v.getAlpha() < 1f) sb.append(" alpha=").append(v.getAlpha());
        if (v instanceof android.widget.TextView) {
            CharSequence t = ((android.widget.TextView) v).getText();
            if (t != null && t.length() > 0) {
                String s = t.toString().replace('\n', ' ');
                sb.append(" \"").append(s.length() > 40 ? s.substring(0, 40) + "…" : s).append('"');
            }
        }
        android.graphics.drawable.Drawable bg = v.getBackground();
        if (bg != null) sb.append(" bg=").append(drawableInfo(bg));
        if (v instanceof android.widget.ImageView) {
            android.graphics.drawable.Drawable d = ((android.widget.ImageView) v).getDrawable();
            if (d != null) sb.append(" src=").append(drawableInfo(d));
        }
        sb.append('\n');
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) dumpView(sb, g.getChildAt(i), depth + 1);
        }
    }

    private static String drawableInfo(android.graphics.drawable.Drawable d) {
        android.graphics.Rect b = d.getBounds();
        return d.getClass().getSimpleName() + "(" + d.getIntrinsicWidth() + "x" + d.getIntrinsicHeight()
                + " @" + b.left + "," + b.top + "," + b.right + "," + b.bottom + ")";
    }

    /** onMouse's action for a right-click (secondary button down and up). */
    private static final int ACTION_SECONDARY_CLICK = 100;

    /**
     * Mouse button 1 as a finger: action is ACTION_DOWN, ACTION_MOVE or ACTION_UP; pixels.
     * ACTION_SECONDARY_CLICK is a right-click.
     */
    private void onMouse(int action, float x, float y) {
        if (mView == null) return;
        if (action == ACTION_SECONDARY_CLICK) {
            // A right-click is a long press: press, fire the long press the press scheduled, cancel.
            onMouse(MotionEvent.ACTION_DOWN, x, y);
            View.firePendingLongPress();
            onMouse(MotionEvent.ACTION_CANCEL, x, y);
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) mDownTime = now;
        MotionEvent ev = MotionEvent.obtain(mDownTime, now, action, x, y, 0);
        if (!dispatchTouchToPanels(ev)) {
            mView.dispatchTouchEvent(ev);
        }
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
        View panel = keyPanel();
        if (panel != null && panel.dispatchKeyEvent(ev)) {
            return;
        }
        if (panel == null && mCallback != null && mCallback.dispatchKeyEvent(ev)) {
            return;
        }
        if (keyCode == KeyEvent.KEYCODE_TAB && action == KeyEvent.ACTION_DOWN) {
            moveFocus((metaState & KeyEvent.META_SHIFT_ON) == 0);
        } else if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            // Android's fallback: an unhandled Escape is Back.
            KeyEvent back = new KeyEvent(now, now, action, KeyEvent.KEYCODE_BACK, 0, metaState);
            if (panel != null && panel.dispatchKeyEvent(back)) return;
            if (mCallback != null) mCallback.dispatchKeyEvent(back);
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
