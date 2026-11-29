package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

/**
 * A floating view over the window: placed below (or above) an anchor, or at a
 * given location, as a panel in the app's window. A focusable popup takes
 * every touch and Back, and a touch outside it dismisses it; an outside-
 * touchable one is dismissed by touches outside it, which still reach the app.
 */
public class PopupWindow {
    public static final int INPUT_METHOD_FROM_FOCUSABLE = 0;
    public static final int INPUT_METHOD_NEEDED = 1;
    public static final int INPUT_METHOD_NOT_NEEDED = 2;

    private static final int[] ATTRS = View.sorted(Attrs.popupBackground, Attrs.popupElevation, Attrs.overlapAnchor);

    /** Told when the popup is dismissed. */
    public interface OnDismissListener {
        void onDismiss();
    }

    private final Context mContext;
    private WindowManager mWindowManager;
    private View mContentView;
    private PopupDecorView mDecorView;
    private Drawable mBackground;
    private float mElevation;
    private int mWidth = ViewGroup.LayoutParams.WRAP_CONTENT;
    private int mHeight = ViewGroup.LayoutParams.WRAP_CONTENT;
    private boolean mFocusable;
    private boolean mTouchable = true;
    private boolean mOutsideTouchable;
    private boolean mClippingEnabled = true;
    private boolean mOverlapAnchor;
    private boolean mShowing;
    private int mInputMethodMode = INPUT_METHOD_FROM_FOCUSABLE;
    private int mSoftInputMode;
    private int mAnimationStyle = -1;
    private int mWindowLayoutType = WindowManager.LayoutParams.TYPE_APPLICATION_PANEL;
    private OnDismissListener mOnDismissListener;
    private View.OnTouchListener mTouchInterceptor;
    private View mAnchor;
    private int mAnchorXoff;
    private int mAnchorYoff;
    private int mAnchorGravity;
    private boolean mAboveAnchor;
    private final WindowManager.LayoutParams mParams = new WindowManager.LayoutParams();

    public PopupWindow(Context context) {
        this(context, null);
    }

    public PopupWindow(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.popupWindowStyle);
    }

    public PopupWindow(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public PopupWindow(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        mContext = context;
        mWindowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mBackground = a.getDrawable(java.util.Arrays.binarySearch(ATTRS, Attrs.popupBackground));
        mElevation = a.getDimension(java.util.Arrays.binarySearch(ATTRS, Attrs.popupElevation), 0);
        mOverlapAnchor = a.getBoolean(java.util.Arrays.binarySearch(ATTRS, Attrs.overlapAnchor), false);
        a.recycle();
    }

    public PopupWindow() {
        this(null, 0, 0);
    }

    public PopupWindow(View contentView) {
        this(contentView, 0, 0);
    }

    public PopupWindow(int width, int height) {
        this(null, width, height);
    }

    public PopupWindow(View contentView, int width, int height) {
        this(contentView, width, height, false);
    }

    public PopupWindow(View contentView, int width, int height, boolean focusable) {
        mContext = contentView == null ? null : contentView.getContext();
        mWindowManager = mContext == null ? null
                : (WindowManager) mContext.getSystemService(Context.WINDOW_SERVICE);
        setContentView(contentView);
        mWidth = width;
        mHeight = height;
        mFocusable = focusable;
    }

    // ---------------------------------------------------------------- properties

    public Drawable getBackground() { return mBackground; }
    public void setBackgroundDrawable(Drawable background) { mBackground = background; }
    public float getElevation() { return mElevation; }
    public void setElevation(float elevation) { mElevation = elevation; }
    public int getAnimationStyle() { return mAnimationStyle; }
    public void setAnimationStyle(int animationStyle) { mAnimationStyle = animationStyle; }
    public View getContentView() { return mContentView; }

    public void setContentView(View contentView) {
        if (mShowing) return;
        mContentView = contentView;
    }

    public void setTouchInterceptor(View.OnTouchListener l) { mTouchInterceptor = l; }
    public boolean isFocusable() { return mFocusable; }
    public void setFocusable(boolean focusable) { mFocusable = focusable; }
    public int getInputMethodMode() { return mInputMethodMode; }
    public void setInputMethodMode(int mode) { mInputMethodMode = mode; }
    public void setSoftInputMode(int mode) { mSoftInputMode = mode; }
    public int getSoftInputMode() { return mSoftInputMode; }
    public boolean isTouchable() { return mTouchable; }
    public void setTouchable(boolean touchable) { mTouchable = touchable; }
    public boolean isOutsideTouchable() { return mOutsideTouchable; }
    public void setOutsideTouchable(boolean touchable) { mOutsideTouchable = touchable; }
    public boolean isClippingEnabled() { return mClippingEnabled; }
    public void setClippingEnabled(boolean enabled) { mClippingEnabled = enabled; }
    public void setIsClippedToScreen(boolean enabled) { mClippingEnabled = enabled; }
    public boolean isClippedToScreen() { return mClippingEnabled; }
    public void setSplitTouchEnabled(boolean enabled) {}
    public boolean isSplitTouchEnabled() { return false; }
    public void setLayoutInScreenEnabled(boolean enabled) {}
    public boolean isLayoutInScreenEnabled() { return false; }
    public void setAttachedInDecor(boolean enabled) {}
    public boolean isAttachedInDecor() { return true; }
    public void setOverlapAnchor(boolean overlapAnchor) { mOverlapAnchor = overlapAnchor; }
    public boolean getOverlapAnchor() { return mOverlapAnchor; }
    public void setWindowLayoutType(int layoutType) { mWindowLayoutType = layoutType; }
    public int getWindowLayoutType() { return mWindowLayoutType; }
    public void setEpicenterBounds(Rect bounds) {}
    public Rect getEpicenterBounds() { return null; }
    public void setEnterTransition(android.transition.Transition enterTransition) {}
    public android.transition.Transition getEnterTransition() { return null; }
    public void setExitTransition(android.transition.Transition exitTransition) {}
    public android.transition.Transition getExitTransition() { return null; }
    public int getWidth() { return mWidth; }
    public void setWidth(int width) { mWidth = width; }
    public int getHeight() { return mHeight; }
    public void setHeight(int height) { mHeight = height; }
    public void setWindowLayoutMode(int widthSpec, int heightSpec) { mWidth = widthSpec; mHeight = heightSpec; }
    public boolean isShowing() { return mShowing; }
    public boolean isAboveAnchor() { return mAboveAnchor; }
    public void setOnDismissListener(OnDismissListener onDismissListener) { mOnDismissListener = onDismissListener; }

    // ---------------------------------------------------------------- showing

    public void showAtLocation(View parent, int gravity, int x, int y) {
        if (mShowing || mContentView == null) return;
        mAnchor = null;
        prepare();
        mParams.gravity = gravity == Gravity.NO_GRAVITY ? Gravity.TOP | Gravity.START : gravity;
        mParams.x = x;
        mParams.y = y;
        mWindowManager.addView(mDecorView, mParams);
        mShowing = true;
    }

    public void showAsDropDown(View anchor) {
        showAsDropDown(anchor, 0, 0);
    }

    public void showAsDropDown(View anchor, int xoff, int yoff) {
        showAsDropDown(anchor, xoff, yoff, Gravity.TOP | Gravity.START);
    }

    public void showAsDropDown(View anchor, int xoff, int yoff, int gravity) {
        if (mShowing || mContentView == null) return;
        mAnchor = anchor;
        mAnchorXoff = xoff;
        mAnchorYoff = yoff;
        mAnchorGravity = gravity;
        prepare();
        positionAtAnchor();
        mWindowManager.addView(mDecorView, mParams);
        mShowing = true;
    }

    private void prepare() {
        if (mWindowManager == null) {
            mWindowManager = (WindowManager) mContentView.getContext().getSystemService(Context.WINDOW_SERVICE);
        }
        if (mDecorView == null || mDecorView.getChildCount() == 0 || mDecorView.getChildAt(0) != mContentView) {
            mDecorView = new PopupDecorView(mContentView.getContext());
            ViewGroup.LayoutParams clp = mContentView.getLayoutParams();
            int h = clp != null && clp.height != ViewGroup.LayoutParams.MATCH_PARENT ? ViewGroup.LayoutParams.WRAP_CONTENT
                    : ViewGroup.LayoutParams.MATCH_PARENT;
            if (mContentView.getParent() instanceof ViewGroup) ((ViewGroup) mContentView.getParent()).removeView(mContentView);
            mDecorView.addView(mContentView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));
        }
        mDecorView.setBackground(mBackground);
        mDecorView.setElevation(mElevation);
        mParams.width = mWidth;
        mParams.height = mHeight;
        mParams.type = mWindowLayoutType;
        int flags = 0;
        if (!mFocusable) flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        if (mOutsideTouchable) flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        if (!mTouchable) flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        mParams.flags = flags;
        mParams.softInputMode = mSoftInputMode;
    }

    /** The anchor's window rectangle. */
    private Rect anchorRect(View anchor) {
        int[] loc = new int[2];
        anchor.getLocationInWindow(loc);
        return new Rect(loc[0], loc[1], loc[0] + anchor.getWidth(), loc[1] + anchor.getHeight());
    }

    private int windowHeight() {
        View root = mAnchor != null ? mAnchor.getRootView() : null;
        return root != null && root.getHeight() > 0 ? root.getHeight() : mContentView.getResources().getDisplayMetrics().heightPixels;
    }

    private int windowWidth() {
        View root = mAnchor != null ? mAnchor.getRootView() : null;
        return root != null && root.getWidth() > 0 ? root.getWidth() : mContentView.getResources().getDisplayMetrics().widthPixels;
    }

    /** Below the anchor (or over it when overlapping); above it when it does not fit below. */
    private void positionAtAnchor() {
        Rect a = anchorRect(mAnchor);
        int ww = windowWidth();
        int wh = windowHeight();
        int widthSpec = mWidth >= 0 ? View.MeasureSpec.makeMeasureSpec(mWidth, View.MeasureSpec.EXACTLY)
                : mWidth == ViewGroup.LayoutParams.MATCH_PARENT ? View.MeasureSpec.makeMeasureSpec(ww, View.MeasureSpec.EXACTLY)
                : View.MeasureSpec.makeMeasureSpec(ww, View.MeasureSpec.AT_MOST);
        int heightSpec = mHeight >= 0 ? View.MeasureSpec.makeMeasureSpec(mHeight, View.MeasureSpec.EXACTLY)
                : View.MeasureSpec.makeMeasureSpec(wh, View.MeasureSpec.AT_MOST);
        mDecorView.measure(widthSpec, heightSpec);
        int pw = mDecorView.getMeasuredWidth();
        int ph = mDecorView.getMeasuredHeight();
        int x = a.left + mAnchorXoff;
        if ((Gravity.getAbsoluteGravity(mAnchorGravity, 0) & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.RIGHT) {
            x = a.right - pw + mAnchorXoff;
        }
        int top = mOverlapAnchor ? a.top : a.bottom;
        int y = top + mAnchorYoff;
        mAboveAnchor = false;
        if (y + ph > wh && a.top - ph + mAnchorYoff >= 0) {
            y = (mOverlapAnchor ? a.bottom : a.top) - ph + mAnchorYoff;
            mAboveAnchor = true;
        }
        if (mClippingEnabled) {
            x = Math.max(0, Math.min(x, ww - pw));
            y = Math.max(0, Math.min(y, wh - ph));
        }
        mParams.gravity = Gravity.TOP | Gravity.START;
        mParams.x = x;
        mParams.y = y;
    }

    public int getMaxAvailableHeight(View anchor) {
        return getMaxAvailableHeight(anchor, 0);
    }

    public int getMaxAvailableHeight(View anchor, int yOffset) {
        return getMaxAvailableHeight(anchor, yOffset, false);
    }

    /** The larger of the space below the anchor and above it, less the background's padding. */
    public int getMaxAvailableHeight(View anchor, int yOffset, boolean ignoreBottomDecorations) {
        Rect a = anchorRect(anchor);
        View root = anchor.getRootView();
        int wh = root != null && root.getHeight() > 0 ? root.getHeight() : anchor.getResources().getDisplayMetrics().heightPixels;
        int anchorTop = mOverlapAnchor ? a.top : a.bottom;
        int below = wh - (anchorTop + yOffset);
        int above = a.top + yOffset;
        int available = Math.max(below, above);
        if (mBackground != null) {
            Rect pad = new Rect();
            mBackground.getPadding(pad);
            available -= pad.top + pad.bottom;
        }
        return Math.max(0, available);
    }

    public void update() {
        if (!mShowing) return;
        prepare();
        if (mAnchor != null) positionAtAnchor();
        mWindowManager.updateViewLayout(mDecorView, mParams);
    }

    public void update(int width, int height) {
        mWidth = width;
        mHeight = height;
        update();
    }

    public void update(int x, int y, int width, int height) {
        update(x, y, width, height, false);
    }

    public void update(int x, int y, int width, int height, boolean force) {
        if (width >= 0 || width == ViewGroup.LayoutParams.MATCH_PARENT) mWidth = width;
        if (height >= 0 || height == ViewGroup.LayoutParams.MATCH_PARENT) mHeight = height;
        if (!mShowing) return;
        prepare();
        if (mAnchor != null) {
            positionAtAnchor();
        } else {
            mParams.x = x;
            mParams.y = y;
        }
        mWindowManager.updateViewLayout(mDecorView, mParams);
    }

    public void update(View anchor, int width, int height) {
        update(anchor, mAnchorXoff, mAnchorYoff, width, height);
    }

    public void update(View anchor, int xoff, int yoff, int width, int height) {
        mAnchor = anchor;
        mAnchorXoff = xoff;
        mAnchorYoff = yoff;
        update(0, 0, width, height, true);
    }

    public void dismiss() {
        if (!mShowing) return;
        mShowing = false;
        mWindowManager.removeView(mDecorView);
        if (mOnDismissListener != null) mOnDismissListener.onDismiss();
    }

    /** The popup's root: the background, Back, and dismissal by outside touches. */
    private final class PopupDecorView extends FrameLayout {
        PopupDecorView(Context context) {
            super(context);
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) dismiss();
                return true;
            }
            return super.dispatchKeyEvent(event);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent ev) {
            if (mTouchInterceptor != null && mTouchInterceptor.onTouch(this, ev)) return true;
            return super.dispatchTouchEvent(ev);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                    && (x < 0 || x >= getWidth() || y < 0 || y >= getHeight())) {
                dismiss();
                return true;
            }
            if (event.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
                dismiss();
                return true;
            }
            return super.onTouchEvent(event);
        }
    }
}
