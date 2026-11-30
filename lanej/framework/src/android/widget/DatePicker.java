package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Picks a date, laid out as Material's calendar-mode picker: a header in the accent
 * color with the year above the date, then a month calendar (our CalendarView). Clicking
 * the year in the header swaps the calendar for a list of years; picking one, or clicking
 * the date, brings the calendar back. Spinner mode draws the same picker.
 */
public class DatePicker extends FrameLayout {
    public static final int MODE_SPINNER = 1;
    public static final int MODE_CALENDAR = 2;

    private static final int[] ATTRS = View.sorted(Attrs.startYear, Attrs.endYear, Attrs.minDate, Attrs.maxDate,
            Attrs.calendarViewShown, Attrs.spinnersShown, Attrs.firstDayOfWeek, Attrs.headerBackground);

    /** Told when the date changes. month is 0-based, as in Calendar. */
    public interface OnDateChangedListener {
        void onDateChanged(DatePicker view, int year, int monthOfYear, int dayOfMonth);
    }

    private final Calendar mCurrent = Calendar.getInstance();
    private final Calendar mMin = Calendar.getInstance();
    private final Calendar mMax = Calendar.getInstance();
    private final CalendarView mCalendar;
    private final ListView mYears;
    private final TextView mHeaderYear;
    private final TextView mHeaderDate;
    private final int mAccent;
    private OnDateChangedListener mListener;
    private boolean mCalendarViewShown = true;
    private boolean mSpinnersShown = true;

    public DatePicker(Context context) {
        this(context, null);
    }

    public DatePicker(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.datePickerStyle);
    }

    public DatePicker(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public DatePicker(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        float dp = getResources().getDisplayMetrics().density;
        mAccent = themeColor(context, Attrs.colorAccent, 0xFF009688);
        mCalendar = new CalendarView(context);
        mMin.setTimeInMillis(mCalendar.getMinDate());
        mMax.setTimeInMillis(mCalendar.getMaxDate());

        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        int startYear = a.getInt(at(Attrs.startYear), 1900);
        int endYear = a.getInt(at(Attrs.endYear), 2100);
        mMin.set(startYear, Calendar.JANUARY, 1, 0, 0, 0);
        mMax.set(endYear, Calendar.DECEMBER, 31, 23, 59, 59);
        parseDate(a.getString(at(Attrs.minDate)), mMin);
        parseDate(a.getString(at(Attrs.maxDate)), mMax);
        mCalendarViewShown = a.getBoolean(at(Attrs.calendarViewShown), true);
        mSpinnersShown = a.getBoolean(at(Attrs.spinnersShown), true);
        int firstDay = a.getInt(at(Attrs.firstDayOfWeek), 0);
        int headerColor = a.getColor(at(Attrs.headerBackground), 0);
        a.recycle();
        if (firstDay >= Calendar.SUNDAY && firstDay <= Calendar.SATURDAY) mCalendar.setFirstDayOfWeek(firstDay);
        // The Material widget style's grey header is replaced by the accent in its dialog; use the accent.
        if (headerColor == 0 || headerColor == 0xFF555555) headerColor = mAccent;

        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(headerColor);
        int pad = Math.round(24 * dp);
        header.setPadding(pad, Math.round(16 * dp), pad, Math.round(16 * dp));
        mHeaderYear = new TextView(context);
        mHeaderYear.setTextSize(16);
        mHeaderYear.setTypeface(Typeface.DEFAULT_BOLD);
        mHeaderYear.setClickable(true);
        mHeaderYear.setOnClickListener(v -> showYears(true));
        header.addView(mHeaderYear, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        mHeaderDate = new TextView(context);
        mHeaderDate.setTextSize(34);
        mHeaderDate.setSingleLine(true);
        mHeaderDate.setClickable(true);
        mHeaderDate.setOnClickListener(v -> showYears(false));
        header.addView(mHeaderDate, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout body = new FrameLayout(context);
        mCalendar.setMinDate(mMin.getTimeInMillis());
        mCalendar.setMaxDate(mMax.getTimeInMillis());
        mCalendar.setDate(mCurrent.getTimeInMillis());
        mCalendar.setOnDateChangeListener((view, year, month, day) -> setDate(year, month, day, true));
        body.addView(mCalendar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        mYears = new ListView(context);
        mYears.setVisibility(GONE);
        mYears.setOnItemClickListener((parent, view, position, id) -> {
            int year = mMin.get(Calendar.YEAR) + position;
            Calendar c = (Calendar) mCurrent.clone();
            c.set(Calendar.DAY_OF_MONTH, 1);
            c.set(Calendar.YEAR, year);
            int day = Math.min(mCurrent.get(Calendar.DAY_OF_MONTH), c.getActualMaximum(Calendar.DAY_OF_MONTH));
            setDate(year, mCurrent.get(Calendar.MONTH), day, true);
            showYears(false);
        });
        // The calendar's height, so switching views does not resize a dialog.
        FrameLayout.LayoutParams yearsLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        body.addView(mYears, yearsLp);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        clamp();
        updateHeader();
    }

    private static int at(int attr) {
        return java.util.Arrays.binarySearch(ATTRS, attr);
    }

    static int themeColor(Context context, int attr, int fallback) {
        TypedValue v = new TypedValue();
        if (!context.getTheme().resolveAttribute(attr, v, true)) return fallback;
        if (v.type >= TypedValue.TYPE_FIRST_COLOR_INT && v.type <= TypedValue.TYPE_LAST_COLOR_INT) return v.data;
        if (v.resourceId != 0) {
            try {
                return context.getColorStateList(v.resourceId).getDefaultColor();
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
            android.util.Log.w("DatePicker", "Date: " + date + " not in format: MM/dd/yyyy");
        }
    }

    private void clamp() {
        if (mCurrent.before(mMin)) mCurrent.setTimeInMillis(mMin.getTimeInMillis());
        if (mCurrent.after(mMax)) mCurrent.setTimeInMillis(mMax.getTimeInMillis());
    }

    private void showYears(boolean show) {
        if (show == (mYears.getVisibility() == VISIBLE)) return;
        if (show) {
            List<String> years = new ArrayList<>();
            for (int y = mMin.get(Calendar.YEAR); y <= mMax.get(Calendar.YEAR); y++) years.add(Integer.toString(y));
            final int selected = mCurrent.get(Calendar.YEAR) - mMin.get(Calendar.YEAR);
            mYears.setAdapter(new ArrayAdapter<String>(getContext(), 0, years) {
                @Override
                public View getView(int position, View convertView, ViewGroup parent) {
                    TextView t = convertView instanceof TextView ? (TextView) convertView : new TextView(getContext());
                    float dp = getResources().getDisplayMetrics().density;
                    t.setText(getItem(position));
                    t.setGravity(Gravity.CENTER);
                    t.setMinHeight(Math.round(56 * dp));
                    boolean isSelected = position == selected;
                    t.setTextSize(isSelected ? 24 : 16);
                    t.setTypeface(isSelected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                    t.setTextColor(isSelected ? mAccent : themeColor(getContext(), Attrs.textColorPrimary, 0xDE000000));
                    return t;
                }
            });
            // Keep the list to the calendar's size and show the chosen year in the middle.
            mYears.getLayoutParams().height = mCalendar.getHeight() > 0 ? mCalendar.getHeight()
                    : ViewGroup.LayoutParams.MATCH_PARENT;
            mCalendar.setVisibility(INVISIBLE);
            mYears.setVisibility(VISIBLE);
            float dp = getResources().getDisplayMetrics().density;
            int rowsAbove = Math.max(0, (mCalendar.getHeight() / Math.round(56 * dp)) / 2);
            mYears.setSelection(Math.max(0, selected - rowsAbove));
        } else {
            mYears.setVisibility(GONE);
            mCalendar.setVisibility(VISIBLE);
        }
        updateHeader();
    }

    private void updateHeader() {
        boolean years = mYears.getVisibility() == VISIBLE;
        mHeaderYear.setText(new SimpleDateFormat("yyyy", Locale.getDefault()).format(mCurrent.getTime()));
        mHeaderDate.setText(new SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(mCurrent.getTime()));
        mHeaderYear.setTextColor(years ? 0xFFFFFFFF : 0xB3FFFFFF);
        mHeaderDate.setTextColor(years ? 0xB3FFFFFF : 0xFFFFFFFF);
    }

    private void setDate(int year, int month, int dayOfMonth, boolean notify) {
        boolean changed = year != getYear() || month != getMonth() || dayOfMonth != getDayOfMonth();
        mCurrent.set(year, month, dayOfMonth);
        clamp();
        mCalendar.setDate(mCurrent.getTimeInMillis());
        updateHeader();
        if (notify && changed && mListener != null) {
            mListener.onDateChanged(this, getYear(), getMonth(), getDayOfMonth());
        }
    }

    /** Sets the date and the listener told of later changes. */
    public void init(int year, int monthOfYear, int dayOfMonth, OnDateChangedListener onDateChangedListener) {
        setDate(year, monthOfYear, dayOfMonth, false);
        mListener = onDateChangedListener;
    }

    public void setOnDateChangedListener(OnDateChangedListener onDateChangedListener) {
        mListener = onDateChangedListener;
    }

    /** Sets the date, telling the listener when it changed. */
    public void updateDate(int year, int month, int dayOfMonth) {
        setDate(year, month, dayOfMonth, true);
    }

    public int getYear() { return mCurrent.get(Calendar.YEAR); }
    public int getMonth() { return mCurrent.get(Calendar.MONTH); }
    public int getDayOfMonth() { return mCurrent.get(Calendar.DAY_OF_MONTH); }

    public long getMinDate() { return mMin.getTimeInMillis(); }

    public void setMinDate(long minDate) {
        mMin.setTimeInMillis(minDate);
        mCalendar.setMinDate(minDate);
        clamp();
        mCalendar.setDate(mCurrent.getTimeInMillis());
        updateHeader();
    }

    public long getMaxDate() { return mMax.getTimeInMillis(); }

    public void setMaxDate(long maxDate) {
        mMax.setTimeInMillis(maxDate);
        mCalendar.setMaxDate(maxDate);
        clamp();
        mCalendar.setDate(mCurrent.getTimeInMillis());
        updateHeader();
    }

    public void setFirstDayOfWeek(int firstDayOfWeek) {
        if (firstDayOfWeek < Calendar.SUNDAY || firstDayOfWeek > Calendar.SATURDAY) {
            throw new IllegalArgumentException("firstDayOfWeek must be between 1 and 7");
        }
        mCalendar.setFirstDayOfWeek(firstDayOfWeek);
    }

    public int getFirstDayOfWeek() { return mCalendar.getFirstDayOfWeek(); }

    /** The month calendar this picker shows. */
    @Deprecated
    public CalendarView getCalendarView() { return mCalendar; }

    /** Kept for spinner mode; the calendar always shows here. */
    @Deprecated
    public boolean getCalendarViewShown() { return mCalendarViewShown; }

    @Deprecated
    public void setCalendarViewShown(boolean shown) { mCalendarViewShown = shown; }

    @Deprecated
    public boolean getSpinnersShown() { return mSpinnersShown; }

    @Deprecated
    public void setSpinnersShown(boolean shown) { mSpinnersShown = shown; }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        mCalendar.setEnabled(enabled);
        mHeaderYear.setEnabled(enabled);
        mHeaderDate.setEnabled(enabled);
        mYears.setEnabled(enabled);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return DatePicker.class.getName();
    }
}
