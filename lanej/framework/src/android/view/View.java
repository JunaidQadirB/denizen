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

    static final int[] EMPTY_STATE_SET = {};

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
            Attrs.contentDescription, Attrs.elevation);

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

    /** @hide Called by ViewGroup and ViewRootImpl when the tree joins or leaves a window. */
    void dispatchAttachedToWindow(boolean attached) {
        if (mAttached == attached) return;
        mAttached = attached;
        if (attached) {
            refreshDrawableState();
            onAttachedToWindow();
        } else {
            onDetachedFromWindow();
        }
    }

    protected void onAttachedToWindow() {}
    protected void onDetachedFromWindow() {}

    public boolean isInEditMode() { return false; }
    public void setWillNotDraw(boolean willNotDraw) {}
    public void setKeepScreenOn(boolean keepScreenOn) {}
    public void setSaveEnabled(boolean enabled) {}
    public void setHapticFeedbackEnabled(boolean enabled) {}
    public boolean performHapticFeedback(int feedbackConstant) { return false; }
    public void setSoundEffectsEnabled(boolean enabled) {}
    public void playSoundEffect(int soundConstant) {}
    public int getLayoutDirection() { return LAYOUT_DIRECTION_LTR; }
    public void setLayoutDirection(int layoutDirection) {}

    public float getAlpha() { return mAlpha; }
    public void setAlpha(float alpha) { mAlpha = alpha; invalidate(); }
    public float getElevation() { return mElevation; }
    public void setElevation(float elevation) { mElevation = elevation; }
    public float getTranslationX() { return mTranslationX; }
    public float getTranslationY() { return mTranslationY; }
    public void setTranslationX(float x) { mTranslationX = x; invalidateParent(); }
    public void setTranslationY(float y) { mTranslationY = y; invalidateParent(); }
    public float getX() { return mLeft + mTranslationX; }
    public float getY() { return mTop + mTranslationY; }

    // ---------------------------------------------------------------- background and padding

    public Drawable getBackground() { return mBackground; }

    @Deprecated
    public void setBackgroundDrawable(Drawable background) {
        setBackground(background);
    }

    public void setBackground(Drawable background) {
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
    protected float getVerticalScrollFactor() {
        return 48 * getResources().getDisplayMetrics().density;
    }

    // ---------------------------------------------------------------- measure

    public final void measure(int widthMeasureSpec, int heightMeasureSpec) {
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
        boolean changed = mLeft != l || mTop != t || mRight != r || mBottom != b;
        int oldW = getWidth();
        int oldH = getHeight();
        mLeft = l;
        mTop = t;
        mRight = r;
        mBottom = b;
        if (changed && mBackground != null) {
            mBackground.setBounds(0, 0, r - l, b - t);
        }
        if (changed && (oldW != r - l || oldH != b - t)) {
            onSizeChanged(r - l, b - t, oldW, oldH);
        }
        mLayoutRequested = false;
        onLayout(changed, l, t, r, b);
    }

    protected void onSizeChanged(int w, int h, int oldw, int oldh) {}

    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {}

    public void requestLayout() {
        mLayoutRequested = true;
        if (mParent != null) {
            mParent.requestLayout();
        }
    }

    public void forceLayout() { mLayoutRequested = true; }
    public boolean isLayoutRequested() { return mLayoutRequested; }

    public void invalidate() {
        if (mParent != null) {
            mParent.invalidateChild(this);
        }
    }

    public void invalidate(Rect dirty) { invalidate(); }
    public void invalidate(int l, int t, int r, int b) { invalidate(); }
    public void postInvalidate() { post(this::invalidate); }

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
    }

    protected void onDraw(Canvas canvas) {}

    protected void dispatchDraw(Canvas canvas) {}

    @Override
    public void invalidateDrawable(Drawable who) {
        invalidate();
    }

    @Override
    public void scheduleDrawable(Drawable who, Runnable what, long when) {
        Handler h = handler();
        if (h != null) h.postAtTime(what, when);
    }

    @Override
    public void unscheduleDrawable(Drawable who, Runnable what) {
        Handler h = handler();
        if (h != null) h.removeCallbacks(what);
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

    protected int[] onCreateDrawableState(int extraSpace) {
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

    public boolean performLongClick() {
        return mOnLongClickListener != null && mOnLongClickListener.onLongClick(this);
    }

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
                break;
            case MotionEvent.ACTION_MOVE:
                if (!pointInView(event.getX(), event.getY(), touchSlop())) {
                    setPressed(false);
                }
                break;
            case MotionEvent.ACTION_UP:
                if (mPressed) {
                    boolean focusTaken = false;
                    if (mFocusable && mFocusableInTouchMode && !isFocused()) {
                        focusTaken = requestFocus();
                    }
                    setPressed(false);
                    if (!focusTaken) {
                        performClick();
                    }
                }
                break;
            case MotionEvent.ACTION_CANCEL:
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
    protected final float touchSlop() {
        return 8 * getResources().getDisplayMetrics().density;
    }

    public boolean dispatchGenericMotionEvent(MotionEvent event) {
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

    /** Offset of the text baseline from the top, or -1 when the view has none. */
    public int getBaseline() { return -1; }

    /** A token for the window this view is in (InputMethodManager takes it), or null. */
    public Object getWindowToken() { return getViewRootImpl(); }

    public Object getApplicationWindowToken() { return getViewRootImpl(); }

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
}
