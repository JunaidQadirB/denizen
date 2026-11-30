package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.util.AttributeSet;
import android.view.View;
import java.util.Arrays;

/**
 * A progress bar. Determinate: progress sets the level of the progress
 * drawable's progress layer (android.R.id.progress). Indeterminate: the
 * indeterminate drawable is drawn still (no animation runs, so an idle
 * window costs no CPU).
 */
public class ProgressBar extends View {
    private static final int MAX_LEVEL = 10000;
    private static final int ID_BACKGROUND = 0x01020000;
    private static final int ID_PROGRESS = 0x0102000d;
    private static final int ID_SECONDARY = 0x0102000f;
    private static final int[] ATTRS = sortedAttrs(Attrs.max, Attrs.min, Attrs.progress, Attrs.secondaryProgress,
            Attrs.indeterminate, Attrs.indeterminateOnly, Attrs.progressDrawable, Attrs.indeterminateDrawable,
            Attrs.minWidth, Attrs.maxWidth, Attrs.minHeight, Attrs.maxHeight, Attrs.progressTint,
            Attrs.progressBackgroundTint);

    private int mMin;
    private int mMax = 100;
    private int mProgress;
    private int mSecondaryProgress;
    private boolean mIndeterminate;
    private boolean mOnlyIndeterminate;
    private Drawable mProgressDrawable;
    private Drawable mIndeterminateDrawable;
    private int mMinWidth = 24;
    private int mMaxWidth = 48;
    private int mMinHeight = 24;
    private int mMaxHeight = 48;

    public ProgressBar(Context context) {
        this(context, null);
    }

    public ProgressBar(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.progressBarStyle);
    }

    public ProgressBar(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public ProgressBar(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mMinWidth = a.getDimensionPixelSize(at(Attrs.minWidth), mMinWidth);
        mMaxWidth = a.getDimensionPixelSize(at(Attrs.maxWidth), mMaxWidth);
        mMinHeight = a.getDimensionPixelSize(at(Attrs.minHeight), mMinHeight);
        mMaxHeight = a.getDimensionPixelSize(at(Attrs.maxHeight), mMaxHeight);
        Drawable progress = a.getDrawable(at(Attrs.progressDrawable));
        if (progress != null) setProgressDrawable(progress);
        Drawable indeterminate = a.getDrawable(at(Attrs.indeterminateDrawable));
        if (indeterminate != null) setIndeterminateDrawable(indeterminate);
        mOnlyIndeterminate = a.getBoolean(at(Attrs.indeterminateOnly), false);
        mMin = a.getInt(at(Attrs.min), 0);
        mMax = a.getInt(at(Attrs.max), 100);
        setProgress(a.getInt(at(Attrs.progress), 0));
        setSecondaryProgress(a.getInt(at(Attrs.secondaryProgress), 0));
        mIndeterminate = mOnlyIndeterminate || a.getBoolean(at(Attrs.indeterminate), false);
        ColorStateList tint = a.getColorStateList(at(Attrs.progressTint));
        if (tint != null) setProgressTintList(tint);
        ColorStateList bgTint = a.getColorStateList(at(Attrs.progressBackgroundTint));
        if (bgTint != null) setProgressBackgroundTintList(bgTint);
        a.recycle();
    }

    private static int[] sortedAttrs(int... ids) {
        int[] s = ids.clone();
        Arrays.sort(s);
        return s;
    }

    private static int at(int attr) {
        return Arrays.binarySearch(ATTRS, attr);
    }

    private Drawable current() {
        return mIndeterminate ? mIndeterminateDrawable : mProgressDrawable;
    }

    public synchronized boolean isIndeterminate() { return mIndeterminate; }

    public synchronized void setIndeterminate(boolean indeterminate) {
        if (mOnlyIndeterminate && !indeterminate) return;
        mIndeterminate = indeterminate;
        requestLayout();
        invalidate();
    }

    public Drawable getProgressDrawable() { return mProgressDrawable; }
    public Drawable getIndeterminateDrawable() { return mIndeterminateDrawable; }
    public Drawable getCurrentDrawable() { return current(); }

    public void setProgressDrawable(Drawable d) {
        if (mProgressDrawable == d) return;
        if (mProgressDrawable != null) mProgressDrawable.setCallback(null);
        mProgressDrawable = d;
        if (d != null) {
            d.setCallback(this);
            if (d.isStateful()) d.setState(getDrawableState());
            int h = d.getMinimumHeight();
            if (mMaxHeight < h) mMaxHeight = h;
            refreshLevels();
        }
        requestLayout();
        invalidate();
    }

    public void setIndeterminateDrawable(Drawable d) {
        if (mIndeterminateDrawable != null) mIndeterminateDrawable.setCallback(null);
        mIndeterminateDrawable = d;
        if (d != null) d.setCallback(this);
        requestLayout();
        invalidate();
    }

    public synchronized int getMin() { return mMin; }
    public synchronized int getMax() { return mMax; }
    public synchronized int getProgress() { return mIndeterminate ? 0 : mProgress; }
    public synchronized int getSecondaryProgress() { return mIndeterminate ? 0 : mSecondaryProgress; }

    public synchronized void setMin(int min) {
        mMin = Math.min(min, mMax);
        setProgressInternal(mProgress, false);
        refreshLevels();
    }

    public synchronized void setMax(int max) {
        mMax = Math.max(max, mMin);
        setProgressInternal(mProgress, false);
        refreshLevels();
    }

    public synchronized void setProgress(int progress) {
        setProgressInternal(progress, false);
    }

    public void setProgress(int progress, boolean animate) {
        setProgress(progress);
    }

    /**
     * Sets the progress, clamped to [min, max]. Returns whether it changed; a change refreshes
     * the drawable levels and calls {@link #onProgressRefresh} (SeekBar tells its listener).
     */
    synchronized boolean setProgressInternal(int progress, boolean fromUser) {
        if (mIndeterminate) return false;
        int clamped = clamp(progress);
        if (clamped == mProgress) return false;
        mProgress = clamped;
        refreshLevels();
        onProgressRefresh(getScale(), fromUser, mProgress);
        return true;
    }

    /** Called after the progress changed; scale is its position in [0, 1]. */
    void onProgressRefresh(float scale, boolean fromUser, int progress) {}

    /** Where the progress sits between min and max, from 0 to 1. */
    float getScale() {
        int range = mMax - mMin;
        return range > 0 ? (mProgress - mMin) / (float) range : 0f;
    }

    public synchronized void setSecondaryProgress(int secondaryProgress) {
        mSecondaryProgress = clamp(secondaryProgress);
        refreshLevels();
    }

    public final synchronized void incrementProgressBy(int diff) { setProgress(mProgress + diff); }
    public final synchronized void incrementSecondaryProgressBy(int diff) { setSecondaryProgress(mSecondaryProgress + diff); }

    private int clamp(int value) {
        return Math.max(mMin, Math.min(mMax, value));
    }

    private int level(int value) {
        int range = mMax - mMin;
        return range > 0 ? (int) ((long) (value - mMin) * MAX_LEVEL / range) : 0;
    }

    private void refreshLevels() {
        Drawable d = mProgressDrawable;
        if (d == null) return;
        if (d instanceof LayerDrawable) {
            LayerDrawable layers = (LayerDrawable) d;
            Drawable p = layers.findDrawableByLayerId(ID_PROGRESS);
            Drawable s = layers.findDrawableByLayerId(ID_SECONDARY);
            if (p != null) p.setLevel(level(mProgress));
            else d.setLevel(level(mProgress));
            if (s != null) s.setLevel(level(mSecondaryProgress));
        } else {
            d.setLevel(level(mProgress));
        }
        invalidate();
    }

    public void setProgressTintList(ColorStateList tint) {
        Drawable p = layer(ID_PROGRESS);
        if (p != null) p.setTintList(tint);
    }

    public void setProgressBackgroundTintList(ColorStateList tint) {
        Drawable b = layer(ID_BACKGROUND);
        if (b != null) b.setTintList(tint);
    }

    public void setSecondaryProgressTintList(ColorStateList tint) {
        Drawable s = layer(ID_SECONDARY);
        if (s != null) s.setTintList(tint);
    }

    public void setIndeterminateTintList(ColorStateList tint) {
        if (mIndeterminateDrawable != null) mIndeterminateDrawable.setTintList(tint);
    }

    private Drawable layer(int id) {
        if (mProgressDrawable instanceof LayerDrawable) return ((LayerDrawable) mProgressDrawable).findDrawableByLayerId(id);
        return id == ID_PROGRESS ? mProgressDrawable : null;
    }

    public void setMinHeight(int minHeight) { mMinHeight = minHeight; requestLayout(); }
    public int getMinHeight() { return mMinHeight; }
    public void setMaxHeight(int maxHeight) { mMaxHeight = maxHeight; requestLayout(); }
    public int getMaxHeight() { return mMaxHeight; }
    public void setMinWidth(int minWidth) { mMinWidth = minWidth; requestLayout(); }
    public int getMinWidth() { return mMinWidth; }
    public void setMaxWidth(int maxWidth) { mMaxWidth = maxWidth; requestLayout(); }
    public int getMaxWidth() { return mMaxWidth; }
    public boolean isAnimating() { return false; }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        Drawable d = current();
        int dw = 0;
        int dh = 0;
        if (d != null) {
            dw = Math.max(mMinWidth, Math.min(mMaxWidth, d.getIntrinsicWidth()));
            dh = Math.max(mMinHeight, Math.min(mMaxHeight, d.getIntrinsicHeight()));
        }
        dw += getPaddingLeft() + getPaddingRight();
        dh += getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(resolveSize(Math.max(dw, getSuggestedMinimumWidth()), widthMeasureSpec),
                resolveSize(Math.max(dh, getSuggestedMinimumHeight()), heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Drawable d = current();
        if (d == null) return;
        int left = getPaddingLeft();
        int top = getPaddingTop();
        int right = getWidth() - getPaddingRight();
        int bottom = getHeight() - getPaddingBottom();
        if (mIndeterminate && d.getIntrinsicWidth() > 0 && d.getIntrinsicHeight() > 0) {
            // Keep a fixed-size spinner square and centered.
            int side = Math.min(right - left, bottom - top);
            int cx = (left + right) / 2;
            int cy = (top + bottom) / 2;
            d.setBounds(cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2);
        } else {
            d.setBounds(left, top, right, bottom);
        }
        d.draw(canvas);
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        int[] state = getDrawableState();
        if (mProgressDrawable != null && mProgressDrawable.isStateful()) mProgressDrawable.setState(state);
        if (mIndeterminateDrawable != null && mIndeterminateDrawable.isStateful()) mIndeterminateDrawable.setState(state);
    }

    @Override
    protected boolean verifyDrawable(Drawable who) {
        return who == mProgressDrawable || who == mIndeterminateDrawable || super.verifyDrawable(who);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return ProgressBar.class.getName();
    }
}
