package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import java.text.DateFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * A month calendar in the Material style: the month and year with previous
 * and next arrows, weekday initials, and a 6 x 7 grid of days. The selected
 * day is a filled circle in the accent color; today's number is in the accent
 * color. Clicking a day selects it; clicking an arrow changes the month.
 */
public class CalendarView extends View {
    private static final int[] ATTRS = View.sorted(Attrs.firstDayOfWeek, Attrs.minDate, Attrs.maxDate);
    private static final int ROWS = 6;
    private static final long DEFAULT_MIN = -2208988800000L;  // 1900-01-01 UTC, as Android's default
    private static final long DEFAULT_MAX = 4102444800000L;   // 2100-01-01 UTC

    /** Told when the selected day changes. month is 0-based, as in Calendar. */
    public interface OnDateChangeListener {
        void onSelectedDayChange(CalendarView view, int year, int month, int dayOfMonth);
    }

    private final Calendar mSelected = Calendar.getInstance();
    private final Calendar mShown = Calendar.getInstance();  // first day of the shown month
    private final Calendar mMin = Calendar.getInstance();
    private final Calendar mMax = Calendar.getInstance();
    private int mFirstDayOfWeek = Calendar.getInstance().getFirstDayOfWeek();
    private OnDateChangeListener mListener;
    private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int mAccent;
    private final int mPrimaryText;
    private final int mSecondaryText;
    private final float mDensity;
    private final RectF mTmp = new RectF();

    public CalendarView(Context context) {
        this(context, null);
    }

    public CalendarView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CalendarView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public CalendarView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mDensity = getResources().getDisplayMetrics().density;
        mAccent = themeColor(Attrs.colorAccent, 0xFF009688);
        mPrimaryText = themeColor(Attrs.textColorPrimary, 0xDE000000);
        mSecondaryText = themeColor(Attrs.textColorSecondary, 0x8A000000);
        mMin.setTimeInMillis(DEFAULT_MIN);
        mMax.setTimeInMillis(DEFAULT_MAX);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        int first = a.getInt(java.util.Arrays.binarySearch(ATTRS, Attrs.firstDayOfWeek), 0);
        if (first >= Calendar.SUNDAY && first <= Calendar.SATURDAY) mFirstDayOfWeek = first;
        parseDate(a.getString(java.util.Arrays.binarySearch(ATTRS, Attrs.minDate)), mMin);
        parseDate(a.getString(java.util.Arrays.binarySearch(ATTRS, Attrs.maxDate)), mMax);
        a.recycle();
        showMonthOf(mSelected);
        setClickable(true);
    }

    private int themeColor(int attr, int fallback) {
        TypedValue v = new TypedValue();
        if (!getContext().getTheme().resolveAttribute(attr, v, true)) return fallback;
        if (v.type >= TypedValue.TYPE_FIRST_COLOR_INT && v.type <= TypedValue.TYPE_LAST_COLOR_INT) return v.data;
        if (v.resourceId != 0) {
            try {
                return getContext().getColorStateList(v.resourceId).getDefaultColor();
            } catch (RuntimeException e) {
                return fallback;
            }
        }
        return fallback;
    }

    /** android:minDate/maxDate in MM/dd/yyyy, as Android parses them. */
    private static void parseDate(String date, Calendar out) {
        if (date == null) return;
        try {
            out.setTime(new SimpleDateFormat("MM/dd/yyyy", Locale.US).parse(date));
        } catch (java.text.ParseException e) {
            android.util.Log.w("CalendarView", "Date: " + date + " not in format: MM/dd/yyyy");
        }
    }

    private void showMonthOf(Calendar day) {
        mShown.setTimeInMillis(day.getTimeInMillis());
        mShown.set(Calendar.DAY_OF_MONTH, 1);
        invalidate();
    }

    public long getDate() { return mSelected.getTimeInMillis(); }
    public void setDate(long date) { setDate(date, false, true); }

    public void setDate(long date, boolean animate, boolean center) {
        long clamped = Math.max(mMin.getTimeInMillis(), Math.min(mMax.getTimeInMillis(), date));
        mSelected.setTimeInMillis(clamped);
        showMonthOf(mSelected);
    }

    public long getMinDate() { return mMin.getTimeInMillis(); }
    public void setMinDate(long minDate) { mMin.setTimeInMillis(minDate); if (getDate() < minDate) setDate(minDate); invalidate(); }
    public long getMaxDate() { return mMax.getTimeInMillis(); }
    public void setMaxDate(long maxDate) { mMax.setTimeInMillis(maxDate); if (getDate() > maxDate) setDate(maxDate); invalidate(); }
    public int getFirstDayOfWeek() { return mFirstDayOfWeek; }
    public void setFirstDayOfWeek(int firstDayOfWeek) { mFirstDayOfWeek = firstDayOfWeek; invalidate(); }
    public void setOnDateChangeListener(OnDateChangeListener listener) { mListener = listener; }
    public void setShowWeekNumber(boolean showWeekNumber) {}
    public boolean getShowWeekNumber() { return false; }
    public void setDateTextAppearance(int resourceId) {}
    public void setWeekDayTextAppearance(int resourceId) {}

    // ---------------------------------------------------------------- geometry

    private float dp(float v) { return v * mDensity; }
    private float headerHeight() { return dp(56); }
    private float weekdayHeight() { return dp(32); }
    private float rowHeight() { return dp(40); }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = (int) dp(280) + getPaddingLeft() + getPaddingRight();
        int h = (int) Math.ceil(headerHeight() + weekdayHeight() + ROWS * rowHeight() + dp(8))
                + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(resolveSize(Math.max(w, getSuggestedMinimumWidth()), widthMeasureSpec),
                resolveSize(Math.max(h, getSuggestedMinimumHeight()), heightMeasureSpec));
    }

    private float cellWidth() {
        return (getWidth() - getPaddingLeft() - getPaddingRight()) / 7f;
    }

    /** Column of the month's first day, given the first day of the week. */
    private int leadingBlanks() {
        return (mShown.get(Calendar.DAY_OF_WEEK) - mFirstDayOfWeek + 7) % 7;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas canvas) {
        float left = getPaddingLeft();
        float top = getPaddingTop();
        float cw = cellWidth();
        float width = cw * 7;
        Paint.FontMetrics fm;

        // Header: month and year, with arrows.
        mText.setTextAlign(Paint.Align.CENTER);
        mText.setTextSize(dp(16));
        mText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        mText.setColor(mPrimaryText);
        fm = mText.getFontMetrics();
        float headerBaseline = top + headerHeight() / 2 - (fm.ascent + fm.descent) / 2;
        String title = new SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(mShown.getTime());
        canvas.drawText(title, left + width / 2, headerBaseline, mText);
        mText.setTypeface(android.graphics.Typeface.DEFAULT);
        mText.setTextSize(dp(20));
        mText.setColor(canPage(-1) ? mSecondaryText : 0x33000000);
        canvas.drawText("‹", left + dp(24), headerBaseline, mText);
        mText.setColor(canPage(1) ? mSecondaryText : 0x33000000);
        canvas.drawText("›", left + width - dp(24), headerBaseline, mText);

        // Weekday initials.
        mText.setTextSize(dp(12));
        mText.setColor(mSecondaryText);
        fm = mText.getFontMetrics();
        String[] names = new DateFormatSymbols(Locale.getDefault()).getShortWeekdays();
        float weekdayBaseline = top + headerHeight() + weekdayHeight() / 2 - (fm.ascent + fm.descent) / 2;
        for (int i = 0; i < 7; i++) {
            int dow = (mFirstDayOfWeek - 1 + i) % 7 + 1;
            String n = names[dow];
            canvas.drawText(n.isEmpty() ? "" : n.substring(0, 1), left + cw * (i + 0.5f), weekdayBaseline, mText);
        }

        // Days.
        mText.setTextSize(dp(14));
        fm = mText.getFontMetrics();
        Calendar today = Calendar.getInstance();
        Calendar day = (Calendar) mShown.clone();
        int days = mShown.getActualMaximum(Calendar.DAY_OF_MONTH);
        int blanks = leadingBlanks();
        float gridTop = top + headerHeight() + weekdayHeight();
        for (int d = 1; d <= days; d++) {
            day.set(Calendar.DAY_OF_MONTH, d);
            int cell = blanks + d - 1;
            float cx = left + cw * (cell % 7 + 0.5f);
            float cy = gridTop + rowHeight() * (cell / 7 + 0.5f);
            boolean selected = sameDay(day, mSelected);
            boolean enabled = inRange(day);
            if (selected) {
                float r = Math.min(cw, rowHeight()) / 2 - dp(2);
                mFill.setColor(mAccent);
                mTmp.set(cx - r, cy - r, cx + r, cy + r);
                canvas.drawOval(mTmp, mFill);
                mText.setColor(0xFFFFFFFF);
            } else if (!enabled) {
                mText.setColor(0x42000000);
            } else if (sameDay(day, today)) {
                mText.setColor(mAccent);
            } else {
                mText.setColor(mPrimaryText);
            }
            canvas.drawText(Integer.toString(d), cx, cy - (fm.ascent + fm.descent) / 2, mText);
        }
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private boolean inRange(Calendar day) {
        Calendar startOfMin = (Calendar) mMin.clone();
        startOfMin.set(Calendar.HOUR_OF_DAY, 0);
        startOfMin.set(Calendar.MINUTE, 0);
        startOfMin.set(Calendar.SECOND, 0);
        startOfMin.set(Calendar.MILLISECOND, 0);
        return !day.before(startOfMin) && !day.after(mMax);
    }

    private boolean canPage(int direction) {
        Calendar c = (Calendar) mShown.clone();
        c.add(Calendar.MONTH, direction);
        if (direction < 0) {
            c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
            return !c.before(mMin);
        }
        return !c.after(mMax);
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) return true;
        if (event.getActionMasked() != MotionEvent.ACTION_UP) return true;
        float x = event.getX() - getPaddingLeft();
        float y = event.getY() - getPaddingTop();
        float cw = cellWidth();
        if (y < headerHeight()) {
            if (x < dp(56) && canPage(-1)) page(-1);
            else if (x > cw * 7 - dp(56) && canPage(1)) page(1);
            return true;
        }
        float gy = y - headerHeight() - weekdayHeight();
        if (gy < 0) return true;
        int cell = (int) (gy / rowHeight()) * 7 + (int) (x / cw);
        int d = cell - leadingBlanks() + 1;
        if (d < 1 || d > mShown.getActualMaximum(Calendar.DAY_OF_MONTH)) return true;
        Calendar picked = (Calendar) mShown.clone();
        picked.set(Calendar.DAY_OF_MONTH, d);
        picked.set(Calendar.HOUR_OF_DAY, mSelected.get(Calendar.HOUR_OF_DAY));
        picked.set(Calendar.MINUTE, mSelected.get(Calendar.MINUTE));
        if (!inRange(picked)) return true;
        boolean changed = !sameDay(picked, mSelected);
        mSelected.setTimeInMillis(picked.getTimeInMillis());
        invalidate();
        playSoundEffect(0);
        if (changed && mListener != null) {
            mListener.onSelectedDayChange(this, picked.get(Calendar.YEAR), picked.get(Calendar.MONTH), d);
        }
        return true;
    }

    private void page(int direction) {
        mShown.add(Calendar.MONTH, direction);
        invalidate();
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return CalendarView.class.getName();
    }
}
