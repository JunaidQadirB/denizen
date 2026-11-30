package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewParent;

/**
 * A ProgressBar the user can move: a thumb drawn over the track at the progress, dragged or
 * tapped to a new value, or stepped with the arrow keys. As Android's: the track runs between the
 * paddings, the thumb's center travels along it (thumbOffset is half the thumb's width), and a
 * split track leaves a gap under the thumb.
 */
public abstract class AbsSeekBar extends ProgressBar {
    private static final int[] ATTRS = sorted(Attrs.thumb, Attrs.thumbOffset, Attrs.thumbTint,
            Attrs.thumbTintMode, Attrs.splitTrack, Attrs.tickMark, Attrs.tickMarkTint, Attrs.tickMarkTintMode);
    /** Arrow keys move by max / 20 at least, as Android's default key increment. */
    private static final int KEY_STEPS = 20;
    // Android key codes our KeyEvent does not name yet.
    private static final int KEYCODE_MINUS = 69;
    private static final int KEYCODE_EQUALS = 70;
    private static final int KEYCODE_PLUS = 81;

    private final Rect mTempRect = new Rect();
    private Drawable mThumb;
    private ColorStateList mThumbTint;
    private PorterDuff.Mode mThumbTintMode;
    private Drawable mTickMark;
    private ColorStateList mTickMarkTint;
    private PorterDuff.Mode mTickMarkTintMode;
    private int mThumbOffset;
    private boolean mSplitTrack;
    private int mKeyProgressIncrement;
    private boolean mIsDragging;
    private float mTouchDownX;
    private float mTouchThumbOffset;
    private final int mScaledTouchSlop;

    /** Whether touches and keys may change the progress (RatingBar's indicator mode turns it off). */
    boolean mIsUserSeekable = true;
    /** Progress added to a touch's position before rounding (RatingBar rounds a touch up). */
    float mTouchProgressOffset;

    public AbsSeekBar(Context context) {
        this(context, null);
    }

    public AbsSeekBar(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AbsSeekBar(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public AbsSeekBar(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mScaledTouchSlop = android.view.ViewConfiguration.get(context).getScaledTouchSlop();
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        boolean themeHasThumb = a.hasAttr(Attrs.thumb);
        Drawable thumb = a.getDrawableAttr(Attrs.thumb);
        if (thumb == null && !themeHasThumb) thumb = defaultThumb(context);
        mThumbTint = a.getColorStateListAttr(Attrs.thumbTint);
        mThumbTintMode = tintMode(a.getIntAttr(Attrs.thumbTintMode, -1));
        setThumb(thumb);
        if (a.hasAttr(Attrs.thumbOffset)) setThumbOffset(a.getDimensionPixelSizeAttr(Attrs.thumbOffset, mThumbOffset));
        mSplitTrack = a.getBooleanAttr(Attrs.splitTrack, false);
        mTickMarkTint = a.getColorStateListAttr(Attrs.tickMarkTint);
        mTickMarkTintMode = tintMode(a.getIntAttr(Attrs.tickMarkTintMode, -1));
        setTickMark(a.getDrawableAttr(Attrs.tickMark));
        a.recycle();
        if (getProgressDrawable() == null && !isIndeterminate()) {
            Drawable track = defaultTrack(context);
            if (track != null) setProgressDrawable(track);
        }
        updateKeyIncrement();
    }

    /** The thumb drawn when the theme names none; null for none. */
    Drawable defaultThumb(Context context) {
        return null;
    }

    /** The track drawn when the theme names none; null for none. */
    Drawable defaultTrack(Context context) {
        return null;
    }

    /** android:tintMode's enum values (attrs.xml) to a PorterDuff mode; null when unset. */
    static PorterDuff.Mode tintMode(int value) {
        switch (value) {
            case 3: return PorterDuff.Mode.SRC_OVER;
            case 5: return PorterDuff.Mode.SRC_IN;
            case 9: return PorterDuff.Mode.SRC_ATOP;
            case 14: return PorterDuff.Mode.MULTIPLY;
            case 15: return PorterDuff.Mode.SCREEN;
            case 16: return PorterDuff.Mode.ADD;
            default: return null;
        }
    }

    // ---------------------------------------------------------------- thumb

    /** Sets the thumb; its offset becomes half its width, so its center follows the track. */
    public void setThumb(Drawable thumb) {
        if (mThumb == thumb) return;
        if (mThumb != null) {
            mThumb.setCallback(null);
            unscheduleDrawable(mThumb);
        }
        mThumb = thumb;
        if (thumb != null) {
            thumb.setCallback(this);
            mThumbOffset = thumb.getIntrinsicWidth() / 2;
            applyThumbTint();
            if (thumb.isStateful()) thumb.setState(getDrawableState());
        }
        requestLayout();
        invalidate();
    }

    public Drawable getThumb() {
        return mThumb;
    }

    public void setThumbTintList(ColorStateList tint) {
        mThumbTint = tint;
        applyThumbTint();
    }

    public ColorStateList getThumbTintList() {
        return mThumbTint;
    }

    public void setThumbTintMode(PorterDuff.Mode tintMode) {
        mThumbTintMode = tintMode;
        applyThumbTint();
    }

    public PorterDuff.Mode getThumbTintMode() {
        return mThumbTintMode;
    }

    /** Our drawables tint by PorterDuff mode only; a blend mode leaves the tint mode as it is. */
    public void setThumbTintBlendMode(BlendMode blendMode) {}

    public BlendMode getThumbTintBlendMode() {
        return null;
    }

    private void applyThumbTint() {
        if (mThumb == null) return;
        if (mThumbTint != null) mThumb.setTintList(mThumbTint);
        if (mThumbTintMode != null) mThumb.setTintMode(mThumbTintMode);
        if (mThumb.isStateful()) mThumb.setState(getDrawableState());
        invalidate();
    }

    public int getThumbOffset() {
        return mThumbOffset;
    }

    public void setThumbOffset(int thumbOffset) {
        mThumbOffset = thumbOffset;
        invalidate();
    }

    public void setSplitTrack(boolean splitTrack) {
        mSplitTrack = splitTrack;
        invalidate();
    }

    public boolean getSplitTrack() {
        return mSplitTrack;
    }

    // ---------------------------------------------------------------- tick marks

    /** A drawable drawn at every whole progress value (when there are 2 to width / 2 of them). */
    public void setTickMark(Drawable tickMark) {
        if (mTickMark == tickMark) return;
        if (mTickMark != null) mTickMark.setCallback(null);
        mTickMark = tickMark;
        if (tickMark != null) {
            tickMark.setCallback(this);
            if (mTickMarkTint != null) tickMark.setTintList(mTickMarkTint);
            if (mTickMarkTintMode != null) tickMark.setTintMode(mTickMarkTintMode);
            if (tickMark.isStateful()) tickMark.setState(getDrawableState());
        }
        invalidate();
    }

    public Drawable getTickMark() {
        return mTickMark;
    }

    public void setTickMarkTintList(ColorStateList tint) {
        mTickMarkTint = tint;
        if (mTickMark != null && tint != null) mTickMark.setTintList(tint);
        invalidate();
    }

    public ColorStateList getTickMarkTintList() {
        return mTickMarkTint;
    }

    public void setTickMarkTintMode(PorterDuff.Mode tintMode) {
        mTickMarkTintMode = tintMode;
        if (mTickMark != null && tintMode != null) mTickMark.setTintMode(tintMode);
        invalidate();
    }

    public PorterDuff.Mode getTickMarkTintMode() {
        return mTickMarkTintMode;
    }

    /** As setThumbTintBlendMode: the tint mode is left as it is. */
    public void setTickMarkTintBlendMode(BlendMode blendMode) {}

    public BlendMode getTickMarkTintBlendMode() {
        return null;
    }

    // ---------------------------------------------------------------- range and keys

    public void setKeyProgressIncrement(int increment) {
        mKeyProgressIncrement = increment < 0 ? -increment : increment;
    }

    public int getKeyProgressIncrement() {
        return mKeyProgressIncrement;
    }

    @Override
    public synchronized void setMin(int min) {
        super.setMin(min);
        updateKeyIncrement();
    }

    @Override
    public synchronized void setMax(int max) {
        super.setMax(max);
        updateKeyIncrement();
    }

    /** As Android: a step of range / 20 unless the increment set already gives at most 20 steps. */
    private void updateKeyIncrement() {
        int range = getMax() - getMin();
        if (mKeyProgressIncrement == 0 || range / mKeyProgressIncrement > KEY_STEPS) {
            setKeyProgressIncrement(Math.max(1, Math.round((float) range / KEY_STEPS)));
        }
    }

    @Override
    void onProgressRefresh(float scale, boolean fromUser, int progress) {
        super.onProgressRefresh(scale, fromUser, progress);
        invalidate();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (isEnabled() && mIsUserSeekable) {
            int increment = mKeyProgressIncrement;
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KEYCODE_MINUS:
                    increment = -increment;
                    // fall through
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KEYCODE_PLUS:
                case KEYCODE_EQUALS:
                    if (setProgressInternal(getProgress() + increment, true)) {
                        onKeyChange();
                    }
                    return true;  // consumed at either end too, as Android: focus stays here
                default:
                    break;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    /** Called after an arrow key changed the progress. */
    void onKeyChange() {}

    // ---------------------------------------------------------------- measure and layout

    @Override
    protected synchronized void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        Drawable d = getCurrentDrawable();
        int thumbHeight = mThumb == null ? 0 : mThumb.getIntrinsicHeight();
        int dw = 0;
        int dh = 0;
        if (d != null) {
            dw = Math.max(getMinWidth(), Math.min(getMaxWidth(), d.getIntrinsicWidth()));
            dh = Math.max(getMinHeight(), Math.min(getMaxHeight(), d.getIntrinsicHeight()));
            dh = Math.max(thumbHeight, dh);
        }
        dw += getPaddingLeft() + getPaddingRight();
        dh += getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(resolveSizeAndState(Math.max(dw, getSuggestedMinimumWidth()), widthMeasureSpec, 0),
                resolveSizeAndState(Math.max(dh, getSuggestedMinimumHeight()), heightMeasureSpec, 0));
    }

    /**
     * Places the track (centered, at most maxHeight tall) and the thumb (centered on the track)
     * in the content box. Track bounds are relative to the content box's top-left corner, thumb
     * bounds to (paddingLeft - thumbOffset, paddingTop), as Android's.
     */
    private void updateThumbAndTrackPos(int w, int h) {
        int paddedHeight = h - getPaddingTop() - getPaddingBottom();
        Drawable track = getCurrentDrawable();
        int trackHeight = Math.min(getMaxHeight(), paddedHeight);
        int thumbHeight = mThumb == null ? 0 : mThumb.getIntrinsicHeight();
        int trackOffset;
        int thumbOffset;
        if (thumbHeight > trackHeight) {
            int offsetHeight = (paddedHeight - thumbHeight) / 2;
            trackOffset = offsetHeight + (thumbHeight - trackHeight) / 2;
            thumbOffset = offsetHeight;
        } else {
            trackOffset = (paddedHeight - trackHeight) / 2;
            thumbOffset = trackOffset + (trackHeight - thumbHeight) / 2;
        }
        if (track != null) {
            int trackWidth = w - getPaddingRight() - getPaddingLeft();
            track.setBounds(0, trackOffset, trackWidth, trackOffset + trackHeight);
        }
        if (mThumb != null) setThumbPos(w, mThumb, getScale(), thumbOffset);
    }

    private void setThumbPos(int w, Drawable thumb, float scale, int top) {
        int available = w - getPaddingLeft() - getPaddingRight();
        int thumbWidth = thumb.getIntrinsicWidth();
        int thumbHeight = thumb.getIntrinsicHeight();
        if (thumbWidth < 0) thumbWidth = 0;
        if (thumbHeight < 0) thumbHeight = 0;
        available -= thumbWidth;
        available += mThumbOffset * 2;  // the thumb may run over the padding by its offset
        int left = (int) (scale * available + 0.5f);
        thumb.setBounds(left, top, left + thumbWidth, top + thumbHeight);
    }

    // ---------------------------------------------------------------- draw

    @Override
    protected synchronized void onDraw(Canvas canvas) {
        updateThumbAndTrackPos(getWidth(), getHeight());
        drawTrack(canvas);
        drawTickMarks(canvas);
        drawThumb(canvas);
    }

    void drawTrack(Canvas canvas) {
        Drawable track = getCurrentDrawable();
        if (track == null) return;
        int save = canvas.save();
        if (mSplitTrack && mThumb != null) {
            Rect gap = mTempRect;
            gap.set(mThumb.getBounds());
            gap.offset(getPaddingLeft() - mThumbOffset, getPaddingTop());
            Insets insets = mThumb.getOpticalInsets();
            gap.left += insets.left;
            gap.top += insets.top;
            gap.right -= insets.right;
            gap.bottom -= insets.bottom;
            canvas.clipOutRect(gap);
        }
        canvas.translate(getPaddingLeft(), getPaddingTop());
        track.draw(canvas);
        canvas.restoreToCount(save);
    }

    void drawTickMarks(Canvas canvas) {
        if (mTickMark == null) return;
        int count = getMax() - getMin();
        if (count <= 1) return;
        float spacing = (getWidth() - getPaddingLeft() - getPaddingRight()) / (float) count;
        if (spacing < 2) return;
        int w = mTickMark.getIntrinsicWidth();
        int h = mTickMark.getIntrinsicHeight();
        int halfW = w >= 0 ? w / 2 : 1;
        int halfH = h >= 0 ? h / 2 : 1;
        mTickMark.setBounds(-halfW, -halfH, halfW, halfH);
        int save = canvas.save();
        canvas.translate(getPaddingLeft(), getHeight() / 2f);
        for (int i = 0; i <= count; i++) {
            mTickMark.draw(canvas);
            canvas.translate(spacing, 0);
        }
        canvas.restoreToCount(save);
    }

    void drawThumb(Canvas canvas) {
        if (mThumb == null) return;
        int save = canvas.save();
        canvas.translate(getPaddingLeft() - mThumbOffset, getPaddingTop());
        mThumb.draw(canvas);
        canvas.restoreToCount(save);
    }

    // ---------------------------------------------------------------- touch

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!mIsUserSeekable || !isEnabled()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (isInScrollingContainer()) {
                    mTouchDownX = event.getX();  // a drag starts once the touch passes the slop
                } else {
                    startDrag(event);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (mIsDragging) {
                    trackTouchEvent(event);
                } else if (Math.abs(event.getX() - mTouchDownX) > mScaledTouchSlop) {
                    startDrag(event);
                }
                break;
            case MotionEvent.ACTION_UP:
                if (mIsDragging) {
                    trackTouchEvent(event);
                    onStopTrackingTouch();
                    setPressed(false);
                } else {
                    // A tap: one step of tracking, so the listener sees start, change, stop.
                    onStartTrackingTouch();
                    trackTouchEvent(event);
                    onStopTrackingTouch();
                }
                invalidate();
                break;
            case MotionEvent.ACTION_CANCEL:
                if (mIsDragging) {
                    onStopTrackingTouch();
                    setPressed(false);
                }
                invalidate();
                break;
            default:
                break;
        }
        return true;
    }

    private boolean isInScrollingContainer() {
        ViewParent p = getParent();
        while (p instanceof android.view.ViewGroup) {
            if (((android.view.ViewGroup) p).shouldDelayChildPressedState()) return true;
            p = p.getParent();
        }
        return false;
    }

    private void startDrag(MotionEvent event) {
        setPressed(true);
        mTouchThumbOffset = 0;
        if (mThumb != null) {
            invalidate();
            // A press on the thumb keeps the thumb where it is under the finger: no jump.
            Rect b = mThumb.getBounds();
            float left = b.left + getPaddingLeft() - mThumbOffset;
            float x = event.getX();
            if (x >= left && x <= left + b.width()) {
                mTouchThumbOffset = (left + b.width() / 2f) - x;
            }
        }
        onStartTrackingTouch();
        trackTouchEvent(event);
        ViewParent parent = getParent();
        if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
    }

    private void trackTouchEvent(MotionEvent event) {
        float x = event.getX() + mTouchThumbOffset;
        int width = getWidth();
        int available = width - getPaddingLeft() - getPaddingRight();
        float scale;
        if (x < getPaddingLeft() || available <= 0) {
            scale = 0f;
        } else if (x > width - getPaddingRight()) {
            scale = 1f;
        } else {
            scale = (x - getPaddingLeft()) / available;
        }
        int range = getMax() - getMin();
        float progress = mTouchProgressOffset + scale * range + getMin();
        setHotspot(event.getX(), event.getY());
        setProgressInternal(Math.round(progress), true);
    }

    private void setHotspot(float x, float y) {
        Drawable bg = getBackground();
        if (bg != null) bg.setHotspot(x, y);
    }

    /** The user started a drag or a tap. */
    void onStartTrackingTouch() {
        mIsDragging = true;
    }

    /** The user ended a drag or a tap. */
    void onStopTrackingTouch() {
        mIsDragging = false;
    }

    // ---------------------------------------------------------------- state

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        int[] state = getDrawableState();
        boolean changed = false;
        if (mThumb != null && mThumb.isStateful()) changed |= mThumb.setState(state);
        if (mTickMark != null && mTickMark.isStateful()) changed |= mTickMark.setState(state);
        if (changed) invalidate();
    }

    @Override
    public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (mThumb != null) mThumb.jumpToCurrentState();
        if (mTickMark != null) mTickMark.jumpToCurrentState();
    }

    @Override
    protected boolean verifyDrawable(Drawable who) {
        return who == mThumb || who == mTickMark || super.verifyDrawable(who);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return AbsSeekBar.class.getName();
    }
}
