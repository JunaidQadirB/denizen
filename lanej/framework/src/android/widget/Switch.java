package android.widget;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.ViewParent;

/**
 * A two-state toggle: a thumb that slides along a track at the view's end, after the text.
 * A click toggles it (animating the thumb); dragging the thumb moves it, and releasing it
 * settles on the nearer side or the side a fling points to. With showText the thumb carries
 * textOn or textOff. Without thumb and track drawables from the theme, it draws a Material
 * disc and bar in the theme's control colors.
 */
public class Switch extends CompoundButton {
    private static final int[] ATTRS = sorted(Attrs.thumb, Attrs.track, Attrs.textOn, Attrs.textOff,
            Attrs.showText, Attrs.switchMinWidth, Attrs.switchPadding, Attrs.thumbTextPadding,
            Attrs.switchTextAppearance, Attrs.splitTrack, Attrs.thumbTint, Attrs.thumbTintMode,
            Attrs.trackTint, Attrs.trackTintMode);
    private static final int[] APPEARANCE_ATTRS = sorted(Attrs.textSize, Attrs.textColor, Attrs.textStyle,
            Attrs.fontFamily, Attrs.textAllCaps);
    private static final int THUMB_ANIMATION_MS = 250;

    private static final int TOUCH_MODE_IDLE = 0;
    private static final int TOUCH_MODE_DOWN = 1;
    private static final int TOUCH_MODE_DRAGGING = 2;

    private Drawable mThumbDrawable;
    private ColorStateList mThumbTint;
    private PorterDuff.Mode mThumbTintMode;
    private Drawable mTrackDrawable;
    private ColorStateList mTrackTint;
    private PorterDuff.Mode mTrackTintMode;
    private CharSequence mTextOn;
    private CharSequence mTextOff;
    private boolean mShowText;
    private int mSwitchMinWidth;
    private int mSwitchPadding;
    private int mThumbTextPadding;
    private boolean mSplitTrack;
    private boolean mTextAllCaps;

    private TextPaint mTextPaint;
    private ColorStateList mTextColors;

    // Measured and laid out: the switch box at the view's end, and the thumb's travel.
    private int mSwitchWidth;
    private int mSwitchHeight;
    private int mThumbWidth;
    private int mSwitchLeft;
    private int mSwitchTop;
    private int mSwitchRight;
    private int mSwitchBottom;
    /** 0 at the off side, 1 at the on side. */
    private float mThumbPosition;
    private ValueAnimator mPositionAnimator;

    private int mTouchMode;
    private int mTouchSlop;
    private int mMinFlingVelocity;
    private float mTouchX;
    private float mTouchY;
    private VelocityTracker mVelocityTracker;
    private final Rect mTempRect = new Rect();

    public Switch(Context context) {
        this(context, null);
    }

    public Switch(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.switchStyle);
    }

    public Switch(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public Switch(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        mTextPaint.setTextSize(getTextSize());
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mThumbTint = a.getColorStateListAttr(Attrs.thumbTint);
        mThumbTintMode = AbsSeekBar.tintMode(a.getIntAttr(Attrs.thumbTintMode, -1));
        mTrackTint = a.getColorStateListAttr(Attrs.trackTint);
        mTrackTintMode = AbsSeekBar.tintMode(a.getIntAttr(Attrs.trackTintMode, -1));
        Drawable thumb = a.getDrawableAttr(Attrs.thumb);
        Drawable track = a.getDrawableAttr(Attrs.track);
        if (thumb == null && !a.hasAttr(Attrs.thumb)) thumb = new WidgetDefaults.SwitchThumb(context);
        if (track == null && !a.hasAttr(Attrs.track)) track = new WidgetDefaults.SwitchTrack(context);
        setThumbDrawable(thumb);
        setTrackDrawable(track);
        mTextOn = a.getTextAttr(Attrs.textOn);
        mTextOff = a.getTextAttr(Attrs.textOff);
        mShowText = a.getBooleanAttr(Attrs.showText, true);
        mSwitchMinWidth = a.getDimensionPixelSizeAttr(Attrs.switchMinWidth, 0);
        mSwitchPadding = a.getDimensionPixelSizeAttr(Attrs.switchPadding, 0);
        mThumbTextPadding = a.getDimensionPixelSizeAttr(Attrs.thumbTextPadding, 0);
        mSplitTrack = a.getBooleanAttr(Attrs.splitTrack, false);
        int appearance = a.getResourceIdAttr(Attrs.switchTextAppearance, 0);
        a.recycle();
        if (appearance != 0) setSwitchTextAppearance(context, appearance);

        ViewConfiguration config = ViewConfiguration.get(context);
        mTouchSlop = config.getScaledTouchSlop();
        mMinFlingVelocity = config.getScaledMinimumFlingVelocity();
        mThumbPosition = isChecked() ? 1 : 0;
        refreshDrawableState();
        setChecked(isChecked());
    }

    // ---------------------------------------------------------------- text on the thumb

    /** Sets the thumb text's size, color, style and caps from a TextAppearance style. */
    public void setSwitchTextAppearance(Context context, int resid) {
        TypedArray ap = context.getTheme().obtainStyledAttributes(resid, APPEARANCE_ATTRS);
        ColorStateList colors = ap.getColorStateListAttr(Attrs.textColor);
        if (colors != null) mTextColors = colors;
        float size = ap.getDimensionAttr(Attrs.textSize, 0);
        if (size > 0 && size != mTextPaint.getTextSize()) mTextPaint.setTextSize(size);
        String family = ap.getStringAttr(Attrs.fontFamily);
        int style = ap.getIntAttr(Attrs.textStyle, Typeface.NORMAL);
        setSwitchTypeface(family != null ? Typeface.create(family, style) : Typeface.defaultFromStyle(style));
        mTextAllCaps = ap.getBooleanAttr(Attrs.textAllCaps, false);
        ap.recycle();
        requestLayout();
        invalidate();
    }

    public void setSwitchTypeface(Typeface tf, int style) {
        setSwitchTypeface(Typeface.create(tf, style));
    }

    public void setSwitchTypeface(Typeface tf) {
        if (mTextPaint.getTypeface() != tf) {
            mTextPaint.setTypeface(tf);
            requestLayout();
            invalidate();
        }
    }

    public CharSequence getTextOn() { return mTextOn; }

    public void setTextOn(CharSequence textOn) {
        mTextOn = textOn;
        requestLayout();
        invalidate();
    }

    public CharSequence getTextOff() { return mTextOff; }

    public void setTextOff(CharSequence textOff) {
        mTextOff = textOff;
        requestLayout();
        invalidate();
    }

    public void setShowText(boolean showText) {
        if (mShowText != showText) {
            mShowText = showText;
            requestLayout();
        }
    }

    public boolean getShowText() { return mShowText; }

    private String thumbText(CharSequence text) {
        if (text == null) return "";
        String s = text.toString();
        return mTextAllCaps ? s.toUpperCase(java.util.Locale.getDefault()) : s;
    }

    private int thumbTextWidth(CharSequence text) {
        String s = thumbText(text);
        return s.isEmpty() ? 0 : (int) Math.ceil(mTextPaint.measureText(s));
    }

    // ---------------------------------------------------------------- sizes

    public void setSwitchPadding(int pixels) {
        mSwitchPadding = pixels;
        requestLayout();
    }

    public int getSwitchPadding() { return mSwitchPadding; }

    public void setSwitchMinWidth(int pixels) {
        mSwitchMinWidth = pixels;
        requestLayout();
    }

    public int getSwitchMinWidth() { return mSwitchMinWidth; }

    public void setThumbTextPadding(int pixels) {
        mThumbTextPadding = pixels;
        requestLayout();
    }

    public int getThumbTextPadding() { return mThumbTextPadding; }

    // ---------------------------------------------------------------- drawables

    public void setTrackDrawable(Drawable track) {
        if (mTrackDrawable != null) mTrackDrawable.setCallback(null);
        mTrackDrawable = track;
        if (track != null) {
            track.setCallback(this);
            applyTint(track, mTrackTint, mTrackTintMode);
        }
        requestLayout();
    }

    public void setTrackResource(int resId) {
        setTrackDrawable(resId == 0 ? null : getContext().getDrawable(resId));
    }

    public Drawable getTrackDrawable() { return mTrackDrawable; }

    public void setTrackTintList(ColorStateList tint) {
        mTrackTint = tint;
        applyTint(mTrackDrawable, mTrackTint, mTrackTintMode);
    }

    public ColorStateList getTrackTintList() { return mTrackTint; }

    public void setTrackTintMode(PorterDuff.Mode tintMode) {
        mTrackTintMode = tintMode;
        applyTint(mTrackDrawable, mTrackTint, mTrackTintMode);
    }

    public PorterDuff.Mode getTrackTintMode() { return mTrackTintMode; }

    /** Our drawables tint by PorterDuff mode only; a blend mode leaves the tint mode as it is. */
    public void setTrackTintBlendMode(BlendMode blendMode) {}

    public BlendMode getTrackTintBlendMode() { return null; }

    public void setThumbDrawable(Drawable thumb) {
        if (mThumbDrawable != null) mThumbDrawable.setCallback(null);
        mThumbDrawable = thumb;
        if (thumb != null) {
            thumb.setCallback(this);
            applyTint(thumb, mThumbTint, mThumbTintMode);
        }
        requestLayout();
    }

    public void setThumbResource(int resId) {
        setThumbDrawable(resId == 0 ? null : getContext().getDrawable(resId));
    }

    public Drawable getThumbDrawable() { return mThumbDrawable; }

    public void setThumbTintList(ColorStateList tint) {
        mThumbTint = tint;
        applyTint(mThumbDrawable, mThumbTint, mThumbTintMode);
    }

    public ColorStateList getThumbTintList() { return mThumbTint; }

    public void setThumbTintMode(PorterDuff.Mode tintMode) {
        mThumbTintMode = tintMode;
        applyTint(mThumbDrawable, mThumbTint, mThumbTintMode);
    }

    public PorterDuff.Mode getThumbTintMode() { return mThumbTintMode; }

    /** As setTrackTintBlendMode: the tint mode is left as it is. */
    public void setThumbTintBlendMode(BlendMode blendMode) {}

    public BlendMode getThumbTintBlendMode() { return null; }

    private void applyTint(Drawable d, ColorStateList tint, PorterDuff.Mode mode) {
        if (d == null) return;
        if (tint != null) d.setTintList(tint);
        if (mode != null) d.setTintMode(mode);
        if (d.isStateful()) d.setState(getDrawableState());
        invalidate();
    }

    public void setSplitTrack(boolean splitTrack) {
        mSplitTrack = splitTrack;
        invalidate();
    }

    public boolean getSplitTrack() { return mSplitTrack; }

    // ---------------------------------------------------------------- measure and layout

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        Rect padding = mTempRect;
        int thumbWidth = 0;
        int thumbHeight = 0;
        if (mThumbDrawable != null) {
            mThumbDrawable.getPadding(padding);
            thumbWidth = Math.max(0, mThumbDrawable.getIntrinsicWidth() - padding.left - padding.right);
            thumbHeight = Math.max(0, mThumbDrawable.getIntrinsicHeight());
        }
        int maxTextWidth = mShowText
                ? Math.max(thumbTextWidth(mTextOn), thumbTextWidth(mTextOff)) + mThumbTextPadding * 2 : 0;
        mThumbWidth = Math.max(maxTextWidth, thumbWidth);

        int trackHeight = 0;
        if (mTrackDrawable != null) {
            mTrackDrawable.getPadding(padding);
            trackHeight = Math.max(0, mTrackDrawable.getIntrinsicHeight());
        } else {
            padding.setEmpty();
        }
        int paddingLeft = padding.left;
        int paddingRight = padding.right;
        if (mThumbDrawable != null) {
            Insets inset = mThumbDrawable.getOpticalInsets();
            paddingLeft = Math.max(paddingLeft, inset.left);
            paddingRight = Math.max(paddingRight, inset.right);
        }
        mSwitchWidth = Math.max(mSwitchMinWidth, 2 * mThumbWidth + paddingLeft + paddingRight);
        mSwitchHeight = Math.max(trackHeight, thumbHeight);

        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (getMeasuredHeight() < mSwitchHeight) {
            setMeasuredDimension(getMeasuredWidthAndState(), mSwitchHeight);
        }
    }

    /** The text stops before the switch, and a gap of switchPadding when there is text. */
    @Override
    int extraRightPadding() {
        int pad = mSwitchWidth;
        if (!TextUtils.isEmpty(getText())) pad += mSwitchPadding;
        return pad;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int opticalInsetLeft = 0;
        int opticalInsetRight = 0;
        if (mThumbDrawable != null) {
            Rect trackPadding = mTempRect;
            if (mTrackDrawable != null) mTrackDrawable.getPadding(trackPadding);
            else trackPadding.setEmpty();
            Insets insets = mThumbDrawable.getOpticalInsets();
            opticalInsetLeft = Math.max(0, insets.left - trackPadding.left);
            opticalInsetRight = Math.max(0, insets.right - trackPadding.right);
        }
        mSwitchRight = getWidth() - getPaddingRight() - opticalInsetRight;
        mSwitchLeft = mSwitchRight - mSwitchWidth + opticalInsetLeft + opticalInsetRight;
        switch (getGravity() & Gravity.VERTICAL_GRAVITY_MASK) {
            case Gravity.CENTER_VERTICAL:
                mSwitchTop = (getPaddingTop() + getHeight() - getPaddingBottom()) / 2 - mSwitchHeight / 2;
                break;
            case Gravity.BOTTOM:
                mSwitchTop = getHeight() - getPaddingBottom() - mSwitchHeight;
                break;
            default:
                mSwitchTop = getPaddingTop();
                break;
        }
        mSwitchBottom = mSwitchTop + mSwitchHeight;
    }

    // ---------------------------------------------------------------- draw

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Rect padding = mTempRect;
        int thumbInitialLeft = mSwitchLeft + getThumbOffset();
        Insets thumbInsets = mThumbDrawable != null ? mThumbDrawable.getOpticalInsets() : Insets.NONE;
        if (mTrackDrawable != null) {
            mTrackDrawable.getPadding(padding);
            thumbInitialLeft += padding.left;
            int trackLeft = mSwitchLeft;
            int trackTop = mSwitchTop;
            int trackRight = mSwitchRight;
            int trackBottom = mSwitchBottom;
            if (thumbInsets.left > padding.left) trackLeft += thumbInsets.left - padding.left;
            if (thumbInsets.top > padding.top) trackTop += thumbInsets.top - padding.top;
            if (thumbInsets.right > padding.right) trackRight -= thumbInsets.right - padding.right;
            if (thumbInsets.bottom > padding.bottom) trackBottom -= thumbInsets.bottom - padding.bottom;
            mTrackDrawable.setBounds(trackLeft, trackTop, trackRight, trackBottom);
        }
        if (mThumbDrawable != null) {
            mThumbDrawable.getPadding(padding);
            int thumbLeft = thumbInitialLeft - padding.left;
            int thumbRight = thumbInitialLeft + mThumbWidth + padding.right;
            mThumbDrawable.setBounds(thumbLeft, mSwitchTop, thumbRight, mSwitchBottom);
        }

        if (mTrackDrawable != null) {
            int save = canvas.save();
            if (mSplitTrack && mThumbDrawable != null) {
                Rect gap = new Rect(mThumbDrawable.getBounds());
                gap.left += thumbInsets.left;
                gap.top += thumbInsets.top;
                gap.right -= thumbInsets.right;
                gap.bottom -= thumbInsets.bottom;
                canvas.clipOutRect(gap);
            }
            mTrackDrawable.draw(canvas);
            canvas.restoreToCount(save);
        }
        if (mThumbDrawable != null) mThumbDrawable.draw(canvas);

        if (mShowText) {
            String text = thumbText(getTargetCheckedState() ? mTextOn : mTextOff);
            if (!text.isEmpty()) {
                int color = mTextColors != null
                        ? mTextColors.getColorForState(getDrawableState(), mTextColors.getDefaultColor())
                        : getCurrentTextColor();
                mTextPaint.setColor(color);
                Rect thumb = mThumbDrawable != null ? mThumbDrawable.getBounds()
                        : new Rect(thumbInitialLeft, mSwitchTop, thumbInitialLeft + mThumbWidth, mSwitchBottom);
                Paint.FontMetrics fm = mTextPaint.getFontMetrics();
                float x = thumb.exactCenterX() - mTextPaint.measureText(text) / 2;
                float y = thumb.exactCenterY() - (fm.ascent + fm.descent) / 2;
                canvas.drawText(text, x, y, mTextPaint);
            }
        }
    }

    /** How far the thumb sits from the off side, in pixels. */
    private int getThumbOffset() {
        return (int) (mThumbPosition * getThumbScrollRange() + 0.5f);
    }

    private int getThumbScrollRange() {
        if (mTrackDrawable == null) return 0;
        Rect padding = mTempRect;
        mTrackDrawable.getPadding(padding);
        Insets insets = mThumbDrawable != null ? mThumbDrawable.getOpticalInsets() : Insets.NONE;
        return mSwitchWidth - mThumbWidth - padding.left - padding.right - insets.left - insets.right;
    }

    private void setThumbPosition(float position) {
        mThumbPosition = position;
        invalidate();
    }

    private boolean getTargetCheckedState() {
        return mThumbPosition > 0.5f;
    }

    // ---------------------------------------------------------------- checked state

    @Override
    public void setChecked(boolean checked) {
        super.setChecked(checked);
        // The listener may have changed the state back: follow what it is now.
        boolean target = isChecked();
        if (mTextPaint == null) return;  // still in CompoundButton's constructor
        if (isAttachedToWindow() && isLaidOut() && getWidth() > 0) {
            animateThumbTo(target);
        } else {
            cancelPositionAnimator();
            setThumbPosition(target ? 1 : 0);
        }
    }

    private void animateThumbTo(boolean checked) {
        float target = checked ? 1 : 0;
        cancelPositionAnimator();
        if (mThumbPosition == target) return;
        ValueAnimator animator = ValueAnimator.ofFloat(mThumbPosition, target);
        animator.setDuration(THUMB_ANIMATION_MS);
        animator.addUpdateListener(a -> setThumbPosition((Float) a.getAnimatedValue()));
        mPositionAnimator = animator;
        animator.start();
    }

    private void cancelPositionAnimator() {
        if (mPositionAnimator != null) {
            mPositionAnimator.cancel();
            mPositionAnimator = null;
        }
    }

    // ---------------------------------------------------------------- touch

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (mVelocityTracker == null) mVelocityTracker = VelocityTracker.obtain();
        mVelocityTracker.addMovement(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                float x = ev.getX();
                float y = ev.getY();
                if (isEnabled() && hitThumb(x, y)) {
                    mTouchMode = TOUCH_MODE_DOWN;
                    mTouchX = x;
                    mTouchY = y;
                }
                break;
            }
            case MotionEvent.ACTION_MOVE:
                if (mTouchMode == TOUCH_MODE_DOWN) {
                    float x = ev.getX();
                    float y = ev.getY();
                    if (Math.abs(x - mTouchX) > mTouchSlop || Math.abs(y - mTouchY) > mTouchSlop) {
                        mTouchMode = TOUCH_MODE_DRAGGING;
                        ViewParent parent = getParent();
                        if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
                        mTouchX = x;
                        mTouchY = y;
                        return true;
                    }
                } else if (mTouchMode == TOUCH_MODE_DRAGGING) {
                    float x = ev.getX();
                    int range = getThumbScrollRange();
                    float offset = x - mTouchX;
                    float delta = range != 0 ? offset / range : (offset > 0 ? 1 : -1);
                    float position = Math.max(0f, Math.min(1f, mThumbPosition + delta));
                    if (position != mThumbPosition) {
                        mTouchX = x;
                        setThumbPosition(position);
                    }
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mTouchMode == TOUCH_MODE_DRAGGING) {
                    stopDrag(ev);
                    super.onTouchEvent(ev);  // the press ends; no click, the cancel above saw to that
                    return true;
                }
                mTouchMode = TOUCH_MODE_IDLE;
                mVelocityTracker.clear();
                break;
            default:
                break;
        }
        return super.onTouchEvent(ev);
    }

    /** Whether a point is on the thumb, widened by the touch slop. */
    private boolean hitThumb(float x, float y) {
        if (mThumbDrawable == null) return false;
        int thumbOffset = getThumbOffset();
        mThumbDrawable.getPadding(mTempRect);
        int top = mSwitchTop - mTouchSlop;
        int left = mSwitchLeft + thumbOffset - mTouchSlop;
        int right = left + mThumbWidth + mTempRect.left + mTempRect.right + mTouchSlop;
        int bottom = mSwitchBottom + mTouchSlop;
        return x > left && x < right && y > top && y < bottom;
    }

    private void stopDrag(MotionEvent ev) {
        mTouchMode = TOUCH_MODE_IDLE;
        boolean commit = ev.getActionMasked() == MotionEvent.ACTION_UP && isEnabled();
        boolean oldState = isChecked();
        boolean newState;
        if (commit) {
            mVelocityTracker.computeCurrentVelocity(1000);
            float xvel = mVelocityTracker.getXVelocity();
            newState = Math.abs(xvel) > mMinFlingVelocity ? xvel > 0 : getTargetCheckedState();
        } else {
            newState = oldState;
        }
        if (newState != oldState) playSoundEffect(0);
        setChecked(newState);
        // Cancel the press so the UP that follows is not also a click.
        MotionEvent cancel = MotionEvent.obtain(ev);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        super.onTouchEvent(cancel);
        cancel.recycle();
        mVelocityTracker.clear();
    }

    // ---------------------------------------------------------------- state

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        int[] state = getDrawableState();
        boolean changed = false;
        if (mThumbDrawable != null && mThumbDrawable.isStateful()) changed |= mThumbDrawable.setState(state);
        if (mTrackDrawable != null && mTrackDrawable.isStateful()) changed |= mTrackDrawable.setState(state);
        if (changed) invalidate();
    }

    @Override
    public void drawableHotspotChanged(float x, float y) {
        super.drawableHotspotChanged(x, y);
        if (mThumbDrawable != null) mThumbDrawable.setHotspot(x, y);
        if (mTrackDrawable != null) mTrackDrawable.setHotspot(x, y);
    }

    @Override
    protected boolean verifyDrawable(Drawable who) {
        return who == mThumbDrawable || who == mTrackDrawable || super.verifyDrawable(who);
    }

    @Override
    public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (mThumbDrawable != null) mThumbDrawable.jumpToCurrentState();
        if (mTrackDrawable != null) mTrackDrawable.jumpToCurrentState();
        cancelPositionAnimator();
        setThumbPosition(isChecked() ? 1 : 0);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Switch.class.getName();
    }
}
