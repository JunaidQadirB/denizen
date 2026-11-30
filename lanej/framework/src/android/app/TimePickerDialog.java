package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.widget.TimePicker;

/**
 * An AlertDialog holding a TimePicker, with Cancel and OK. OK hands the picked time to
 * the OnTimeSetListener; Cancel cancels the dialog.
 */
public class TimePickerDialog extends AlertDialog implements DialogInterface.OnClickListener,
        TimePicker.OnTimeChangedListener {
    private static final String HOUR = "hour";
    private static final String MINUTE = "minute";
    private static final String IS_24_HOUR = "is24hour";

    /** Told the time the user picked. */
    public interface OnTimeSetListener {
        void onTimeSet(TimePicker view, int hourOfDay, int minute);
    }

    private final TimePicker mTimePicker;
    private final OnTimeSetListener mTimeSetListener;

    public TimePickerDialog(Context context, OnTimeSetListener listener, int hourOfDay, int minute,
            boolean is24HourView) {
        this(context, 0, listener, hourOfDay, minute, is24HourView);
    }

    public TimePickerDialog(Context context, int themeResId, OnTimeSetListener listener, int hourOfDay, int minute,
            boolean is24HourView) {
        super(context, themeResId);
        mTimeSetListener = listener;
        Context themed = getContext();
        setButton(BUTTON_POSITIVE, themed.getString(DatePickerDialog.STRING_OK), this);
        setButton(BUTTON_NEGATIVE, themed.getString(DatePickerDialog.STRING_CANCEL), this);
        mTimePicker = new TimePicker(themed);
        mTimePicker.setIs24HourView(is24HourView);
        mTimePicker.setHour(hourOfDay);
        mTimePicker.setMinute(minute);
        mTimePicker.setOnTimeChangedListener(this);
        setView(mTimePicker);
    }

    /** The picker's own changes need nothing here: OK reads the picker. */
    @Override
    public void onTimeChanged(TimePicker view, int hourOfDay, int minute) {}

    @Override
    public void onClick(DialogInterface dialog, int which) {
        if (which == BUTTON_POSITIVE) {
            if (mTimeSetListener != null) {
                mTimeSetListener.onTimeSet(mTimePicker, mTimePicker.getHour(), mTimePicker.getMinute());
            }
        } else if (which == BUTTON_NEGATIVE) {
            cancel();
        }
    }

    public void updateTime(int hourOfDay, int minuteOfHour) {
        mTimePicker.setHour(hourOfDay);
        mTimePicker.setMinute(minuteOfHour);
    }

    @Override
    public Bundle onSaveInstanceState() {
        Bundle state = super.onSaveInstanceState();
        state.putInt(HOUR, mTimePicker.getHour());
        state.putInt(MINUTE, mTimePicker.getMinute());
        state.putBoolean(IS_24_HOUR, mTimePicker.is24HourView());
        return state;
    }

    @Override
    public void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        mTimePicker.setIs24HourView(savedInstanceState.getBoolean(IS_24_HOUR));
        mTimePicker.setHour(savedInstanceState.getInt(HOUR));
        mTimePicker.setMinute(savedInstanceState.getInt(MINUTE));
    }
}
