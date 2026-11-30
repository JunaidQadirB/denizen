package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import java.util.Locale;

/**
 * Picks a number from a range, drawn as Android's selector wheel: three rows
 * (previous, current, next) with two selection dividers around the middle.
 * Dragging moves the wheel a row at a time, tapping the top or bottom row
 * steps once, the mouse wheel and the up and down keys step too. With
 * displayedValues the rows show those strings instead of the numbers. When the
 * range holds more values than rows the wheel wraps past either end, as on
 * Android (setWrapSelectorWheel(false) turns that off). Typing a value is not
 * supported.
 */
public class NumberPicker extends LinearLayout {
    private static final int ROWS = 3;
    private static final int MIN_WIDTH_DP = 64;
    private static final int HEIGHT_DP = 180;
    private static final int DIVIDER_DISTANCE_DP = 48;
    private static final int DIVIDER_HEIGHT_DP = 2;
    private static final int TEXT_SIZE_SP = 18;
    private static final int[] THEME_ATTRS = sorted(Attrs.textColorPrimary, Attrs.colorControlNormal);

    /** Told when the value changes through the user or setValue's internal paths. */
    public interface OnValueChangeListener {
        void onValueChange(NumberPicker picker, int oldVal, int newVal);
    }

    /** Told when the wheel starts and stops moving. */
    public interface OnScrollListener {
        int SCROLL_STATE_IDLE = 0;
        int SCROLL_STATE_TOUCH_SCROLL = 1;
        int SCROLL_STATE_FLING = 2;

        void onScrollStateChange(NumberPicker view, int scrollState);
    }

    /** Turns a value into the text shown for it. */
    public interface Formatter {
        String format(int value);
    }

    private int mMinValue;
    private int mMaxValue;
    private int mValue;
    private String[] mDisplayedValues;
    private boolean mWrapSelectorWheel;
    private boolean mWrapPreferred = true;
    private Formatter mFormatter;
    private OnValueChangeListener mOnValueChangeListener;
    private OnScrollListener mOnScrollListener;
    private int mScrollState = OnScrollListener.SCROLL_STATE_IDLE;
    private final Paint mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mDividerPaint = new Paint();
    private int mDividerHeight;
    private final float mDensity;
    private float mDownY;
    private float mLastY;
    private boolean mDragging;
    private float mOffset;  // wheel offset in px, |mOffset| < one row while dragging, 0 at rest
    // Android's picker has this field (its text box); apps reach it by reflection to style it or
    // add filters. It is kept holding the current value's text; the wheel is what is drawn.
    private EditText mInputText;

    public NumberPicker(Context context) {
        this(context, null);
    }

    public NumberPicker(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public NumberPicker(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public NumberPicker(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mDensity = context.getResources().getDisplayMetrics().density;
        TypedArray t = context.getTheme().obtainStyledAttributes(THEME_ATTRS);
        mTextPaint.setColor(t.getColorAttr(Attrs.textColorPrimary, 0xDE000000));
        mDividerPaint.setColor(t.getColorAttr(Attrs.colorControlNormal, 0x8A000000));
        t.recycle();
        float scaled = context.getResources().getDisplayMetrics().scaledDensity;
        mTextPaint.setTextSize(TEXT_SIZE_SP * scaled);
        mTextPaint.setTextAlign(Paint.Align.CENTER);
        mDividerHeight = Math.round(DIVIDER_HEIGHT_DP * mDensity);
        setOrientation(VERTICAL);
        setFocusable(true);
        setClickable(true);
        setWillNotDraw(false);
        mInputText = new EditText(context);
        // Apps also find it as findViewById(android:id/numberpicker_input): a hidden child.
        int inputId = android.content.res.Resources.getSystem().getIdentifier("numberpicker_input", "id", "android");
        if (inputId != 0) mInputText.setId(inputId);
        mInputText.setVisibility(GONE);
        addView(mInputText);
    }

    // ---------------------------------------------------------------- values

    public int getValue() { return mValue; }

    public void setValue(int value) {
        setValueInternal(value, false);
    }

    public int getMinValue() { return mMinValue; }

    public void setMinValue(int minValue) {
        if (mMinValue == minValue) return;
        if (minValue < 0) throw new IllegalArgumentException("minValue must be >= 0");
        mMinValue = minValue;
        if (mMinValue > mValue) mValue = mMinValue;
        rangeChanged();
    }

    public int getMaxValue() { return mMaxValue; }

    public void setMaxValue(int maxValue) {
        if (mMaxValue == maxValue) return;
        if (maxValue < 0) throw new IllegalArgumentException("maxValue must be >= 0");
        mMaxValue = maxValue;
        if (mMaxValue < mValue) mValue = mMaxValue;
        rangeChanged();
    }

    private void rangeChanged() {
        updateWrapSelectorWheel();
        requestLayout();
        invalidate();
    }

    /** As on Android: the wheel wraps when wrapping is preferred and the range holds at least as many values as rows. */
    private void updateWrapSelectorWheel() {
        mWrapSelectorWheel = mWrapPreferred && mMaxValue - mMinValue >= ROWS;
    }

    public boolean getWrapSelectorWheel() { return mWrapSelectorWheel; }

    public void setWrapSelectorWheel(boolean wrapSelectorWheel) {
        mWrapPreferred = wrapSelectorWheel;
        updateWrapSelectorWheel();
        invalidate();
    }

    public String[] getDisplayedValues() { return mDisplayedValues; }

    public void setDisplayedValues(String[] displayedValues) {
        mDisplayedValues = displayedValues;
        requestLayout();
        invalidate();
    }

    public void setFormatter(Formatter formatter) {
        mFormatter = formatter;
        requestLayout();
        invalidate();
    }

    public void setOnValueChangedListener(OnValueChangeListener l) { mOnValueChangeListener = l; }
    public void setOnScrollListener(OnScrollListener l) { mOnScrollListener = l; }
    /** Holding a row does not repeat here, so the interval is unused. */
    public void setOnLongPressUpdateInterval(long intervalMillis) {}

    public void setTextColor(int color) {
        mTextPaint.setColor(color);
        invalidate();
    }

    public int getTextColor() { return mTextPaint.getColor(); }

    public void setTextSize(float size) {
        mTextPaint.setTextSize(size);
        requestLayout();
        invalidate();
    }

    public float getTextSize() { return mTextPaint.getTextSize(); }

    public void setSelectionDividerHeight(int height) {
        mDividerHeight = height;
        invalidate();
    }

    public int getSelectionDividerHeight() { return mDividerHeight; }

    /** The value's neighbour delta steps away, wrapped or clamped; Integer.MIN_VALUE past an unwrapped end. */
    private int valueAt(int delta) {
        int v = mValue + delta;
        if (v >= mMinValue && v <= mMaxValue) return v;
        if (!mWrapSelectorWheel) return Integer.MIN_VALUE;
        int range = mMaxValue - mMinValue + 1;
        return mMinValue + Math.floorMod(v - mMinValue, range);
    }

    private String label(int value) {
        if (mDisplayedValues != null) {
            int i = value - mMinValue;
            if (i >= 0 && i < mDisplayedValues.length) return mDisplayedValues[i];
        }
        return mFormatter != null ? mFormatter.format(value) : String.format(Locale.getDefault(), "%d", value);
    }

    private void setValueInternal(int value, boolean notify) {
        if (mWrapSelectorWheel) {
            int range = mMaxValue - mMinValue + 1;
            value = mMinValue + Math.floorMod(value - mMinValue, range);
        } else {
            value = Math.max(mMinValue, Math.min(mMaxValue, value));
        }
        int old = mValue;
        if (old == value) return;
        mValue = value;
        if (mInputText != null) mInputText.setText(String.valueOf(mValue));
        invalidate();
        if (notify && mOnValueChangeListener != null) mOnValueChangeListener.onValueChange(this, old, mValue);
    }

    /** One step down the range (increment false) or up it, as a tap on the top or bottom row does. */
    private boolean step(boolean increment) {
        int next = valueAt(increment ? 1 : -1);
        if (next == Integer.MIN_VALUE) return false;
        int old = mValue;
        mValue = next;
        invalidate();
        if (mOnValueChangeListener != null) mOnValueChangeListener.onValueChange(this, old, mValue);
        return true;
    }

    private void setScrollState(int state) {
        if (mScrollState == state) return;
        mScrollState = state;
        if (mOnScrollListener != null) mOnScrollListener.onScrollStateChange(this, state);
    }

    // ---------------------------------------------------------------- measure and draw

    private float widestLabel() {
        float w = 0;
        int count = mMaxValue - mMinValue + 1;
        if (count > 2000) return mTextPaint.measureText(label(mMaxValue));
        for (int v = mMinValue; v <= mMaxValue; v++) w = Math.max(w, mTextPaint.measureText(label(v)));
        return w;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int minWidth = Math.round(MIN_WIDTH_DP * mDensity);
        int wanted = Math.max(minWidth, Math.round(widestLabel() + 16 * mDensity)) + mPaddingLeft + mPaddingRight;
        int height = Math.round(HEIGHT_DP * mDensity) + mPaddingTop + mPaddingBottom;
        setMeasuredDimension(resolveSize(Math.max(wanted, getSuggestedMinimumWidth()), widthMeasureSpec),
                resolveSize(Math.max(height, getSuggestedMinimumHeight()), heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {}

    private float rowHeight() {
        return (getHeight() - mPaddingTop - mPaddingBottom) / (float) ROWS;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float row = rowHeight();
        float centerY = mPaddingTop + row * ROWS / 2f;
        float x = mPaddingLeft + (getWidth() - mPaddingLeft - mPaddingRight) / 2f;
        Paint.FontMetrics fm = mTextPaint.getFontMetrics();
        float baselineOffset = -(fm.ascent + fm.descent) / 2f;
        int save = canvas.save();
        canvas.clipRect(0, mPaddingTop, getWidth(), getHeight() - mPaddingBottom);
        for (int d = -2; d <= 2; d++) {
            int v = valueAt(d);
            if (v == Integer.MIN_VALUE) continue;
            float y = centerY + d * row + mOffset;
            canvas.drawText(label(v), x, y + baselineOffset, mTextPaint);
        }
        canvas.restoreToCount(save);
        float half = DIVIDER_DISTANCE_DP * mDensity / 2f;
        float top = centerY - half;
        canvas.drawRect(0, top - mDividerHeight, getWidth(), top, mDividerPaint);
        float bottom = centerY + half;
        canvas.drawRect(0, bottom, getWidth(), bottom + mDividerHeight, mDividerPaint);
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return isEnabled();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        float row = rowHeight();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownY = event.getY();
                mLastY = mDownY;
                mDragging = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float y = event.getY();
                if (!mDragging && Math.abs(y - mDownY) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
                    mDragging = true;
                    setScrollState(OnScrollListener.SCROLL_STATE_TOUCH_SCROLL);
                    mLastY = y;
                }
                if (mDragging) {
                    dragBy(y - mLastY, row);
                    mLastY = y;
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
                if (mDragging) {
                    mOffset = 0;
                    invalidate();
                    setScrollState(OnScrollListener.SCROLL_STATE_IDLE);
                } else {
                    float y = event.getY() - mPaddingTop;
                    if (y < row) step(false);
                    else if (y > 2 * row) step(true);
                    else performClick();
                }
                mDragging = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                mOffset = 0;
                mDragging = false;
                invalidate();
                setScrollState(OnScrollListener.SCROLL_STATE_IDLE);
                return true;
            default:
                return true;
        }
    }

    /** Moves the wheel by dy (down shows smaller values), stepping a value each time it passes half a row. */
    private void dragBy(float dy, float row) {
        mOffset += dy;
        while (mOffset > row / 2) {
            if (!step(false)) {
                mOffset = Math.min(mOffset, 0);
                break;
            }
            mOffset -= row;
        }
        while (mOffset < -row / 2) {
            if (!step(true)) {
                mOffset = Math.max(mOffset, 0);
                break;
            }
            mOffset += row;
        }
        if (valueAt(-1) == Integer.MIN_VALUE && mOffset > 0) mOffset = 0;
        if (valueAt(1) == Integer.MIN_VALUE && mOffset < 0) mOffset = 0;
        invalidate();
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (isEnabled() && event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
            float v = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
            if (v != 0) {
                step(v < 0);
                return true;
            }
        }
        return super.onGenericMotionEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (isEnabled() && (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN)) {
            step(keyCode == KeyEvent.KEYCODE_DPAD_DOWN);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return NumberPicker.class.getName();
    }
}
