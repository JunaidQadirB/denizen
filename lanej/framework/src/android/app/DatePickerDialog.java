package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.widget.DatePicker;
import java.util.Calendar;

/**
 * An AlertDialog holding a DatePicker, with Cancel and OK. OK hands the picked date to
 * the OnDateSetListener; Cancel cancels the dialog.
 */
public class DatePickerDialog extends AlertDialog implements DialogInterface.OnClickListener,
        DatePicker.OnDateChangedListener {
    private static final String YEAR = "year";
    private static final String MONTH = "month";
    private static final String DAY = "day";
    static final int STRING_OK = 0x0104000a;      // android.R.string.ok
    static final int STRING_CANCEL = 0x01040000;  // android.R.string.cancel

    /** Told the date the user picked. month is 0-based, as in Calendar. */
    public interface OnDateSetListener {
        void onDateSet(DatePicker view, int year, int month, int dayOfMonth);
    }

    private final DatePicker mDatePicker;
    private OnDateSetListener mDateSetListener;

    /** Today, no listener yet. */
    public DatePickerDialog(Context context) {
        this(context, 0, null, Calendar.getInstance(), -1, -1, -1);
    }

    public DatePickerDialog(Context context, int themeResId) {
        this(context, themeResId, null, Calendar.getInstance(), -1, -1, -1);
    }

    public DatePickerDialog(Context context, OnDateSetListener listener, int year, int month, int dayOfMonth) {
        this(context, 0, listener, null, year, month, dayOfMonth);
    }

    public DatePickerDialog(Context context, int themeResId, OnDateSetListener listener, int year, int monthOfYear,
            int dayOfMonth) {
        this(context, themeResId, listener, null, year, monthOfYear, dayOfMonth);
    }

    private DatePickerDialog(Context context, int themeResId, OnDateSetListener listener, Calendar calendar,
            int year, int monthOfYear, int dayOfMonth) {
        super(context, themeResId);
        if (calendar != null) {
            year = calendar.get(Calendar.YEAR);
            monthOfYear = calendar.get(Calendar.MONTH);
            dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH);
        }
        Context themed = getContext();
        setButton(BUTTON_POSITIVE, themed.getString(STRING_OK), this);
        setButton(BUTTON_NEGATIVE, themed.getString(STRING_CANCEL), this);
        mDatePicker = new DatePicker(themed);
        mDatePicker.init(year, monthOfYear, dayOfMonth, this);
        setView(mDatePicker);
        mDateSetListener = listener;
    }

    /** The picker's own changes need nothing here: OK reads the picker. */
    @Override
    public void onDateChanged(DatePicker view, int year, int month, int dayOfMonth) {}

    public void setOnDateSetListener(OnDateSetListener listener) {
        mDateSetListener = listener;
    }

    @Override
    public void onClick(DialogInterface dialog, int which) {
        if (which == BUTTON_POSITIVE) {
            if (mDateSetListener != null) {
                mDatePicker.clearFocus();
                mDateSetListener.onDateSet(mDatePicker, mDatePicker.getYear(), mDatePicker.getMonth(),
                        mDatePicker.getDayOfMonth());
            }
        } else if (which == BUTTON_NEGATIVE) {
            cancel();
        }
    }

    public DatePicker getDatePicker() {
        return mDatePicker;
    }

    public void updateDate(int year, int month, int dayOfMonth) {
        mDatePicker.updateDate(year, month, dayOfMonth);
    }

    @Override
    public Bundle onSaveInstanceState() {
        Bundle state = super.onSaveInstanceState();
        state.putInt(YEAR, mDatePicker.getYear());
        state.putInt(MONTH, mDatePicker.getMonth());
        state.putInt(DAY, mDatePicker.getDayOfMonth());
        return state;
    }

    @Override
    public void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        mDatePicker.init(savedInstanceState.getInt(YEAR), savedInstanceState.getInt(MONTH),
                savedInstanceState.getInt(DAY), this);
    }
}
