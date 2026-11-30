package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import java.text.DateFormatSymbols;
import java.util.Calendar;
import java.util.Locale;

/**
 * Picks a time of day: an hour and a minute wheel, and AM/PM when not in 24-hour view.
 * Each wheel shows its value large in the accent color with the neighbours faded above
 * and below; click a neighbour (or the arrows), scroll the mouse wheel or drag to change
 * it. Both modes (clock and spinner) draw this picker.
 */
public class TimePicker extends FrameLayout {
    public static final int MODE_SPINNER = 1;
    public static final int MODE_CLOCK = 2;

    /** Told when the time changes. */
    public interface OnTimeChangedListener {
        void onTimeChanged(TimePicker view, int hourOfDay, int minute);
    }

    private final Wheel mHour;
    private final Wheel mMinute;
    private final LinearLayout mAmPm;
    private final TextView mAm;
    private final TextView mPm;
    private final int mAccent;
    private final int mTextColor;
    private int mHourOfDay;
    private int mMinuteValue;
    private boolean mIs24Hour;
    private OnTimeChangedListener mListener;

    public TimePicker(Context context) {
        this(context, null);
    }

    public TimePicker(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.timePickerStyle);
    }

    public TimePicker(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public TimePicker(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        float dp = getResources().getDisplayMetrics().density;
        mAccent = DatePicker.themeColor(context, Attrs.colorAccent, 0xFF009688);
        mTextColor = DatePicker.themeColor(context, Attrs.textColorPrimary, 0xDE000000);
        Calendar now = Calendar.getInstance();
        mHourOfDay = now.get(Calendar.HOUR_OF_DAY);
        mMinuteValue = now.get(Calendar.MINUTE);
        mIs24Hour = android.text.format.DateFormat.is24HourFormat(context);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        int pad = Math.round(16 * dp);
        row.setPadding(pad, pad, pad, pad);

        mHour = new Wheel(context);
        mHour.setContentDescription("Hour");
        mHour.mStep = delta -> setHourInternal(Math.floorMod(mHourOfDay + delta, 24), true);
        row.addView(mHour, new LinearLayout.LayoutParams(Math.round(72 * dp), Math.round(168 * dp)));

        TextView colon = new TextView(context);
        colon.setText(":");
        colon.setTextSize(40);
        colon.setTextColor(mAccent);
        colon.setGravity(Gravity.CENTER);
        row.addView(colon, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        mMinute = new Wheel(context);
        mMinute.setContentDescription("Minute");
        mMinute.mStep = delta -> setMinuteInternal(Math.floorMod(mMinuteValue + delta, 60), true);
        row.addView(mMinute, new LinearLayout.LayoutParams(Math.round(72 * dp), Math.round(168 * dp)));

        mAmPm = new LinearLayout(context);
        mAmPm.setOrientation(LinearLayout.VERTICAL);
        mAmPm.setGravity(Gravity.CENTER);
        String[] amPm = new DateFormatSymbols(Locale.getDefault()).getAmPmStrings();
        mAm = amPmLabel(context, amPm[0], false);
        mPm = amPmLabel(context, amPm[1], true);
        mAmPm.addView(mAm);
        mAmPm.addView(mPm);
        LinearLayout.LayoutParams amPmLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        amPmLp.leftMargin = Math.round(12 * dp);
        row.addView(mAmPm, amPmLp);

        addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        refresh();
    }

    private TextView amPmLabel(Context context, String text, boolean pm) {
        float dp = getResources().getDisplayMetrics().density;
        TextView t = new TextView(context);
        t.setText(text);
        t.setTextSize(18);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Math.round(48 * dp));
        t.setMinWidth(Math.round(48 * dp));
        t.setClickable(true);
        t.setOnClickListener(v -> {
            boolean isPm = mHourOfDay >= 12;
            if (pm != isPm) setHourInternal(pm ? mHourOfDay + 12 : mHourOfDay - 12, true);
        });
        return t;
    }

    private void refresh() {
        int prevHour = Math.floorMod(mHourOfDay - 1, 24);
        int nextHour = Math.floorMod(mHourOfDay + 1, 24);
        mHour.set(formatHour(prevHour), formatHour(mHourOfDay), formatHour(nextHour));
        mMinute.set(two(Math.floorMod(mMinuteValue - 1, 60)), two(mMinuteValue), two(Math.floorMod(mMinuteValue + 1, 60)));
        mAmPm.setVisibility(mIs24Hour ? GONE : VISIBLE);
        boolean pm = mHourOfDay >= 12;
        mAm.setTextColor(pm ? (mTextColor & 0x00FFFFFF) | 0x8A000000 : mAccent);
        mPm.setTextColor(pm ? mAccent : (mTextColor & 0x00FFFFFF) | 0x8A000000);
        mAm.setTypeface(pm ? Typeface.DEFAULT : Typeface.DEFAULT_BOLD);
        mPm.setTypeface(pm ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private String formatHour(int hourOfDay) {
        if (mIs24Hour) return two(hourOfDay);
        int h = hourOfDay % 12;
        return Integer.toString(h == 0 ? 12 : h);
    }

    private static String two(int v) {
        return v < 10 ? "0" + v : Integer.toString(v);
    }

    private void setHourInternal(int hourOfDay, boolean notify) {
        if (hourOfDay == mHourOfDay) return;
        mHourOfDay = hourOfDay;
        refresh();
        if (notify && mListener != null) mListener.onTimeChanged(this, mHourOfDay, mMinuteValue);
    }

    private void setMinuteInternal(int minute, boolean notify) {
        if (minute == mMinuteValue) return;
        mMinuteValue = minute;
        refresh();
        if (notify && mListener != null) mListener.onTimeChanged(this, mHourOfDay, mMinuteValue);
    }

    /** The hour, 0 to 23. */
    public void setHour(int hour) {
        if (hour < 0 || hour > 23) throw new IllegalArgumentException("hour: " + hour);
        setHourInternal(hour, true);
    }

    public int getHour() { return mHourOfDay; }

    public void setMinute(int minute) {
        if (minute < 0 || minute > 59) throw new IllegalArgumentException("minute: " + minute);
        setMinuteInternal(minute, true);
    }

    public int getMinute() { return mMinuteValue; }

    @Deprecated
    public void setCurrentHour(Integer currentHour) { setHour(currentHour); }

    @Deprecated
    public Integer getCurrentHour() { return getHour(); }

    @Deprecated
    public void setCurrentMinute(Integer currentMinute) { setMinute(currentMinute); }

    @Deprecated
    public Integer getCurrentMinute() { return getMinute(); }

    public void setIs24HourView(Boolean is24HourView) {
        if (is24HourView == null || is24HourView == mIs24Hour) return;
        mIs24Hour = is24HourView;
        refresh();
    }

    public boolean is24HourView() { return mIs24Hour; }

    public void setOnTimeChangedListener(OnTimeChangedListener onTimeChangedListener) {
        mListener = onTimeChangedListener;
    }

    /** Nothing is typed here, so the input is always valid. */
    public boolean validateInput() { return true; }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        mHour.setEnabled(enabled);
        mMinute.setEnabled(enabled);
        mAm.setEnabled(enabled);
        mPm.setEnabled(enabled);
    }

    @Override
    public int getBaseline() { return -1; }

    @Override
    public CharSequence getAccessibilityClassName() {
        return TimePicker.class.getName();
    }

    /** Steps a value: the top third (or scrolling up) goes back one, the bottom third forward one. */
    private interface StepListener {
        void step(int delta);
    }

    /** One column: the previous value, the current one (large, accent) and the next, with arrows. */
    private final class Wheel extends View {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float mDp;
        private String mPrev = "";
        private String mCur = "";
        private String mNext = "";
        private StepListener mStep;
        private float mDownY;
        private float mLastY;
        private boolean mDragging;
        private float mDragAccum;

        Wheel(Context context) {
            super(context);
            mDp = getResources().getDisplayMetrics().density;
            setClickable(true);
            setFocusable(true);
        }

        void set(String prev, String cur, String next) {
            mPrev = prev;
            mCur = cur;
            mNext = next;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float third = h / 3;
            mPaint.setTextAlign(Paint.Align.CENTER);
            int faded = (mTextColor & 0x00FFFFFF) | 0x61000000;

            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(2 * mDp);
            mPaint.setColor(faded);
            float cx = w / 2;
            canvas.drawLine(cx - 6 * mDp, 10 * mDp, cx, 4 * mDp, mPaint);
            canvas.drawLine(cx, 4 * mDp, cx + 6 * mDp, 10 * mDp, mPaint);
            canvas.drawLine(cx - 6 * mDp, h - 10 * mDp, cx, h - 4 * mDp, mPaint);
            canvas.drawLine(cx, h - 4 * mDp, cx + 6 * mDp, h - 10 * mDp, mPaint);
            mPaint.setStyle(Paint.Style.FILL);

            mPaint.setTypeface(Typeface.DEFAULT);
            mPaint.setTextSize(20 * mDp);
            mPaint.setColor(faded);
            drawCentered(canvas, mPrev, cx, third / 2 + 4 * mDp);
            drawCentered(canvas, mNext, cx, h - third / 2 - 4 * mDp);

            mPaint.setColor(isEnabled() ? mAccent : faded);
            mPaint.setTypeface(Typeface.DEFAULT_BOLD);
            mPaint.setTextSize(40 * mDp);
            drawCentered(canvas, mCur, cx, h / 2);
            mPaint.setColor((mAccent & 0x00FFFFFF) | 0x40000000);
            mPaint.setStrokeWidth(mDp);
            canvas.drawLine(8 * mDp, third, w - 8 * mDp, third, mPaint);
            canvas.drawLine(8 * mDp, 2 * third, w - 8 * mDp, 2 * third, mPaint);
        }

        private void drawCentered(Canvas canvas, String text, float cx, float cy) {
            Paint.FontMetrics fm = mPaint.getFontMetrics();
            canvas.drawText(text, cx, cy - (fm.ascent + fm.descent) / 2, mPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (!isEnabled()) return false;
            float step = getHeight() / 3f;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mDownY = mLastY = event.getY();
                    mDragging = false;
                    mDragAccum = 0;
                    setPressed(true);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float y = event.getY();
                    if (!mDragging && Math.abs(y - mDownY) > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
                        mDragging = true;
                        mLastY = y;
                        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (mDragging) {
                        // Dragging down shows earlier values, as a wheel turning.
                        mDragAccum += y - mLastY;
                        mLastY = y;
                        float unit = step / 2;
                        while (mDragAccum >= unit) {
                            mDragAccum -= unit;
                            mStep.step(-1);
                        }
                        while (mDragAccum <= -unit) {
                            mDragAccum += unit;
                            mStep.step(1);
                        }
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    setPressed(false);
                    if (!mDragging) {
                        float y = event.getY();
                        if (y < step) {
                            playSoundEffect(0);
                            mStep.step(-1);
                        } else if (y > 2 * step) {
                            playSoundEffect(0);
                            mStep.step(1);
                        }
                    }
                    mDragging = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    setPressed(false);
                    mDragging = false;
                    return true;
                default:
                    return true;
            }
        }

        @Override
        public boolean onGenericMotionEvent(MotionEvent event) {
            if (isEnabled() && event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
                float v = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
                if (v != 0) {
                    mStep.step(v > 0 ? -1 : 1);
                    return true;
                }
            }
            return super.onGenericMotionEvent(event);
        }
    }
}
