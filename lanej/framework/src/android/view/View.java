package android.view;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * The base of the view tree: measure, layout and draw follow Android's
 * contract (MeasureSpec, onMeasure/onLayout/onDraw). Attributes resolve
 * through the theme and styles (obtainStyledAttributes). Input arrives from
 * ViewRootImpl: the mouse as a single finger (dispatchTouchEvent), the keyboard
 * to the focused view (dispatchKeyEvent), the scroll wheel as ACTION_SCROLL.
 * Layout direction is always left-to-right; start/end mean left/right.
 */
public class View implements Drawable.Callback, KeyEvent.Callback {
    public static final int NO_ID = -1;
    public static final int VISIBLE = 0x00000000;
    public static final int INVISIBLE = 0x00000004;
    public static final int GONE = 0x00000008;
    public static final int FOCUS_DOWN = 0x82;
    public static final int FOCUS_FORWARD = 0x02;
    public static final int TEXT_ALIGNMENT_GRAVITY = 1;
    public static final int LAYOUT_DIRECTION_LTR = 0;

    protected static final int[] EMPTY_STATE_SET = {};

    /**
     * @hide What a window shares with its views. AndroidX's WindowInsetsCompat reads
     * mVisibleInsets through reflection (ViewRootImpl.mAttachInfo); a Mac window has none.
     */
    static final class AttachInfo {
        final android.graphics.Rect mVisibleInsets = new android.graphics.Rect();
        final android.graphics.Rect mStableInsets = new android.graphics.Rect();
        final android.graphics.Rect mContentInsets = new android.graphics.Rect();
    }

    /** Packs a size and a mode into an int, exactly as Android does. */
    public static class MeasureSpec {
        private static final int MODE_SHIFT = 30;
        private static final int MODE_MASK = 0x3 << MODE_SHIFT;
        public static final int UNSPECIFIED = 0 << MODE_SHIFT;
        public static final int EXACTLY = 1 << MODE_SHIFT;
        public static final int AT_MOST = 2 << MODE_SHIFT;

        public static int makeMeasureSpec(int size, int mode) {
            return (size & ~MODE_MASK) | (mode & MODE_MASK);
        }

        public static int getMode(int measureSpec) { return measureSpec & MODE_MASK; }
        public static int getSize(int measureSpec) { return measureSpec & ~MODE_MASK; }

        public static String toString(int spec) {
            int mode = getMode(spec);
            return (mode == EXACTLY ? "EXACTLY " : mode == AT_MOST ? "AT_MOST " : "UNSPECIFIED ")
                    + getSize(spec);
        }
    }

    public interface OnClickListener { void onClick(View v); }
    public interface OnLongClickListener { boolean onLongClick(View v); }
    public interface OnTouchListener { boolean onTouch(View v, MotionEvent event); }
    public interface OnKeyListener { boolean onKey(View v, int keyCode, KeyEvent event); }
    public interface OnFocusChangeListener { void onFocusChange(View v, boolean hasFocus); }

    // Sorted by resource ID once; read through TypedArray's *Attr helpers.
    private static final int[] VIEW_ATTRS = sorted(Attrs.enabled, Attrs.id, Attrs.tag,
            Attrs.background, Attrs.padding, Attrs.paddingLeft, Attrs.paddingTop,
            Attrs.paddingRight, Attrs.paddingBottom, Attrs.paddingStart, Attrs.paddingEnd,
            Attrs.focusable, Attrs.focusableInTouchMode, Attrs.visibility, Attrs.clickable,
            Attrs.minWidth, Attrs.minHeight, Attrs.onClick, Attrs.alpha,
            Attrs.contentDescription, Attrs.elevation, Attrs.longClickable, Attrs.duplicateParentState);

    /** @hide A copy of ids sorted ascending, as obtainStyledAttributes wants. */
    public static int[] sorted(int... ids) {
        int[] copy = ids.clone();
        Arrays.sort(copy);
        return copy;
    }

    protected Context mContext;
    ViewParent mParent;
    private int mId = NO_ID;
    private Object mTag;
    private SparseArray<Object> mKeyedTags;
    private ViewGroup.LayoutParams mLayoutParams;
    private int mVisibility = VISIBLE;
    private Drawable mBackground;
    private CharSequence mContentDescription;

    protected int mLeft;
    protected int mTop;
    protected int mRight;
    protected int mBottom;
    protected int mPaddingLeft;
    protected int mPaddingTop;
    protected int mPaddingRight;
    protected int mPaddingBottom;
    // Padding the app set (XML or setPadding); -1 = take the background's.
    private final int[] mUserPadding = {-1, -1, -1, -1};
    protected int mScrollX;
    protected int mScrollY;
    private float mTranslationX;
    private float mTranslationY;
    private float mAlpha = 1f;
    private float mElevation;
    private int mMeasuredWidth;
    private int mMeasuredHeight;
    private int mMinWidth;
    private int mMinHeight;
    private boolean mLayoutRequested = true;

    private boolean mEnabled = true;
    private boolean mClickable;
    private boolean mLongClickable;
    private boolean mFocusable;
    private boolean mFocusableInTouchMode;
    private boolean mPressed;
    private boolean mSelected;
    private boolean mActivated;
    private boolean mAttached;
    private int[] mDrawableState;

    private OnClickListener mOnClickListener;
    private OnLongClickListener mOnLongClickListener;
    private OnTouchListener mOnTouchListener;
    private OnKeyListener mOnKeyListener;
    private OnFocusChangeListener mOnFocusChangeListener;

    public View(Context context) {
        mContext = context;
    }

    public View(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public View(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public View(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        this(context);
        TypedArray a = context.obtainStyledAttributes(attrs, VIEW_ATTRS, defStyleAttr, defStyleRes);
        mId = a.getResourceIdAttr(Attrs.id, NO_ID);
        mTag = a.getTextAttr(Attrs.tag);
        mEnabled = a.getBooleanAttr(Attrs.enabled, true);
        mClickable = a.getBooleanAttr(Attrs.clickable, false);
        mLongClickable = a.getBooleanAttr(Attrs.longClickable, mLongClickable);
        mDuplicateParentState = a.getBooleanAttr(Attrs.duplicateParentState, false);
        mFocusable = a.getBooleanAttr(Attrs.focusable, false);
        mFocusableInTouchMode = a.getBooleanAttr(Attrs.focusableInTouchMode, false);
        if (mFocusableInTouchMode) {
            mFocusable = true;
        }
        int vis = a.getIntAttr(Attrs.visibility, 0);
        mVisibility = vis == 1 ? INVISIBLE : vis == 2 ? GONE : VISIBLE;
        mMinWidth = a.getDimensionPixelSizeAttr(Attrs.minWidth, 0);
        mMinHeight = a.getDimensionPixelSizeAttr(Attrs.minHeight, 0);
        mAlpha = a.getFloatAttr(Attrs.alpha, 1f);
        mElevation = a.getDimensionAttr(Attrs.elevation, 0);
        mContentDescription = a.getTextAttr(Attrs.contentDescription);

        int all = a.getDimensionPixelSizeAttr(Attrs.padding, -1);
        int left = a.getDimensionPixelSizeAttr(Attrs.paddingStart,
                a.getDimensionPixelSizeAttr(Attrs.paddingLeft, all));
        int right = a.getDimensionPixelSizeAttr(Attrs.paddingEnd,
                a.getDimensionPixelSizeAttr(Attrs.paddingRight, all));
        mUserPadding[0] = left;
        mUserPadding[1] = a.getDimensionPixelSizeAttr(Attrs.paddingTop, all);
        mUserPadding[2] = right;
        mUserPadding[3] = a.getDimensionPixelSizeAttr(Attrs.paddingBottom, all);

        String onClick = a.getStringAttr(Attrs.onClick);
        if (onClick != null) {
            setOnClickListener(new DeclaredOnClickListener(this, onClick));
        }
        Drawable bg = a.getDrawableAttr(Attrs.background);
        a.recycle();
        setBackground(bg);
        resolvePadding();  // setBackground(null) on a new view returns early
    }

    // ---------------------------------------------------------------- basics

    public final Context getContext() { return mContext; }
    public Resources getResources() { return mContext.getResources(); }

    public int getId() { return mId; }
    public void setId(int id) { mId = id; }
    public Object getTag() { return mTag; }
    public void setTag(Object tag) { mTag = tag; }

    public Object getTag(int key) {
        return mKeyedTags == null ? null : mKeyedTags.get(key);
    }

    public void setTag(int key, Object tag) {
        if ((key >>> 24) < 2) {
            throw new IllegalArgumentException("The key must be an application-specific resource id.");
        }
        if (mKeyedTags == null) mKeyedTags = new SparseArray<>();
        mKeyedTags.put(key, tag);
    }

    public CharSequence getContentDescription() { return mContentDescription; }
    public void setContentDescription(CharSequence d) { mContentDescription = d; }

    public final ViewParent getParent() { return mParent; }

    public View getRootView() {
        View v = this;
        while (v.mParent instanceof View) {
            v = (View) v.mParent;
        }
        return v;
    }

    /** @hide The ViewRootImpl this view is attached under, or null. */
    public ViewRootImpl getViewRootImpl() {
        ViewParent p = mParent;
        while (p != null && !(p instanceof ViewRootImpl)) {
            p = p.getParent();
        }
        return (ViewRootImpl) p;
    }

    public ViewGroup.LayoutParams getLayoutParams() { return mLayoutParams; }

    public void setLayoutParams(ViewGroup.LayoutParams params) {
        if (params == null) {
            throw new NullPointerException("Layout parameters cannot be null");
        }
        mLayoutParams = params;
        resolveLayoutParams();
        requestLayout();
    }

    public int getVisibility() { return mVisibility; }

    public void setVisibility(int visibility) {
        if (mVisibility != visibility) {
            boolean layoutChange = (mVisibility == GONE) != (visibility == GONE);
            mVisibility = visibility;
            if (visibility != VISIBLE && isFocused()) {
                clearFocus();
            }
            if (layoutChange) {
                requestLayout();
            }
            invalidateParent();
        }
    }

    public boolean isShown() {
        View v = this;
        while (true) {
            if (v.mVisibility != VISIBLE) return false;
            if (!(v.mParent instanceof View)) return v.mParent != null;
            v = (View) v.mParent;
        }
    }

    public boolean isAttachedToWindow() { return mAttached; }

    /** The UI thread's handler while attached, else null (as on Android). */
    public Handler getHandler() { return mAttached ? handler() : null; }

    /** @hide Called by ViewGroup and ViewRootImpl when the tree joins or leaves a window. */
    void dispatchAttachedToWindow(boolean attached) {
        if (mAttached == attached || mDetaching) return;
        if (attached) {
            mAttached = true;
            refreshDrawableState();
            onAttachedToWindow();
            notifyAttachListeners(true);
        } else {
            // As on Android, the view still counts as attached (getHandler, isAttachedToWindow)
            // until its detach callbacks have run.
            mDetaching = true;
            try {
                onDetachedFromWindow();
                notifyAttachListeners(false);
            } finally {
                mDetaching = false;
                mAttached = false;
            }
        }
    }

    private boolean mDetaching;

    protected void onAttachedToWindow() {}
    protected void onDetachedFromWindow() {}

    public boolean isInEditMode() { return false; }
    private boolean mWillNotDraw;
    /** Recorded for callers that read it back; every view still draws (onDraw is cheap here). */
    public void setWillNotDraw(boolean willNotDraw) { mWillNotDraw = willNotDraw; }
    public boolean willNotDraw() { return mWillNotDraw; }
    /** Set by the app (the pointer does not hover views here); the drawable state is refreshed. */
    public void setHovered(boolean hovered) {
        if (mHovered == hovered) return;
        mHovered = hovered;
        refreshDrawableState();
        onHoverChanged(hovered);
    }
    public boolean isHovered() { return mHovered; }
    /** Recorded; a view's drawable state here is always its own. */
    public void onHoverChanged(boolean hovered) {}

    public void bringToFront() {
        if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).bringChildToFront(this);
    }

    public boolean getGlobalVisibleRect(Rect r, android.graphics.Point globalOffset) {
        boolean visible = getGlobalVisibleRect(r);
        if (globalOffset != null) {
            int[] loc = new int[2];
            getLocationInWindow(loc);
            globalOffset.set(loc[0] - getScrollX(), loc[1] - getScrollY());
        }
        return visible;
    }

    public java.util.ArrayList<View> getFocusables(int direction) {
        java.util.ArrayList<View> out = new java.util.ArrayList<>();
        addFocusables(out, direction);
        return out;
    }

    public int getVerticalFadingEdgeLength() { return 0; }
    public int getHorizontalFadingEdgeLength() { return 0; }
    // Scroll bar geometry: the view's own size unless a scrolling view says otherwise.
    protected int computeHorizontalScrollRange() { return getWidth(); }
    protected int computeHorizontalScrollOffset() { return getScrollX(); }
    protected int computeHorizontalScrollExtent() { return getWidth(); }
    protected int computeVerticalScrollRange() { return getHeight(); }
    protected int computeVerticalScrollOffset() { return getScrollY(); }
    protected int computeVerticalScrollExtent() { return getHeight(); }
    public void setKeepScreenOn(boolean keepScreenOn) {}
    public void setSaveEnabled(boolean enabled) { mSaveEnabled = enabled; }
    public void setHapticFeedbackEnabled(boolean enabled) {}
    public boolean performHapticFeedback(int feedbackConstant) { return false; }
    public void setSoundEffectsEnabled(boolean enabled) {}
    public void playSoundEffect(int soundConstant) {}
    public int getLayoutDirection() { return LAYOUT_DIRECTION_LTR; }
    public void setLayoutDirection(int layoutDirection) {}

    public float getAlpha() { return mAlpha; }
    public void setAlpha(float alpha) { mAlpha = alpha; invalidate(); }
    public float getElevation() { return mElevation; }
    public void setElevation(float elevation) {
        if (elevation == mElevation) return;
        invalidate();  // the old shadow
        mElevation = elevation;
        invalidate();
    }
    public float getTranslationX() { return mTranslationX; }
    public float getTranslationY() { return mTranslationY; }
    public void setTranslationX(float x) {
        if (x == mTranslationX) return;
        invalidate();  // where it was
        mTranslationX = x;
        invalidate();
    }
    public void setTranslationY(float y) {
        if (y == mTranslationY) return;
        invalidate();
        mTranslationY = y;
        invalidate();
    }
    public float getX() { return mLeft + mTranslationX; }
    public float getY() { return mTop + mTranslationY; }

    // ---------------------------------------------------------------- background and padding

    public Drawable getBackground() { return mBackground; }

    @Deprecated
    /** As on Android: setBackground forwards here and this does the work, so a subclass may
     *  override setBackground to call setBackgroundDrawable (MaterialButton does) without looping. */
    public void setBackground(Drawable background) {
        setBackgroundDrawable(background);
    }

    @Deprecated
    public void setBackgroundDrawable(Drawable background) {
        if (mBackground == background) return;
        if (mBackground != null) {
            mBackground.setCallback(null);
        }
        mBackground = background;
        if (background != null) {
            background.setCallback(this);
            if (background.isStateful()) {
                background.setState(getDrawableState());
            }
        }
        resolvePadding();
        requestLayout();
        invalidate();
    }

    public void setBackgroundColor(int color) {
        if (mBackground instanceof ColorDrawable) {
            ((ColorDrawable) mBackground).setColor(color);
            invalidate();
        } else {
            setBackground(new ColorDrawable(color));
        }
    }

    public void setBackgroundResource(int resid) {
        setBackground(resid == 0 ? null : mContext.getDrawable(resid));
    }

    private void resolvePadding() {
        Rect bg = new Rect();
        if (mBackground == null || !mBackground.getPadding(bg)) {
            bg.set(0, 0, 0, 0);
        }
        mPaddingLeft = mUserPadding[0] >= 0 ? mUserPadding[0] : bg.left;
        mPaddingTop = mUserPadding[1] >= 0 ? mUserPadding[1] : bg.top;
        mPaddingRight = mUserPadding[2] >= 0 ? mUserPadding[2] : bg.right;
        mPaddingBottom = mUserPadding[3] >= 0 ? mUserPadding[3] : bg.bottom;
    }

    public void setPadding(int left, int top, int right, int bottom) {
        mUserPadding[0] = left;
        mUserPadding[1] = top;
        mUserPadding[2] = right;
        mUserPadding[3] = bottom;
        resolvePadding();
        requestLayout();
        invalidate();
    }

    public void setPaddingRelative(int start, int top, int end, int bottom) {
        setPadding(start, top, end, bottom);
    }

    public int getPaddingLeft() { return mPaddingLeft; }
    public int getPaddingTop() { return mPaddingTop; }
    public int getPaddingRight() { return mPaddingRight; }
    public int getPaddingBottom() { return mPaddingBottom; }
    public int getPaddingStart() { return mPaddingLeft; }
    public int getPaddingEnd() { return mPaddingRight; }

    public void setMinimumWidth(int minWidth) { mMinWidth = minWidth; requestLayout(); }
    public void setMinimumHeight(int minHeight) { mMinHeight = minHeight; requestLayout(); }
    public int getMinimumWidth() { return mMinWidth; }
    public int getMinimumHeight() { return mMinHeight; }

    protected int getSuggestedMinimumWidth() {
        return mBackground == null ? mMinWidth : Math.max(mMinWidth, mBackground.getMinimumWidth());
    }

    protected int getSuggestedMinimumHeight() {
        return mBackground == null ? mMinHeight : Math.max(mMinHeight, mBackground.getMinimumHeight());
    }

    // ---------------------------------------------------------------- geometry

    public final int getLeft() { return mLeft; }
    public final int getTop() { return mTop; }
    public final int getRight() { return mRight; }
    public final int getBottom() { return mBottom; }
    public final int getWidth() { return mRight - mLeft; }
    public final int getHeight() { return mBottom - mTop; }
    public final int getMeasuredWidth() { return mMeasuredWidth; }
    public final int getMeasuredHeight() { return mMeasuredHeight; }
    public final int getScrollX() { return mScrollX; }
    public final int getScrollY() { return mScrollY; }

    public void scrollTo(int x, int y) {
        if (mScrollX != x || mScrollY != y) {
            int oldX = mScrollX;
            int oldY = mScrollY;
            mScrollX = x;
            mScrollY = y;
            onScrollChanged(x, y, oldX, oldY);
            notifyScrollChange(x, y, oldX, oldY);
            invalidate();
        }
    }

    public void scrollBy(int x, int y) {
        scrollTo(mScrollX + x, mScrollY + y);
    }

    protected void onScrollChanged(int l, int t, int oldl, int oldt) {}

    public void getDrawingRect(Rect outRect) {
        outRect.set(mScrollX, mScrollY, mScrollX + getWidth(), mScrollY + getHeight());
    }

    public void getHitRect(Rect outRect) {
        outRect.set(mLeft, mTop, mRight, mBottom);
    }

    /** Top-left of this view in window pixels. */
    public void getLocationInWindow(int[] outLocation) {
        float x = 0;
        float y = 0;
        View v = this;
        while (true) {
            x += v.mLeft + v.mTranslationX;
            y += v.mTop + v.mTranslationY;
            if (!(v.mParent instanceof View)) break;
            v = (View) v.mParent;
            x -= v.mScrollX;
            y -= v.mScrollY;
        }
        outLocation[0] = Math.round(x);
        outLocation[1] = Math.round(y);
    }

    public void getLocationOnScreen(int[] outLocation) {
        getLocationInWindow(outLocation);
    }

    /** Pixels per AXIS_VSCROLL unit; the launcher reports wheel deltas in these units. */
    /** Pixels per unit of a horizontal wheel or trackpad scroll, as the vertical factor. */
    protected float getHorizontalScrollFactor() { return getVerticalScrollFactor(); }

    protected float getVerticalScrollFactor() {
        return 48 * getResources().getDisplayMetrics().density;
    }

    // ---------------------------------------------------------------- measure

    private boolean mLayoutParamsResolved;

    /** Lets the params resolve start/end against this view's direction (ConstraintLayout depends on it). */
    public void resolveLayoutParams() {
        if (mLayoutParams != null) mLayoutParams.resolveLayoutDirection(getLayoutDirection());
        mLayoutParamsResolved = true;
    }

    public final void measure(int widthMeasureSpec, int heightMeasureSpec) {
        if (!mLayoutParamsResolved) resolveLayoutParams();
        onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                getDefaultSize(getSuggestedMinimumHeight(), heightMeasureSpec));
    }

    protected final void setMeasuredDimension(int measuredWidth, int measuredHeight) {
        mMeasuredWidth = measuredWidth;
        mMeasuredHeight = measuredHeight;
    }

    public static int getDefaultSize(int size, int measureSpec) {
        int specMode = MeasureSpec.getMode(measureSpec);
        int specSize = MeasureSpec.getSize(measureSpec);
        switch (specMode) {
            case MeasureSpec.AT_MOST:
            case MeasureSpec.EXACTLY:
                return specSize;
            case MeasureSpec.UNSPECIFIED:
            default:
                return size;
        }
    }

    /** Android's resolveSize: the desired size, constrained by the spec. */
    public static int resolveSize(int size, int measureSpec) {
        int specMode = MeasureSpec.getMode(measureSpec);
        int specSize = MeasureSpec.getSize(measureSpec);
        switch (specMode) {
            case MeasureSpec.AT_MOST:
                return Math.min(size, specSize);
            case MeasureSpec.EXACTLY:
                return specSize;
            case MeasureSpec.UNSPECIFIED:
            default:
                return size;
        }
    }

    public static int resolveSizeAndState(int size, int measureSpec, int childMeasuredState) {
        return resolveSize(size, measureSpec);
    }

    // ---------------------------------------------------------------- layout

    public void layout(int l, int t, int r, int b) {
        int oldL = mLeft, oldT = mTop, oldR = mRight, oldB = mBottom;
        boolean changed = setFrame(l, t, r, b);
        mLayoutRequested = false;
        onLayout(changed, l, t, r, b);
        if (changed) notifyLayoutChange(l, t, r, b, oldL, oldT, oldR, oldB);
    }

    /** Sets this view's position in its parent; true when it moved or resized (Android's setFrame). */
    protected boolean setFrame(int l, int t, int r, int b) {
        boolean changed = mLeft != l || mTop != t || mRight != r || mBottom != b;
        if (!changed) return false;
        damage(0, 0, getWidth(), getHeight());  // where it was
        int oldW = getWidth();
        int oldH = getHeight();
        mLeft = l;
        mTop = t;
        mRight = r;
        mBottom = b;
        if (mBackground != null) mBackground.setBounds(0, 0, r - l, b - t);
        damage(0, 0, r - l, b - t);  // where it is now
        if (oldW != r - l || oldH != b - t) onSizeChanged(r - l, b - t, oldW, oldH);
        return true;
    }

    protected void onSizeChanged(int w, int h, int oldw, int oldh) {}

    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {}

    public void requestLayout() {
        mLayoutRequested = true;
        // As on Android: a parent already waiting for layout will lay this out too. A request
        // made while measuring (a Spinner refreshing its selected view) stops there rather than
        // asking for another frame, which would measure, and so ask, again.
        if (mParent != null && !mParent.isLayoutRequested()) {
            mParent.requestLayout();
        }
    }

    public void forceLayout() { mLayoutRequested = true; }
    public boolean isLayoutRequested() { return mLayoutRequested; }

    /** Marks this whole view (and its elevation shadow) for redraw. */
    public void invalidate() {
        damage(0, 0, mRight - mLeft, mBottom - mTop);
    }

    /** As on Android, the rect is in this view's scrolled (content) coordinates. */
    public void invalidate(Rect dirty) {
        invalidate(dirty.left, dirty.top, dirty.right, dirty.bottom);
    }

    public void invalidate(int l, int t, int r, int b) {
        damage(l - mScrollX, t - mScrollY, r - mScrollX, b - mScrollY);
    }

    public void postInvalidate() { post(this::invalidate); }

    /**
     * Reports a rect of this view (its own coordinates, before its scroll) as needing
     * redraw, carried up the tree into window pixels for ViewRootImpl, which redraws only
     * what was reported. At each step: the view's elevation shadow widens the rect (it
     * reaches 4 x z beyond the outline, see Canvas.drawShadow); a scale or rotation widens
     * it to the parent's whole area; the view's position and translation move it into the
     * parent, less the parent's scroll; and the parent's bounds clip it, as drawing does.
     */
    final void damage(float l, float t, float r, float b) {
        View v = this;
        while (r > l && b > t) {
            float z = v.getZ();
            if (z > 0) {
                float reach = (float) Math.ceil(4 * z) + 1;
                l -= reach;
                t -= reach;
                r += reach;
                b += reach;
            }
            ViewParent p = v.mParent;
            if (p instanceof ViewRootImpl) {
                ViewRootImpl root = (ViewRootImpl) p;
                if (v.hasTransform()) {
                    root.damageAll();
                } else {
                    float dx = v.mLeft + v.mTranslationX;
                    float dy = v.mTop + v.mTranslationY;
                    root.damage(l + dx, t + dy, r + dx, b + dy);
                }
                return;
            }
            if (!(p instanceof View)) return;  // not attached: nothing of it is on screen
            View parent = (View) p;
            if (v.hasTransform()) {
                l = 0;
                t = 0;
                r = parent.getWidth();
                b = parent.getHeight();
            } else {
                float dx = v.mLeft + v.mTranslationX - parent.mScrollX;
                float dy = v.mTop + v.mTranslationY - parent.mScrollY;
                l = Math.max(0, l + dx);
                t = Math.max(0, t + dy);
                r = Math.min(parent.getWidth(), r + dx);
                b = Math.min(parent.getHeight(), b + dy);
            }
            v = parent;
        }
    }

    private void invalidateParent() {
        if (mParent instanceof View) {
            ((View) mParent).invalidate();
        } else {
            invalidate();
        }
    }

    // ---------------------------------------------------------------- draw

    public void draw(Canvas canvas) {
        if (mBackground != null) {
            mBackground.draw(canvas);
        }
        if (mScrollX != 0 || mScrollY != 0) {
            canvas.save();
            canvas.translate(-mScrollX, -mScrollY);
            onDraw(canvas);
            dispatchDraw(canvas);
            canvas.restore();
        } else {
            onDraw(canvas);
            dispatchDraw(canvas);
        }
        drawForeground(canvas);
        if (mOverlay != null) mOverlay.draw(canvas);
    }

    protected void onDraw(Canvas canvas) {}

    /** Called by LayoutInflater once this view and its children are inflated. */
    protected void onFinishInflate() {}

    protected void dispatchDraw(Canvas canvas) {}

    @Override
    /**
     * The whole view, damaged directly: not through invalidate(), which views such as
     * Material's progress indicator override to invalidate their drawable again (Android
     * goes through invalidate(Rect) here for the same reason).
     */
    public void invalidateDrawable(Drawable who) {
        damage(0, 0, mRight - mLeft, mBottom - mTop);
    }

    @Override
    public void scheduleDrawable(Drawable who, Runnable what, long when) {
        Handler h = handler();
        if (h != null) h.postAtTime(what, who, when);
    }

    @Override
    public void unscheduleDrawable(Drawable who, Runnable what) {
        Handler h = handler();
        if (h != null) h.removeCallbacks(what, who);
    }

    /** Drops everything who scheduled (its runnables run on the main Handler). */
    public void unscheduleDrawable(Drawable who) {
        Handler h = handler();
        if (h != null && who != null) h.removeCallbacksAndMessages(who);
    }

    protected boolean verifyDrawable(Drawable who) {
        return who == mBackground;
    }

    // ---------------------------------------------------------------- state

    public void setEnabled(boolean enabled) {
        if (mEnabled != enabled) {
            mEnabled = enabled;
            if (!enabled) {
                setPressed(false);
            }
            refreshDrawableState();
            invalidate();
        }
    }

    public boolean isEnabled() { return mEnabled; }

    public void setClickable(boolean clickable) { mClickable = clickable; }
    public boolean isClickable() { return mClickable; }
    public void setLongClickable(boolean longClickable) { mLongClickable = longClickable; }
    public boolean isLongClickable() { return mLongClickable; }

    public void setFocusable(boolean focusable) {
        mFocusable = focusable;
        if (!focusable) {
            mFocusableInTouchMode = false;
            if (isFocused()) clearFocus();
        }
    }

    public void setFocusableInTouchMode(boolean focusable) {
        mFocusableInTouchMode = focusable;
        if (focusable) mFocusable = true;
    }

    public final boolean isFocusable() { return mFocusable; }
    public final boolean isFocusableInTouchMode() { return mFocusableInTouchMode; }

    public void setPressed(boolean pressed) {
        if (mPressed != pressed) {
            mPressed = pressed;
            refreshDrawableState();
            dispatchSetPressed(pressed);
        }
    }

    protected void dispatchSetPressed(boolean pressed) {}

    public boolean isPressed() { return mPressed; }

    public void setSelected(boolean selected) {
        if (mSelected != selected) {
            mSelected = selected;
            refreshDrawableState();
            invalidate();
        }
    }

    public boolean isSelected() { return mSelected; }

    public void setActivated(boolean activated) {
        if (mActivated != activated) {
            mActivated = activated;
            refreshDrawableState();
            invalidate();
        }
    }

    public boolean isActivated() { return mActivated; }

    public final int[] getDrawableState() {
        if (mDrawableState == null) {
            mDrawableState = onCreateDrawableState(0);
        }
        return mDrawableState;
    }

    private boolean mDuplicateParentState;

    /** The view takes its drawable state (pressed, focused, ...) from its parent. */
    public void setDuplicateParentStateEnabled(boolean enabled) {
        if (mDuplicateParentState != enabled) {
            mDuplicateParentState = enabled;
            refreshDrawableState();
        }
    }

    public boolean isDuplicateParentStateEnabled() { return mDuplicateParentState; }

    protected int[] onCreateDrawableState(int extraSpace) {
        if (mDuplicateParentState && mParent instanceof View) {
            return ((View) mParent).onCreateDrawableState(extraSpace);
        }
        int[] s = new int[7 + extraSpace];
        int n = 0;
        s[n++] = Attrs.state_window_focused;
        if (mEnabled) s[n++] = Attrs.state_enabled;
        if (mPressed) s[n++] = Attrs.state_pressed;
        if (isFocused()) s[n++] = Attrs.state_focused;
        if (mSelected) s[n++] = Attrs.state_selected;
        if (mActivated) s[n++] = Attrs.state_activated;
        return Arrays.copyOf(s, n + extraSpace);
    }

    /** Android's mergeDrawableStates: appends additionalState into the extra space. */
    protected static int[] mergeDrawableStates(int[] baseState, int[] additionalState) {
        int i = baseState.length - 1;
        while (i >= 0 && baseState[i] == 0) {
            i--;
        }
        System.arraycopy(additionalState, 0, baseState, i + 1, additionalState.length);
        return baseState;
    }

    public void refreshDrawableState() {
        mDrawableState = null;
        drawableStateChanged();
        if (mParent instanceof ViewGroup) {
            ((ViewGroup) mParent).childDrawableStateChanged(this);
        }
    }

    protected void drawableStateChanged() {
        if (mBackground != null && mBackground.isStateful()
                && mBackground.setState(getDrawableState())) {
            invalidate();
        }
    }

    public void jumpDrawablesToCurrentState() {}

    // ---------------------------------------------------------------- listeners

    public void setOnClickListener(OnClickListener l) {
        if (!mClickable) mClickable = true;
        mOnClickListener = l;
    }

    public boolean hasOnClickListeners() { return mOnClickListener != null; }

    public void setOnLongClickListener(OnLongClickListener l) {
        if (!mLongClickable) mLongClickable = true;
        mOnLongClickListener = l;
    }

    public void setOnTouchListener(OnTouchListener l) { mOnTouchListener = l; }
    public void setOnKeyListener(OnKeyListener l) { mOnKeyListener = l; }
    public void setOnFocusChangeListener(OnFocusChangeListener l) { mOnFocusChangeListener = l; }
    public OnFocusChangeListener getOnFocusChangeListener() { return mOnFocusChangeListener; }

    public boolean performClick() {
        if (mOnClickListener != null) {
            playSoundEffect(0);
            mOnClickListener.onClick(this);
            return true;
        }
        return false;
    }

    public boolean callOnClick() {
        if (mOnClickListener != null) {
            mOnClickListener.onClick(this);
            return true;
        }
        return false;
    }

    /** The long-click listener, else the context menu (as Android does). */
    public boolean performLongClick() {
        if (mOnLongClickListener != null && mOnLongClickListener.onLongClick(this)) return true;
        return showContextMenu();
    }

    public boolean performLongClick(float x, float y) { return performLongClick(); }

    /** Resolves android:onClick="name" to a public name(View) method on the context. */
    private static final class DeclaredOnClickListener implements OnClickListener {
        private final View host;
        private final String methodName;
        private Method method;
        private Context target;

        DeclaredOnClickListener(View host, String methodName) {
            this.host = host;
            this.methodName = methodName;
        }

        @Override
        public void onClick(View v) {
            if (method == null) {
                resolve();
            }
            try {
                method.invoke(target, v);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Could not execute non-public method for android:onClick", e);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof RuntimeException) throw (RuntimeException) cause;
                if (cause instanceof Error) throw (Error) cause;
                throw new IllegalStateException("Could not execute method for android:onClick", cause);
            }
        }

        private void resolve() {
            Context c = host.getContext();
            while (c != null) {
                try {
                    if (!c.isRestricted()) {
                        method = c.getClass().getMethod(methodName, View.class);
                        target = c;
                        return;
                    }
                } catch (NoSuchMethodException e) {
                    // Try the base context.
                }
                c = c instanceof ContextWrapper ? ((ContextWrapper) c).getBaseContext() : null;
            }
            int id = host.getId();
            String idText = id == NO_ID ? "" : " with id '"
                    + host.getResources().getResourceEntryName(id) + "'";
            throw new IllegalStateException("Could not find method " + methodName
                    + "(View) in a parent or ancestor Context for android:onClick attribute defined on view "
                    + host.getClass() + idText);
        }
    }

    // ---------------------------------------------------------------- touch

    /** Delivers a pointer event (coordinates already in this view's space). */
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (mOnTouchListener != null && mEnabled && mOnTouchListener.onTouch(this, event)) {
            return true;
        }
        return onTouchEvent(event);
    }

    public boolean onTouchEvent(MotionEvent event) {
        boolean clickable = mClickable || mLongClickable;
        if (!mEnabled) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP && mPressed) {
                setPressed(false);
            }
            return clickable;
        }
        if (!clickable) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                setPressed(true);
                mHasPerformedLongPress = false;
                if (mLongClickable) {
                    postLongPress(() -> {
                        mPendingLongPress = null;
                        if (mPressed && performLongClick()) {
                            mHasPerformedLongPress = true;
                            setPressed(false);
                        }
                    });
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (!pointInView(event.getX(), event.getY(), touchSlop())) {
                    cancelLongPress();
                    setPressed(false);
                }
                break;
            case MotionEvent.ACTION_UP:
                cancelLongPress();
                if (mPressed && !mHasPerformedLongPress) {
                    boolean focusTaken = false;
                    if (mFocusable && mFocusableInTouchMode && !isFocused()) {
                        focusTaken = requestFocus();
                    }
                    setPressed(false);
                    if (!focusTaken) {
                        performClick();
                    }
                }
                setPressed(false);
                break;
            case MotionEvent.ACTION_CANCEL:
                cancelLongPress();
                setPressed(false);
                break;
            default:
                break;
        }
        return true;
    }

    /** @hide */
    public boolean pointInView(float x, float y, float slop) {
        return x >= -slop && y >= -slop && x < getWidth() + slop && y < getHeight() + slop;
    }

    /** @hide Android's touch slop (8 dp). */
    float touchSlop() {
        return 8 * getResources().getDisplayMetrics().density;
    }

    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (mGenericMotionListener != null && isEnabled()
                && mGenericMotionListener.onGenericMotion(this, event)) {
            return true;
        }
        return onGenericMotionEvent(event);
    }

    public boolean onGenericMotionEvent(MotionEvent event) {
        return false;
    }

    // ---------------------------------------------------------------- keys and focus

    public boolean dispatchKeyEvent(KeyEvent event) {
        if (mOnKeyListener != null && mEnabled
                && mOnKeyListener.onKey(this, event.getKeyCode(), event)) {
            return true;
        }
        return event.dispatch(this);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (isConfirmKey(keyCode) && mEnabled && (mClickable || mLongClickable)) {
            setPressed(true);
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (isConfirmKey(keyCode) && mEnabled && (mClickable || mLongClickable) && mPressed) {
            setPressed(false);
            return performClick();
        }
        return false;
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) { return false; }

    @Override
    public boolean onKeyMultiple(int keyCode, int count, KeyEvent event) { return false; }

    private static boolean isConfirmKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_SPACE
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || keyCode == 23;  // DPAD_CENTER
    }

    public boolean onCheckIsTextEditor() { return false; }

    public boolean dispatchKeyShortcutEvent(KeyEvent event) { return onKeyShortcut(event.getKeyCode(), event); }
    public boolean onKeyShortcut(int keyCode, KeyEvent event) { return false; }
    public boolean onKeyPreIme(int keyCode, KeyEvent event) { return false; }
    public boolean dispatchKeyEventPreIme(KeyEvent event) { return onKeyPreIme(event.getKeyCode(), event); }

    /** Offset of the text baseline from the top, or -1 when the view has none. */
    public int getBaseline() { return -1; }

    /** A token for the window this view is in (InputMethodManager takes it), or null. */
    public android.os.IBinder getWindowToken() { ViewRootImpl r = getViewRootImpl(); return r == null ? null : r.token; }

    public android.os.IBinder getApplicationWindowToken() { return getWindowToken(); }

    public boolean isFocused() {
        ViewRootImpl root = getViewRootImpl();
        return root != null && root.getFocusedView() == this;
    }

    public boolean hasFocus() {
        ViewRootImpl root = getViewRootImpl();
        View f = root == null ? null : root.getFocusedView();
        while (f != null) {
            if (f == this) return true;
            f = f.mParent instanceof View ? (View) f.mParent : null;
        }
        return false;
    }

    public View findFocus() {
        return isFocused() ? this : null;
    }

    public final boolean requestFocus() {
        return requestFocus(FOCUS_DOWN);
    }

    public final boolean requestFocus(int direction) {
        return requestFocus(direction, null);
    }

    public boolean requestFocus(int direction, Rect previouslyFocusedRect) {
        if (!mFocusable || !mEnabled || !isShown()) {
            return false;
        }
        ViewRootImpl root = getViewRootImpl();
        if (root == null) {
            return false;
        }
        root.setFocusedView(this);
        return true;
    }

    public void clearFocus() {
        ViewRootImpl root = getViewRootImpl();
        if (root != null && root.getFocusedView() == this) {
            root.setFocusedView(null);
        }
    }

    /** @hide Called by ViewRootImpl when focus moves to or from this view. */
    void dispatchFocusChanged(boolean gainFocus) {
        refreshDrawableState();
        onFocusChanged(gainFocus, FOCUS_DOWN, null);
        if (mOnFocusChangeListener != null) {
            mOnFocusChangeListener.onFocusChange(this, gainFocus);
        }
        invalidate();
    }

    protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) {}

    // ---------------------------------------------------------------- threads

    private static Handler sMainHandler;

    /** One Handler for every view, so removeCallbacks finds what post queued. */
    private static Handler handler() {
        if (sMainHandler == null) {
            sMainHandler = new Handler(Looper.getMainLooper());
        }
        return sMainHandler;
    }

    public boolean post(Runnable action) {
        return handler().post(action);
    }

    public boolean postDelayed(Runnable action, long delayMillis) {
        return handler().postDelayed(action, delayMillis);
    }

    public boolean removeCallbacks(Runnable action) {
        handler().removeCallbacks(action);
        return true;
    }

    // ---------------------------------------------------------------- AndroidX-facing API

    public static final int MEASURED_SIZE_MASK = 0x00ffffff;
    public static final int MEASURED_STATE_MASK = 0xff000000;
    public static final int MEASURED_HEIGHT_STATE_SHIFT = 16;
    public static final int MEASURED_STATE_TOO_SMALL = 0x01000000;
    public static final int LAYER_TYPE_NONE = 0;
    public static final int LAYER_TYPE_SOFTWARE = 1;
    public static final int LAYER_TYPE_HARDWARE = 2;
    public static final int IMPORTANT_FOR_ACCESSIBILITY_AUTO = 0;
    public static final int IMPORTANT_FOR_ACCESSIBILITY_YES = 1;
    public static final int IMPORTANT_FOR_ACCESSIBILITY_NO = 2;
    public static final int IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS = 4;
    public static final int IMPORTANT_FOR_AUTOFILL_AUTO = 0;
    public static final int IMPORTANT_FOR_AUTOFILL_NO = 2;
    public static final int ACCESSIBILITY_LIVE_REGION_NONE = 0;
    public static final int SYSTEM_UI_FLAG_VISIBLE = 0;
    public static final int SYSTEM_UI_FLAG_LOW_PROFILE = 0x00000001;
    public static final int SYSTEM_UI_FLAG_HIDE_NAVIGATION = 0x00000002;
    public static final int SYSTEM_UI_FLAG_FULLSCREEN = 0x00000004;
    public static final int SYSTEM_UI_FLAG_LAYOUT_STABLE = 0x00000100;
    public static final int SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION = 0x00000200;
    public static final int SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN = 0x00000400;
    public static final int SYSTEM_UI_FLAG_IMMERSIVE = 0x00000800;
    public static final int SYSTEM_UI_FLAG_IMMERSIVE_STICKY = 0x00001000;
    public static final int SYSTEM_UI_FLAG_LIGHT_STATUS_BAR = 0x00002000;
    public static final int SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR = 0x00000010;
    public static final int SCROLL_AXIS_NONE = 0;
    public static final int SCROLL_AXIS_HORIZONTAL = 1;
    public static final int SCROLL_AXIS_VERTICAL = 2;
    public static final int OVER_SCROLL_ALWAYS = 0;
    public static final int OVER_SCROLL_IF_CONTENT_SCROLLS = 1;
    public static final int OVER_SCROLL_NEVER = 2;
    public static final int SCROLLBARS_INSIDE_OVERLAY = 0;
    public static final int SCROLLBARS_OUTSIDE_OVERLAY = 0x02000000;
    public static final int TEXT_DIRECTION_LOCALE = 5;
    public static final int TEXT_ALIGNMENT_INHERIT = 0;
    public static final int TEXT_ALIGNMENT_VIEW_START = 5;
    public static final int LAYOUT_DIRECTION_RTL = 1;
    public static final int LAYOUT_DIRECTION_INHERIT = 2;
    public static final int LAYOUT_DIRECTION_LOCALE = 3;
    public static final int FIND_VIEWS_WITH_TEXT = 1;
    public static final int FOCUS_BACKWARD = 0x01;
    public static final int FOCUS_LEFT = 0x11;
    public static final int FOCUS_UP = 0x21;
    public static final int FOCUS_RIGHT = 0x42;
    public static final int AUTOFILL_TYPE_NONE = 0;
    public static final int DRAWING_CACHE_QUALITY_AUTO = 0;
    public static final int NOT_FOCUSABLE = 0;
    public static final int FOCUSABLE = 1;
    public static final int FOCUSABLE_AUTO = 16;
    public static final int[] PRESSED_STATE_SET = {Attrs.state_pressed};
    public static final int[] ENABLED_STATE_SET = {Attrs.state_enabled};
    public static final int[] FOCUSED_STATE_SET = {Attrs.state_focused};
    public static final int[] SELECTED_STATE_SET = {Attrs.state_selected};

    /** Supplies insets to a view instead of its onApplyWindowInsets. */
    public interface OnApplyWindowInsetsListener {
        WindowInsets onApplyWindowInsets(View v, WindowInsets insets);
    }

    /** Told when the system UI visibility changes. */
    public interface OnSystemUiVisibilityChangeListener {
        void onSystemUiVisibilityChange(int visibility);
    }

    /** Told when this view is attached to or detached from a window. */
    public interface OnAttachStateChangeListener {
        void onViewAttachedToWindow(View v);
        void onViewDetachedFromWindow(View v);
    }

    /** Told when this view's bounds change in a layout pass. */
    public interface OnLayoutChangeListener {
        void onLayoutChange(View v, int left, int top, int right, int bottom, int oldLeft, int oldTop,
                int oldRight, int oldBottom);
    }

    /** Told when a scroll changes. */
    public interface OnScrollChangeListener {
        void onScrollChange(View v, int scrollX, int scrollY, int oldScrollX, int oldScrollY);
    }

    /** Told of generic motion events (scroll wheel, joystick) before onGenericMotionEvent. */
    public interface OnGenericMotionListener {
        boolean onGenericMotion(View v, MotionEvent event);
    }

    /** Told when a long press asks for a context menu. */
    public interface OnCreateContextMenuListener {
        void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo);
    }

    /** A Parcelable a View saves in onSaveInstanceState. */
    public static class BaseSavedState extends AbsSavedState {
        public static final android.os.Parcelable.Creator<BaseSavedState> CREATOR =
                new android.os.Parcelable.Creator<BaseSavedState>() {
                    @Override public BaseSavedState createFromParcel(android.os.Parcel in) { return new BaseSavedState(in); }
                    @Override public BaseSavedState[] newArray(int size) { return new BaseSavedState[size]; }
                };

        public BaseSavedState(android.os.Parcel source) { super(source); }
        public BaseSavedState(android.os.Parcel source, ClassLoader loader) { super(source, loader); }
        public BaseSavedState(android.os.Parcelable superState) { super(superState); }
    }

    private static final java.util.concurrent.atomic.AtomicInteger sNextGeneratedId =
            new java.util.concurrent.atomic.AtomicInteger(1);
    private final java.util.List<OnAttachStateChangeListener> mAttachListeners = new java.util.ArrayList<>();
    private final java.util.List<OnLayoutChangeListener> mLayoutChangeListeners = new java.util.ArrayList<>();
    private OnApplyWindowInsetsListener mInsetsListener;
    private OnScrollChangeListener mScrollChangeListener;
    private OnCreateContextMenuListener mContextMenuListener;
    private OnGenericMotionListener mGenericMotionListener;
    private boolean mHovered;
    private ViewTreeObserver mFloatingTreeObserver;
    private boolean mFitsSystemWindows;
    private int mSystemUiVisibility;
    private int mImportantForAccessibility;
    private int mLayerType;
    private float mScaleX = 1f;
    private float mScaleY = 1f;
    private float mRotation;
    private float mPivotX = Float.NaN;
    private float mPivotY = Float.NaN;
    private float mTranslationZ;
    private boolean mNestedScrollingEnabled;
    private boolean mSaveEnabled = true;
    private boolean mHasTransientState;
    private CharSequence mTooltipText;
    private Drawable mForeground;
    private AccessibilityDelegate mAccessibilityDelegate;
    private int mOverScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS;
    private int mLabelFor = NO_ID;
    private ViewPropertyAnimator mAnimator;

    public static int generateViewId() {
        while (true) {
            int result = sNextGeneratedId.get();
            int next = result + 1 > 0x00FFFFFF ? 1 : result + 1;
            if (sNextGeneratedId.compareAndSet(result, next)) return result;
        }
    }

    public KeyEvent.DispatcherState getKeyDispatcherState() { return new KeyEvent.DispatcherState(); }
    public final void cancelPendingInputEvents() {}
    // ---------------------------------------------------------------- long press and context menus

    private Runnable mPendingLongPress;
    private boolean mHasPerformedLongPress;
    private static View sLongPressOwner;  // the view whose long press is pending (a right-click fires it now)

    /**
     * @hide Runs r after the long-press timeout unless cancelled first (moving off, lifting,
     * cancel). AbsListView uses it for item long presses.
     */
    protected final void postLongPress(Runnable r) {
        cancelLongPress();
        mPendingLongPress = r;
        sLongPressOwner = this;
        postDelayed(r, ViewConfiguration.getLongPressTimeout());
    }

    public void cancelLongPress() {
        if (mPendingLongPress != null) {
            removeCallbacks(mPendingLongPress);
            mPendingLongPress = null;
        }
        if (sLongPressOwner == this) sLongPressOwner = null;
    }

    /**
     * @hide A right-click: the long press the button-down scheduled happens now, as holding
     * would make it happen. False when the press scheduled none.
     */
    public static boolean firePendingLongPress() {
        View v = sLongPressOwner;
        if (v == null || v.mPendingLongPress == null) return false;
        Runnable r = v.mPendingLongPress;
        v.cancelLongPress();
        r.run();
        return true;
    }

    /** @hide Whether the current press already ended in a long press (then lifting does not click). */
    protected final boolean hasPerformedLongPress() { return mHasPerformedLongPress; }
    protected final void setHasPerformedLongPress(boolean performed) { mHasPerformedLongPress = performed; }

    protected ContextMenu.ContextMenuInfo getContextMenuInfo() { return null; }
    protected void onCreateContextMenu(ContextMenu menu) {}

    /**
     * Fills a context menu: this view's own items, its listener's (an Activity that called
     * registerForContextMenu), then each parent's, each with that view's ContextMenuInfo.
     */
    public void createContextMenu(ContextMenu menu) {
        ContextMenu.ContextMenuInfo info = getContextMenuInfo();
        if (menu instanceof com.android.internal.view.menu.ContextMenuBuilder) {
            ((com.android.internal.view.menu.ContextMenuBuilder) menu).setMenuInfo(info);
        }
        onCreateContextMenu(menu);
        if (mContextMenuListener != null) mContextMenuListener.onCreateContextMenu(menu, this, info);
        if (mParent != null) mParent.createContextMenu(menu);
    }

    /** Builds this view's context menu and shows it as a dialog; false when it has no items. */
    public boolean showContextMenu() {
        com.android.internal.view.menu.ContextMenuBuilder menu =
                new com.android.internal.view.menu.ContextMenuBuilder(getContext());
        createContextMenu(menu);
        if (!menu.hasVisibleItems()) return false;
        final android.app.Activity activity = findActivity(getContext());
        menu.setCallback((m, item) -> activity != null
                && activity.onMenuItemSelected(Window.FEATURE_CONTEXT_MENU, item));
        com.android.internal.view.menu.MenuPopupHelper helper =
                new com.android.internal.view.menu.MenuPopupHelper(getContext(), menu, this);
        if (activity != null) helper.setOnDismissListener(() -> activity.onContextMenuClosed(menu));
        helper.showAsDialog(menu.getHeaderTitle());
        return true;
    }

    public boolean showContextMenu(float x, float y) { return showContextMenu(); }

    /** @hide The Activity a context leads to through its wrappers, or null. */
    public static android.app.Activity findActivity(Context context) {
        for (int i = 0; context != null && i < 16; i++) {
            if (context instanceof android.app.Activity) return (android.app.Activity) context;
            if (!(context instanceof android.content.ContextWrapper)) break;
            context = ((android.content.ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    public void setOnApplyWindowInsetsListener(OnApplyWindowInsetsListener listener) { mInsetsListener = listener; }

    public WindowInsets onApplyWindowInsets(WindowInsets insets) { return insets; }

    public WindowInsets dispatchApplyWindowInsets(WindowInsets insets) {
        return mInsetsListener != null ? mInsetsListener.onApplyWindowInsets(this, insets) : onApplyWindowInsets(insets);
    }

    public void requestApplyInsets() {}
    @Deprecated public void requestFitSystemWindows() {}
    public WindowInsets getRootWindowInsets() { return isAttachedToWindow() ? WindowInsets.CONSUMED : null; }
    public void setFitsSystemWindows(boolean fitSystemWindows) { mFitsSystemWindows = fitSystemWindows; }
    public boolean getFitsSystemWindows() { return mFitsSystemWindows; }
    public void setSystemUiVisibility(int visibility) { mSystemUiVisibility = visibility; }
    public int getSystemUiVisibility() { return mSystemUiVisibility; }
    public int getWindowSystemUiVisibility() { return 0; }
    public void setOnSystemUiVisibilityChangeListener(OnSystemUiVisibilityChangeListener l) {}

    public void addOnAttachStateChangeListener(OnAttachStateChangeListener l) { mAttachListeners.add(l); }
    public void removeOnAttachStateChangeListener(OnAttachStateChangeListener l) { mAttachListeners.remove(l); }
    public void addOnLayoutChangeListener(OnLayoutChangeListener l) { mLayoutChangeListeners.add(l); }
    public void removeOnLayoutChangeListener(OnLayoutChangeListener l) { mLayoutChangeListeners.remove(l); }
    public void setOnScrollChangeListener(OnScrollChangeListener l) { mScrollChangeListener = l; }
    public void setOnCreateContextMenuListener(OnCreateContextMenuListener l) {
        if (!mLongClickable) setLongClickable(true);  // as on Android: a context menu opens on a long press
        mContextMenuListener = l;
    }
    public void setOnGenericMotionListener(OnGenericMotionListener l) { mGenericMotionListener = l; }

    /** @hide */
    void notifyAttachListeners(boolean attached) {
        for (OnAttachStateChangeListener l : new java.util.ArrayList<>(mAttachListeners)) {
            if (attached) l.onViewAttachedToWindow(this);
            else l.onViewDetachedFromWindow(this);
        }
    }

    /** @hide */
    void notifyLayoutChange(int l, int t, int r, int b, int ol, int ot, int or, int ob) {
        for (OnLayoutChangeListener x : new java.util.ArrayList<>(mLayoutChangeListeners)) {
            x.onLayoutChange(this, l, t, r, b, ol, ot, or, ob);
        }
    }

    /** @hide */
    void notifyScrollChange(int x, int y, int ox, int oy) {
        if (mScrollChangeListener != null) mScrollChangeListener.onScrollChange(this, x, y, ox, oy);
    }

    public ViewTreeObserver getViewTreeObserver() {
        ViewRootImpl root = getViewRootImpl();
        if (root != null) return root.getTreeObserver();
        if (mFloatingTreeObserver == null) mFloatingTreeObserver = new ViewTreeObserver();
        return mFloatingTreeObserver;
    }

    public final int getMeasuredWidthAndState() { return mMeasuredWidth; }
    public final int getMeasuredHeightAndState() { return mMeasuredHeight; }
    public final int getMeasuredState() { return 0; }
    public static int combineMeasuredStates(int curState, int newState) { return curState | newState; }
    public static int getDefaultSizeAndState(int size, int spec) { return getDefaultSize(size, spec); }

    public boolean isLaidOut() { return !mLayoutRequested || getWidth() > 0 || getHeight() > 0; }
    public boolean isInLayout() { return false; }
    public boolean isHardwareAccelerated() { return false; }
    public void setLayerType(int layerType, android.graphics.Paint paint) { mLayerType = layerType; }
    public int getLayerType() { return mLayerType; }
    public void setImportantForAccessibility(int mode) { mImportantForAccessibility = mode; }
    public int getImportantForAccessibility() { return mImportantForAccessibility; }
    public boolean isImportantForAccessibility() { return mImportantForAccessibility != IMPORTANT_FOR_ACCESSIBILITY_NO; }
    public void setAccessibilityLiveRegion(int mode) {}
    public int getAccessibilityLiveRegion() { return ACCESSIBILITY_LIVE_REGION_NONE; }
    public void setAccessibilityDelegate(AccessibilityDelegate delegate) { mAccessibilityDelegate = delegate; }
    public AccessibilityDelegate getAccessibilityDelegate() { return mAccessibilityDelegate; }
    public void setAccessibilityHeading(boolean isHeading) {}
    public void setAccessibilityPaneTitle(CharSequence title) {}
    public void setScreenReaderFocusable(boolean focusable) {}
    public void sendAccessibilityEvent(int eventType) {}
    public void announceForAccessibility(CharSequence text) {}
    public void setImportantForAutofill(int mode) {}
    public void setAutofillHints(String... autofillHints) {}
    public void setTooltipText(CharSequence tooltipText) { mTooltipText = tooltipText; }
    public CharSequence getTooltipText() { return mTooltipText; }
    public void setScrollContainer(boolean isScrollContainer) {}
    public void setVerticalScrollBarEnabled(boolean enabled) {}
    public void setHorizontalScrollBarEnabled(boolean enabled) {}
    public void setScrollBarStyle(int style) {}
    private boolean mScrollbarFading = true;
    public void setScrollbarFadingEnabled(boolean fadeScrollbars) { mScrollbarFading = fadeScrollbars; }
    public boolean isScrollbarFadingEnabled() { return mScrollbarFading; }
    public void setScrollBarDefaultDelayBeforeFade(int scrollBarDefaultDelayBeforeFade) {}
    public void setScrollBarFadeDuration(int scrollBarFadeDuration) {}
    public void setScrollBarSize(int scrollBarSize) {}
    public void setVerticalFadingEdgeEnabled(boolean enabled) {}
    public void setHorizontalFadingEdgeEnabled(boolean enabled) {}
    public void setFadingEdgeLength(int length) {}
    public void setDrawingCacheEnabled(boolean enabled) {}
    public void setOverScrollMode(int overScrollMode) { mOverScrollMode = overScrollMode; }
    public int getOverScrollMode() { return mOverScrollMode; }
    public boolean isPaddingRelative() { return false; }
    public void setTextDirection(int textDirection) {}
    public void setTextAlignment(int textAlignment) {}
    public int getTextAlignment() { return TEXT_ALIGNMENT_GRAVITY; }
    public boolean canResolveLayoutDirection() { return true; }
    public boolean isLayoutDirectionResolved() { return true; }
    public void setLabelFor(int id) { mLabelFor = id; }
    public int getLabelFor() { return mLabelFor; }
    public void setNextFocusDownId(int id) {}
    public void setNextFocusUpId(int id) {}
    public void setNextFocusLeftId(int id) {}
    public void setNextFocusRightId(int id) {}
    public void setNextFocusForwardId(int id) {}
    public void setFocusedByDefault(boolean isFocusedByDefault) {}
    public void setKeyboardNavigationCluster(boolean isCluster) {}
    public void setDefaultFocusHighlightEnabled(boolean enabled) {}
    public boolean hasTransientState() { return mHasTransientState; }
    public void setHasTransientState(boolean hasTransientState) { mHasTransientState = hasTransientState; }
    public boolean isSaveEnabled() { return mSaveEnabled; }
    public void setSaveFromParentEnabled(boolean enabled) {}
    public boolean isInTouchMode() { return true; }
    public boolean isTemporarilyDetached() { return false; }
    public boolean isDirty() { return true; }
    public boolean isOpaque() { return false; }
    public Display getDisplay() { return null; }
    public int getWindowVisibility() { return isAttachedToWindow() ? VISIBLE : GONE; }
    public boolean hasWindowFocus() { return isAttachedToWindow(); }
    protected void onVisibilityChanged(View changedView, int visibility) {}
    protected void onWindowVisibilityChanged(int visibility) {}
    public void onWindowFocusChanged(boolean hasWindowFocus) {}
    public void onWindowSystemUiVisibilityChanged(int visible) {}

    protected android.os.Parcelable onSaveInstanceState() { return AbsSavedState.EMPTY_STATE; }
    protected void onRestoreInstanceState(android.os.Parcelable state) {}
    public void saveHierarchyState(android.util.SparseArray<android.os.Parcelable> container) {}
    public void restoreHierarchyState(android.util.SparseArray<android.os.Parcelable> container) {}

    public float getScaleX() { return mScaleX; }
    public void setScaleX(float scaleX) { mScaleX = scaleX; invalidateParentPublic(); }
    public float getScaleY() { return mScaleY; }
    public void setScaleY(float scaleY) { mScaleY = scaleY; invalidateParentPublic(); }
    public float getRotation() { return mRotation; }
    public void setRotation(float rotation) { mRotation = rotation; invalidateParentPublic(); }
    public float getRotationX() { return 0; }
    public float getRotationY() { return 0; }
    public void setRotationX(float r) {}
    public void setRotationY(float r) {}
    public float getPivotX() { return Float.isNaN(mPivotX) ? getWidth() / 2f : mPivotX; }
    public void setPivotX(float pivotX) { mPivotX = pivotX; invalidateParentPublic(); }
    public float getPivotY() { return Float.isNaN(mPivotY) ? getHeight() / 2f : mPivotY; }
    public void setPivotY(float pivotY) { mPivotY = pivotY; invalidateParentPublic(); }
    public float getTranslationZ() { return mTranslationZ; }
    public void setTranslationZ(float translationZ) {
        if (translationZ == mTranslationZ) return;
        invalidate();
        mTranslationZ = translationZ;
        invalidate();
    }
    public float getZ() { return getElevation() + mTranslationZ; }
    public void setZ(float z) { setTranslationZ(z - getElevation()); }
    public void setX(float x) { setTranslationX(x - mLeft); }
    public void setY(float y) { setTranslationY(y - mTop); }
    public void setCameraDistance(float distance) {}
    public void setStateListAnimator(android.animation.StateListAnimator stateListAnimator) { mStateListAnimator = stateListAnimator; }
    public android.animation.StateListAnimator getStateListAnimator() { return mStateListAnimator; }
    private android.animation.StateListAnimator mStateListAnimator;
    public void setOutlineProvider(ViewOutlineProvider provider) { mOutlineProvider = provider; }
    public ViewOutlineProvider getOutlineProvider() { return mOutlineProvider; }
    public void invalidateOutline() { invalidate(); }  // the shadow follows the outline
    private ViewOutlineProvider mOutlineProvider = ViewOutlineProvider.BACKGROUND;
    public void setClipToOutline(boolean clipToOutline) { mClipToOutline = clipToOutline; }
    public boolean getClipToOutline() { return mClipToOutline; }
    private boolean mClipToOutline;
    public void setClipBounds(Rect clipBounds) { mClipBounds = clipBounds == null ? null : new Rect(clipBounds); invalidate(); }
    public Rect getClipBounds() { return mClipBounds == null ? null : new Rect(mClipBounds); }
    private Rect mClipBounds;
    public void setBackgroundTintList(android.content.res.ColorStateList tint) { if (mBackground != null) mBackground.setTintList(tint); }
    public void setBackgroundTintMode(android.graphics.PorterDuff.Mode tintMode) {}
    public android.content.res.ColorStateList getBackgroundTintList() { return null; }
    public android.graphics.PorterDuff.Mode getBackgroundTintMode() { return null; }

    /** @hide Whether translation, scale or rotation move this view when drawn. */
    boolean hasTransform() {
        return mScaleX != 1f || mScaleY != 1f || mRotation != 0f;
    }

    /** @hide Applies scale and rotation about the pivot (translation is applied by the parent). */
    void applyTransform(Canvas canvas) {
        if (!hasTransform()) return;
        float px = getPivotX();
        float py = getPivotY();
        canvas.translate(px, py);
        if (mRotation != 0f) canvas.rotate(mRotation);
        if (mScaleX != 1f || mScaleY != 1f) canvas.scale(mScaleX, mScaleY);
        canvas.translate(-px, -py);
    }

    private void invalidateParentPublic() {
        if (mParent instanceof View) ((View) mParent).invalidate();
        else invalidate();
    }

    public android.graphics.Matrix getMatrix() {
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setTranslate(mTranslationX, mTranslationY);
        if (hasTransform()) {
            m.preTranslate(getPivotX(), getPivotY());
            m.preRotate(mRotation);
            m.preScale(mScaleX, mScaleY);
            m.preTranslate(-getPivotX(), -getPivotY());
        }
        return m;
    }

    public Drawable getForeground() { return mForeground; }

    public void setForeground(Drawable foreground) {
        if (mForeground != null) mForeground.setCallback(null);
        mForeground = foreground;
        if (foreground != null) {
            foreground.setCallback(this);
            if (foreground.isStateful()) foreground.setState(getDrawableState());
        }
        invalidate();
    }

    /** @hide Draws the foreground over the content, sized to the view. */
    void drawForeground(Canvas canvas) {
        if (mForeground == null) return;
        mForeground.setBounds(0, 0, getWidth(), getHeight());
        mForeground.draw(canvas);
    }

    public void setNestedScrollingEnabled(boolean enabled) { mNestedScrollingEnabled = enabled; }
    public boolean isNestedScrollingEnabled() { return mNestedScrollingEnabled; }
    public boolean startNestedScroll(int axes) { return false; }
    public void stopNestedScroll() {}
    public boolean hasNestedScrollingParent() { return false; }
    public boolean dispatchNestedScroll(int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int[] offsetInWindow) { return false; }
    public boolean dispatchNestedPreScroll(int dx, int dy, int[] consumed, int[] offsetInWindow) { return false; }
    public boolean dispatchNestedFling(float velocityX, float velocityY, boolean consumed) { return false; }
    public boolean dispatchNestedPreFling(float velocityX, float velocityY) { return false; }
    public boolean canScrollVertically(int direction) { return false; }
    public boolean canScrollHorizontally(int direction) { return false; }

    public void offsetTopAndBottom(int offset) {
        mTop += offset;
        mBottom += offset;
        invalidateParentPublic();
    }

    public void offsetLeftAndRight(int offset) {
        mLeft += offset;
        mRight += offset;
        invalidateParentPublic();
    }

    public final void setLeft(int left) { mLeft = left; }
    public final void setTop(int top) { mTop = top; }
    public final void setRight(int right) { mRight = right; }
    public final void setBottom(int bottom) { mBottom = bottom; }
    public void setLeftTopRightBottom(int l, int t, int r, int b) { mLeft = l; mTop = t; mRight = r; mBottom = b; }

    public boolean getGlobalVisibleRect(Rect r) {
        int[] loc = new int[2];
        getLocationInWindow(loc);
        r.set(loc[0], loc[1], loc[0] + getWidth(), loc[1] + getHeight());
        return isShown() && getWidth() > 0 && getHeight() > 0;
    }

    public final boolean getLocalVisibleRect(Rect r) {
        r.set(0, 0, getWidth(), getHeight());
        return isShown();
    }

    public void getWindowVisibleDisplayFrame(Rect outRect) {
        View root = getRootView();
        outRect.set(0, 0, root.getWidth(), root.getHeight());
    }

    public ViewPropertyAnimator animate() {
        if (mAnimator == null) mAnimator = new ViewPropertyAnimator(this);
        return mAnimator;
    }

    public void clearAnimation() {}
    public void startAnimation(android.view.animation.Animation animation) {
        animation.start(this);
    }

    public void setAnimation(android.view.animation.Animation animation) {}
    public android.view.animation.Animation getAnimation() { return null; }
    public boolean performContextClick() { return false; }
    public boolean isScrollContainer() { return false; }
    public int getVerticalScrollbarWidth() { return 0; }
    public boolean awakenScrollBars() { return false; }
    public static final int FOCUSABLES_ALL = 0x00000000;
    public static final int FOCUSABLES_TOUCH_MODE = 0x00000001;

    public void addFocusables(java.util.ArrayList<View> views, int direction) {
        addFocusables(views, direction, FOCUSABLES_ALL);
    }

    /** Adds this view if it can take focus now (in touch mode: only if focusable in touch mode). */
    public void addFocusables(java.util.ArrayList<View> views, int direction, int focusableMode) {
        if (views == null || !isFocusable() || !isEnabled() || getVisibility() != VISIBLE) return;
        if ((focusableMode & FOCUSABLES_TOUCH_MODE) != 0 && !isFocusableInTouchMode()) return;
        views.add(this);
    }

    /** The view focus moves to in a direction: the parent chain decides, the root runs FocusFinder. */
    public View focusSearch(int direction) {
        return mParent != null ? mParent.focusSearch(this, direction) : null;
    }

    /** The time of the frame being drawn, for animations started during draw. */
    public long getDrawingTime() {
        long frame = Choreographer.getInstance().getFrameTime();
        return frame > 0 ? frame : android.os.SystemClock.uptimeMillis();
    }

    /** Attribute inspection data (API 29, for layout inspectors): nothing records it here. */
    public void saveAttributeDataForStyleable(Context context, int[] styleable, AttributeSet attrs,
            TypedArray t, int defStyleAttr, int defStyleRes) {}

    public boolean dispatchUnhandledMove(View focused, int direction) { return false; }
    public boolean restoreDefaultFocus() { return requestFocus(); }
    public void findViewsWithText(java.util.ArrayList<View> outViews, CharSequence searched, int flags) {}
    public boolean onFilterTouchEventForSecurity(MotionEvent event) { return true; }
    public void setFilterTouchesWhenObscured(boolean enabled) {}
    public android.view.inputmethod.InputConnection onCreateInputConnection(android.view.inputmethod.EditorInfo outAttrs) { return null; }
    public void computeScroll() {}
    public boolean requestRectangleOnScreen(Rect rectangle) { return requestRectangleOnScreen(rectangle, false); }
    /** Asks the parents to scroll rectangle (this view's coordinates) into view, as on Android. */
    public boolean requestRectangleOnScreen(Rect rectangle, boolean immediate) {
        return mParent != null && mParent.requestChildRectangleOnScreen(this, new Rect(rectangle), immediate);
    }
    public void setContextClickable(boolean contextClickable) {}
    public void setPointerIcon(PointerIcon pointerIcon) { mPointerIcon = pointerIcon; }
    public PointerIcon getPointerIcon() { return mPointerIcon; }
    private PointerIcon mPointerIcon;
    public void setTransitionName(String transitionName) {}
    public String getTransitionName() { return null; }

    // ---------------------------------------------------------------- lookup

    @SuppressWarnings("unchecked")
    public final <T extends View> T findViewById(int id) {
        if (id == NO_ID) {
            return null;
        }
        return (T) findViewTraversal(id);
    }

    @SuppressWarnings("unchecked")
    public final <T extends View> T findViewWithTag(Object tag) {
        return tag == null ? null : (T) findViewWithTagTraversal(tag);
    }

    protected View findViewTraversal(int id) {
        return id == mId ? this : null;
    }

    protected View findViewWithTagTraversal(Object tag) {
        return tag.equals(mTag) ? this : null;
    }

    public static View inflate(Context context, int resource, ViewGroup root) {
        return LayoutInflater.from(context).inflate(resource, root);
    }

    @Override
    public String toString() {
        return getClass().getName() + "{id=0x" + Integer.toHexString(mId) + " " + mLeft + ","
                + mTop + "-" + mRight + "," + mBottom + "}";
    }

    // ---------------------------------------------------------------- accessibility, autofill, keyboard clusters, animation posting

    /** Lets an app (AndroidX's ViewCompat) take over this view's accessibility callbacks. */
    public static class AccessibilityDelegate {
        public void sendAccessibilityEvent(View host, int eventType) { host.sendAccessibilityEventInternal(eventType); }
        public boolean performAccessibilityAction(View host, int action, android.os.Bundle args) { return host.performAccessibilityActionInternal(action, args); }
        public void sendAccessibilityEventUnchecked(View host, AccessibilityEvent event) {}
        public boolean dispatchPopulateAccessibilityEvent(View host, AccessibilityEvent event) { return host.dispatchPopulateAccessibilityEventInternal(event); }
        public void onPopulateAccessibilityEvent(View host, AccessibilityEvent event) {}
        public void onInitializeAccessibilityEvent(View host, AccessibilityEvent event) {}
        public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {}
        public void addExtraDataToAccessibilityNodeInfo(View host, AccessibilityNodeInfo info, String extraDataKey, android.os.Bundle arguments) {}
        public boolean onRequestSendAccessibilityEvent(ViewGroup host, View child, AccessibilityEvent event) { return true; }
        public android.view.accessibility.AccessibilityNodeProvider getAccessibilityNodeProvider(View host) { return null; }
    }

    // No accessibility service runs here, so events are built for apps that ask but never sent.
    void sendAccessibilityEventInternal(int eventType) {}
    boolean performAccessibilityActionInternal(int action, android.os.Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_CLICK && isClickable()) return performClick();
        if (action == AccessibilityNodeInfo.ACTION_LONG_CLICK && isLongClickable()) return performLongClick();
        return false;
    }
    boolean dispatchPopulateAccessibilityEventInternal(AccessibilityEvent event) { onPopulateAccessibilityEvent(event); return false; }

    public void sendAccessibilityEventUnchecked(AccessibilityEvent event) {
        if (mAccessibilityDelegate != null) mAccessibilityDelegate.sendAccessibilityEventUnchecked(this, event);
    }

    public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) {
        return mAccessibilityDelegate != null ? mAccessibilityDelegate.dispatchPopulateAccessibilityEvent(this, event)
                : dispatchPopulateAccessibilityEventInternal(event);
    }

    public void onPopulateAccessibilityEvent(AccessibilityEvent event) {}
    public void onInitializeAccessibilityEvent(AccessibilityEvent event) { event.setClassName(getAccessibilityClassName()); }
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) { info.setClassName(getAccessibilityClassName()); }

    public AccessibilityNodeInfo createAccessibilityNodeInfo() {
        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(this);
        if (mAccessibilityDelegate != null) mAccessibilityDelegate.onInitializeAccessibilityNodeInfo(this, info);
        else onInitializeAccessibilityNodeInfo(info);
        return info;
    }

    public boolean performAccessibilityAction(int action, android.os.Bundle arguments) {
        return mAccessibilityDelegate != null ? mAccessibilityDelegate.performAccessibilityAction(this, action, arguments)
                : performAccessibilityActionInternal(action, arguments);
    }

    public CharSequence getAccessibilityClassName() { return View.class.getName(); }

    public android.view.accessibility.AccessibilityNodeProvider getAccessibilityNodeProvider() {
        return mAccessibilityDelegate != null ? mAccessibilityDelegate.getAccessibilityNodeProvider(this) : null;
    }

    public CharSequence getAccessibilityPaneTitle() { return null; }
    public boolean isAccessibilityHeading() { return false; }
    /** No accessibility service moves focus here. */
    public boolean isAccessibilityFocused() { return false; }
    public boolean isScreenReaderFocusable() { return false; }
    public ViewParent getParentForAccessibility() { return getParent(); }
    /** A stable id per view (an autofill session would know views by it; none runs here). */
    public android.view.autofill.AutofillId getAutofillId() {
        if (mAutofillId == null) mAutofillId = new android.view.autofill.AutofillId(sNextAutofillId.incrementAndGet());
        return mAutofillId;
    }
    private static final java.util.concurrent.atomic.AtomicInteger sNextAutofillId = new java.util.concurrent.atomic.AtomicInteger();
    public void setAutofillId(android.view.autofill.AutofillId id) { mAutofillId = id; }
    private android.view.autofill.AutofillId mAutofillId;
    public int getImportantForAutofill() { return 0; }
    public boolean isImportantForAutofill() { return false; }
    public boolean isKeyboardNavigationCluster() { return false; }
    public boolean isFocusedByDefault() { return false; }
    public void addKeyboardNavigationClusters(java.util.Collection<View> views, int direction) {}
    public View keyboardNavigationClusterSearch(View currentCluster, int direction) { return null; }
    public int getNextClusterForwardId() { return NO_ID; }
    public void setNextClusterForwardId(int id) {}
    public boolean hasFocusable() { return getVisibility() == VISIBLE && isFocusable(); }
    public boolean hasExplicitFocusable() { return hasFocusable(); }
    public boolean hasOverlappingRendering() { return true; }
    public void setLayerPaint(android.graphics.Paint paint) {}
    public int getScrollIndicators() { return mScrollIndicators; }
    public void setScrollIndicators(int indicators) { mScrollIndicators = indicators; }
    public void setScrollIndicators(int indicators, int mask) { mScrollIndicators = (mScrollIndicators & ~mask) | (indicators & mask); }
    private int mScrollIndicators;
    public void drawableHotspotChanged(float x, float y) { if (mBackground != null) mBackground.setHotspot(x, y); }
    public boolean performHapticFeedback(int feedbackConstant, int flags) { return false; }
    public void cancelDragAndDrop() {}
    public WindowInsetsController getWindowInsetsController() {
        android.app.Activity a = isAttachedToWindow() ? findActivity(getContext()) : null;
        return a != null ? a.getWindow().getInsetsController() : null;
    }

    public WindowInsets computeSystemWindowInsets(WindowInsets in, Rect outLocalInsets) {
        outLocalInsets.set(0, 0, 0, 0);
        return in;
    }

    public void onStartTemporaryDetach() {}
    public void onFinishTemporaryDetach() {}
    public void dispatchStartTemporaryDetach() { onStartTemporaryDetach(); }
    public void dispatchFinishTemporaryDetach() { onFinishTemporaryDetach(); }

    public final <T extends View> T requireViewById(int id) {
        T v = findViewById(id);
        if (v == null) throw new IllegalArgumentException("ID does not reference a View inside this View");
        return v;
    }

    /** Runs action on the next display frame (Choreographer animation phase). */
    public void postOnAnimation(Runnable action) {
        Choreographer.getInstance().postCallback(Choreographer.CALLBACK_ANIMATION, action, null);
    }

    public void postOnAnimationDelayed(Runnable action, long delayMillis) {
        Choreographer.getInstance().postCallbackDelayed(Choreographer.CALLBACK_ANIMATION, action, null, delayMillis);
    }

    public void postInvalidateOnAnimation() { postOnAnimation(this::invalidate); }
    public void postInvalidateOnAnimation(int left, int top, int right, int bottom) { postInvalidateOnAnimation(); }

    public ViewOverlay getOverlay() {
        if (mOverlay == null) mOverlay = new ViewOverlay(this);
        return mOverlay;
    }

    ViewOverlay mOverlay;

    private static final android.graphics.Outline sShadowOutline = new android.graphics.Outline();

    /** This view's elevation shadow from its outline provider, in its own coordinates (main thread only). */
    void drawElevationShadow(Canvas canvas, float z) {
        ViewOutlineProvider provider = getOutlineProvider();
        if (provider == null) return;
        android.graphics.Outline o = sShadowOutline;
        o.setEmpty();
        o.setAlpha(1f);
        provider.getOutline(this, o);
        if (o.isEmpty() || o.getAlpha() <= 0f) return;
        canvas.drawShadow(o.mRect.left, o.mRect.top, o.mRect.right, o.mRect.bottom, o.getRadius(), z, o.getAlpha());
    }

    // ---------------------------------------------------------------- Compose and AndroidX additions

    /** Drag and drop: the listener is kept; the Mac does not start drags into an app yet. */
    public interface OnDragListener {
        boolean onDrag(View v, DragEvent event);
    }

    private OnDragListener mOnDragListener;

    /** Told about a key no view handled (API 28): listeners are kept; dispatch reaches the focused view first. */
    public interface OnUnhandledKeyEventListener {
        boolean onUnhandledKeyEvent(View v, KeyEvent event);
    }

    private java.util.List<OnUnhandledKeyEventListener> mUnhandledKeyListeners;

    public void addOnUnhandledKeyEventListener(OnUnhandledKeyEventListener listener) {
        if (mUnhandledKeyListeners == null) mUnhandledKeyListeners = new java.util.ArrayList<>();
        mUnhandledKeyListeners.add(listener);
    }

    public void removeOnUnhandledKeyEventListener(OnUnhandledKeyEventListener listener) {
        if (mUnhandledKeyListeners != null) mUnhandledKeyListeners.remove(listener);
    }

    public void setOnDragListener(OnDragListener l) { mOnDragListener = l; }

    /** What a drag shows under the pointer: this view's drawing, by default. */
    public static class DragShadowBuilder {
        private final java.lang.ref.WeakReference<View> mView;

        public DragShadowBuilder(View view) { mView = new java.lang.ref.WeakReference<>(view); }
        public DragShadowBuilder() { mView = new java.lang.ref.WeakReference<>(null); }

        public final View getView() { return mView.get(); }

        public void onProvideShadowMetrics(android.graphics.Point outShadowSize, android.graphics.Point outShadowTouchPoint) {
            View v = mView.get();
            if (v == null) return;
            outShadowSize.set(v.getWidth(), v.getHeight());
            outShadowTouchPoint.set(v.getWidth() / 2, v.getHeight() / 2);
        }

        public void onDrawShadow(Canvas canvas) {
            View v = mView.get();
            if (v != null) v.draw(canvas);
        }
    }

    /** The focused area: the whole view, in its scrolled coordinates. */
    public void getFocusedRect(Rect r) { getDrawingRect(r); }

    public final boolean requestFocusFromTouch() { return requestFocus(); }

    /** FOCUSABLE, NOT_FOCUSABLE or FOCUSABLE_AUTO (focusable when clickable, as Android decides it). */
    public void setFocusable(int focusable) {
        setFocusable(focusable == FOCUSABLE || (focusable == FOCUSABLE_AUTO && isClickable()));
    }

    public int getFocusable() { return isFocusable() ? FOCUSABLE : NOT_FOCUSABLE; }

    protected void onConfigurationChanged(android.content.res.Configuration newConfig) {}

    public void dispatchConfigurationChanged(android.content.res.Configuration newConfig) {
        onConfigurationChanged(newConfig);
    }

    private float mCameraDistance = 1280;

    public float getCameraDistance() { return mCameraDistance; }

    public ActionMode startActionMode(ActionMode.Callback callback, int type) { return null; }

    /** Maps this view's coordinates to the window's: the offsets and translations of its ancestors. */
    public void transformMatrixToGlobal(android.graphics.Matrix matrix) {
        View v = this;
        while (v != null) {
            matrix.postTranslate(v.mLeft + v.mTranslationX, v.mTop + v.mTranslationY);
            ViewParent p = v.mParent;
            if (!(p instanceof View)) break;
            View parent = (View) p;
            matrix.postTranslate(-parent.mScrollX, -parent.mScrollY);
            v = parent;
        }
    }

    /** The inverse: window coordinates to this view's. */
    public void transformMatrixToLocal(android.graphics.Matrix matrix) {
        android.graphics.Matrix global = new android.graphics.Matrix();
        transformMatrixToGlobal(global);
        android.graphics.Matrix inverse = new android.graphics.Matrix();
        if (global.invert(inverse)) matrix.postConcat(inverse);
    }

    private int mOutlineAmbientShadowColor = 0xff000000;
    private int mOutlineSpotShadowColor = 0xff000000;

    public void setOutlineAmbientShadowColor(int color) { mOutlineAmbientShadowColor = color; }
    public int getOutlineAmbientShadowColor() { return mOutlineAmbientShadowColor; }
    public void setOutlineSpotShadowColor(int color) { mOutlineSpotShadowColor = color; }
    public int getOutlineSpotShadowColor() { return mOutlineSpotShadowColor; }
    public boolean isShowingLayoutBounds() { return false; }
    public long getUniqueDrawingId() { return System.identityHashCode(this); }
    public void setForceDarkAllowed(boolean allow) {}
    public boolean isForceDarkAllowed() { return false; }
    public void setImportantForContentCapture(int mode) {}
    public void setRequestedFrameRate(float frameRate) {}
    public void setSystemGestureExclusionRects(java.util.List<Rect> rects) {}

    /** The pointer shape over this view: the arrow, unless a pointer icon was set. */
    public PointerIcon onResolvePointerIcon(MotionEvent event, int pointerIndex) { return mPointerIcon; }
    public java.util.List<Rect> getSystemGestureExclusionRects() { return java.util.Collections.emptyList(); }

    // ---- Properties animators target by object (Material and AndroidX animate through these).

    public static final android.util.Property<View, Float> ALPHA = new android.util.FloatProperty<View>("alpha") {
        @Override public void setValue(View v, float value) { v.setAlpha(value); }
        @Override public Float get(View v) { return v.getAlpha(); }
    };
    public static final android.util.Property<View, Float> SCALE_X = new android.util.FloatProperty<View>("scaleX") {
        @Override public void setValue(View v, float value) { v.setScaleX(value); }
        @Override public Float get(View v) { return v.getScaleX(); }
    };
    public static final android.util.Property<View, Float> SCALE_Y = new android.util.FloatProperty<View>("scaleY") {
        @Override public void setValue(View v, float value) { v.setScaleY(value); }
        @Override public Float get(View v) { return v.getScaleY(); }
    };
    public static final android.util.Property<View, Float> TRANSLATION_X = new android.util.FloatProperty<View>("translationX") {
        @Override public void setValue(View v, float value) { v.setTranslationX(value); }
        @Override public Float get(View v) { return v.getTranslationX(); }
    };
    public static final android.util.Property<View, Float> TRANSLATION_Y = new android.util.FloatProperty<View>("translationY") {
        @Override public void setValue(View v, float value) { v.setTranslationY(value); }
        @Override public Float get(View v) { return v.getTranslationY(); }
    };
    public static final android.util.Property<View, Float> TRANSLATION_Z = new android.util.FloatProperty<View>("translationZ") {
        @Override public void setValue(View v, float value) { v.setTranslationZ(value); }
        @Override public Float get(View v) { return v.getTranslationZ(); }
    };

    // ---- Smaller API 21-34 members AndroidX and Material call on any SDK-34 device.

    private float mTransitionAlpha = 1f;
    public float getTransitionAlpha() { return mTransitionAlpha; }
    public void setTransitionAlpha(float alpha) { mTransitionAlpha = alpha; invalidate(); }
    public void setTransitionVisibility(int visibility) { setVisibility(visibility); }
    public void setScrollX(int value) { scrollTo(value, getScrollY()); }
    public void setScrollY(int value) { scrollTo(getScrollX(), value); }
    public int getTextDirection() { return TEXT_DIRECTION_LOCALE; }
    public void setAnimationMatrix(android.graphics.Matrix matrix) {}

    public void addTouchables(java.util.ArrayList<View> views) {
        if (isClickable() && getVisibility() == VISIBLE && isEnabled()) views.add(this);
    }

    public interface OnHoverListener {
        boolean onHover(View v, MotionEvent event);
    }

    private OnHoverListener mOnHoverListener;
    public void setOnHoverListener(OnHoverListener l) { mOnHoverListener = l; }
    public boolean dispatchHoverEvent(MotionEvent event) {
        return mOnHoverListener != null && mOnHoverListener.onHover(this, event);
    }

    private CharSequence mStateDescription;
    public CharSequence getStateDescription() { return mStateDescription; }
    public void setStateDescription(CharSequence description) { mStateDescription = description; }

    public void setWindowInsetsAnimationCallback(WindowInsetsAnimation.Callback callback) {}
    protected void dispatchRestoreInstanceState(android.util.SparseArray<android.os.Parcelable> container) {}

    private TouchDelegate mTouchDelegate;
    /** Kept for callers that read it back; touches aren't routed through it yet. */
    public void setTouchDelegate(TouchDelegate delegate) { mTouchDelegate = delegate; }
    public TouchDelegate getTouchDelegate() { return mTouchDelegate; }

    public void buildDrawingCache() {}
    public void destroyDrawingCache() {}
    public android.graphics.Bitmap getDrawingCache() { return null; }
}
