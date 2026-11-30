package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.graphics.drawable.LayerDrawable;
import android.util.AttributeSet;

/**
 * A row of stars set by touch or keys, or shown only (indicator). The progress drawable's
 * background, secondaryProgress and progress layers each hold one star; as Android's tiled
 * drawable, each is repeated numStars times and cut at its fraction of the row. Without a
 * progress drawable the stars are drawn in the theme's control colors.
 */
public class RatingBar extends AbsSeekBar {
    /** Told when the rating changes. */
    public interface OnRatingBarChangeListener {
        void onRatingChanged(RatingBar ratingBar, float rating, boolean fromUser);
    }

    private static final int[] ATTRS = sorted(Attrs.numStars, Attrs.rating, Attrs.stepSize, Attrs.isIndicator);
    private static final int ID_BACKGROUND = 0x01020000;
    private static final int ID_PROGRESS = 0x0102000d;
    private static final int ID_SECONDARY = 0x0102000f;
    private static final int DEFAULT_NUM_STARS = 5;
    /** Touches fill a star from just past its middle, so boundaries round up (Android's 0.6). */
    private static final float TOUCH_PROGRESS_OFFSET = 0.6f;

    private int mNumStars;
    private int mProgressOnStartTracking;
    private OnRatingBarChangeListener mOnRatingBarChangeListener;
    private WidgetDefaults.Colors mDefaultColors;
    private final Paint mStarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public RatingBar(Context context) {
        this(context, null);
    }

    public RatingBar(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.ratingBarStyle);
    }

    public RatingBar(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public RatingBar(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mNumStars = DEFAULT_NUM_STARS;
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        int numStars = a.getIntAttr(Attrs.numStars, DEFAULT_NUM_STARS);
        setIsIndicator(a.getBooleanAttr(Attrs.isIndicator, !mIsUserSeekable));
        float rating = a.getFloatAttr(Attrs.rating, -1);
        float stepSize = a.getFloatAttr(Attrs.stepSize, -1);
        a.recycle();
        if (numStars > 0) mNumStars = numStars;
        setStepSize(stepSize > 0 ? stepSize : 0.5f);
        if (rating >= 0) setRating(rating);
        mTouchProgressOffset = TOUCH_PROGRESS_OFFSET;
    }

    public void setOnRatingBarChangeListener(OnRatingBarChangeListener listener) {
        mOnRatingBarChangeListener = listener;
    }

    public OnRatingBarChangeListener getOnRatingBarChangeListener() {
        return mOnRatingBarChangeListener;
    }

    /** An indicator only shows the rating; touches and keys leave it alone. */
    public void setIsIndicator(boolean isIndicator) {
        mIsUserSeekable = !isIndicator;
        setFocusable(!isIndicator);
    }

    public boolean isIndicator() {
        return !mIsUserSeekable;
    }

    public void setNumStars(int numStars) {
        if (numStars <= 0) return;
        mNumStars = numStars;
        requestLayout();
        invalidate();
    }

    public int getNumStars() {
        return mNumStars;
    }

    public void setRating(float rating) {
        setProgress(Math.round(rating * getProgressPerStar()));
    }

    public float getRating() {
        return getProgress() / getProgressPerStar();
    }

    /** The rating's granularity: max becomes numStars / stepSize, keeping the rating. */
    public void setStepSize(float stepSize) {
        if (stepSize <= 0) return;
        float newMax = mNumStars / stepSize;
        int newProgress = getMax() > 0 ? (int) (newMax / getMax() * getProgress()) : 0;
        setMax((int) newMax);
        setProgress(newProgress);
    }

    public float getStepSize() {
        return (float) getNumStars() / getMax();
    }

    private float getProgressPerStar() {
        return mNumStars > 0 ? (float) getMax() / mNumStars : 1f;
    }

    @Override
    public synchronized void setMax(int max) {
        if (max <= 0) return;  // a rating needs at least one step
        super.setMax(max);
    }

    // ---------------------------------------------------------------- change notification

    @Override
    void onProgressRefresh(float scale, boolean fromUser, int progress) {
        super.onProgressRefresh(scale, fromUser, progress);
        updateSecondaryProgress(progress);
        if (!fromUser) dispatchRatingChange(false);
    }

    /** The secondary layer (a half star) shows through up to the next whole star. */
    private void updateSecondaryProgress(int progress) {
        float ratio = getProgressPerStar();
        if (ratio > 0) {
            setSecondaryProgress((int) (Math.ceil(progress / ratio) * ratio));
        }
    }

    @Override
    void onStartTrackingTouch() {
        mProgressOnStartTracking = getProgress();
        super.onStartTrackingTouch();
    }

    @Override
    void onStopTrackingTouch() {
        super.onStopTrackingTouch();
        if (getProgress() != mProgressOnStartTracking) dispatchRatingChange(true);
    }

    @Override
    void onKeyChange() {
        super.onKeyChange();
        dispatchRatingChange(true);
    }

    private void dispatchRatingChange(boolean fromUser) {
        if (mOnRatingBarChangeListener != null) {
            mOnRatingBarChangeListener.onRatingChanged(this, getRating(), fromUser);
        }
    }

    // ---------------------------------------------------------------- measure and draw

    /** One star's side: the star drawable's own size, no taller than the content box. */
    private int starSize(int contentHeight) {
        Drawable tile = layer(ID_PROGRESS);
        int side = tile == null ? -1 : Math.max(tile.getIntrinsicWidth(), tile.getIntrinsicHeight());
        if (side <= 0 || side > contentHeight) side = contentHeight;
        return Math.max(0, side);
    }

    @Override
    protected synchronized void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        int contentHeight = getMeasuredHeight() - getPaddingTop() - getPaddingBottom();
        int width = starSize(contentHeight) * mNumStars + getPaddingLeft() + getPaddingRight();
        setMeasuredDimension(resolveSizeAndState(width, widthMeasureSpec, 0), getMeasuredHeight());
    }

    @Override
    protected synchronized void onDraw(Canvas canvas) {
        int contentHeight = getHeight() - getPaddingTop() - getPaddingBottom();
        int side = starSize(contentHeight);
        if (side <= 0 || mNumStars <= 0) return;
        float range = getMax() - getMin();
        float progress = range > 0 ? (getProgress() - getMin()) / range : 0f;
        float secondary = range > 0 ? (getSecondaryProgress() - getMin()) / range : 0f;
        int top = getPaddingTop() + (contentHeight - side) / 2;
        if (getProgressDrawable() == null) {
            drawDefaultStars(canvas, side, top, progress);
            return;
        }
        drawStars(canvas, tile(layer(ID_BACKGROUND)), side, top, 1f);
        drawStars(canvas, tile(layer(ID_SECONDARY)), side, top, secondary);
        drawStars(canvas, tile(layer(ID_PROGRESS)), side, top, progress);
    }

    private Drawable layer(int id) {
        Drawable d = getProgressDrawable();
        if (d instanceof LayerDrawable) return ((LayerDrawable) d).findDrawableByLayerId(id);
        return id == ID_PROGRESS ? d : null;
    }

    /** The star a layer draws, without the clip or scale that cuts it by level. */
    private static Drawable tile(Drawable d) {
        while (d instanceof DrawableWrapper && ((DrawableWrapper) d).getDrawable() != null) {
            d = ((DrawableWrapper) d).getDrawable();
        }
        return d == null ? null : d.getCurrent();
    }

    /** Draws a star in each slot, cut at fraction of the row. */
    private void drawStars(Canvas canvas, Drawable star, int side, int top, float fraction) {
        if (star == null || fraction <= 0) return;
        int left = getPaddingLeft();
        int save = canvas.save();
        canvas.clipRect(left, top, left + side * mNumStars * Math.min(1f, fraction), top + side);
        for (int i = 0; i < mNumStars; i++) {
            star.setBounds(left + i * side, top, left + (i + 1) * side, top + side);
            star.draw(canvas);
        }
        canvas.restoreToCount(save);
    }

    private void drawDefaultStars(Canvas canvas, int side, int top, float fraction) {
        if (mDefaultColors == null) mDefaultColors = new WidgetDefaults.Colors(getContext());
        int left = getPaddingLeft();
        int activated = isEnabled() ? mDefaultColors.activated
                : WidgetDefaults.scaleAlpha(mDefaultColors.activated, 0x61);
        mStarPaint.setStyle(Paint.Style.FILL);
        for (int pass = 0; pass < 2; pass++) {
            int save = canvas.save();
            if (pass == 1) canvas.clipRect(left, top, left + side * mNumStars * fraction, top + side);
            mStarPaint.setColor(pass == 0 ? WidgetDefaults.withAlpha(mDefaultColors.normal, 0x42) : activated);
            for (int i = 0; i < mNumStars; i++) {
                canvas.drawPath(WidgetDefaults.star(left + i * side, top, side), mStarPaint);
            }
            canvas.restoreToCount(save);
        }
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return RatingBar.class.getName();
    }
}
