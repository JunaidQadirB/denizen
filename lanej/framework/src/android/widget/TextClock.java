package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * A TextView showing the current date and time in format12Hour or
 * format24Hour (the one the locale's time format uses). While attached it
 * reschedules itself for the next minute boundary, or the next second when the
 * pattern shows seconds, so between ticks it schedules one delayed runnable
 * and costs no CPU.
 */
public class TextClock extends TextView {
    public static final CharSequence DEFAULT_FORMAT_12_HOUR = "h:mm a";
    public static final CharSequence DEFAULT_FORMAT_24_HOUR = "H:mm";
    private static final int[] ATTRS = sorted(Attrs.format12Hour, Attrs.format24Hour, Attrs.timeZone);

    private CharSequence mFormat12;
    private CharSequence mFormat24;
    private CharSequence mFormat;
    private String mTimeZone;
    private boolean mHasSeconds;
    private SimpleDateFormat mFormatter;
    private boolean mTicking;

    private final Runnable mTicker = new Runnable() {
        @Override
        public void run() {
            removeCallbacks(this);
            if (!mTicking) return;
            onTimeChanged();
            long period = mHasSeconds ? 1000L : 60_000L;
            long now = System.currentTimeMillis();
            long delay = period - now % period;
            postDelayed(this, delay);
        }
    };

    public TextClock(Context context) {
        this(context, null);
    }

    public TextClock(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public TextClock(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public TextClock(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mFormat12 = a.getTextAttr(Attrs.format12Hour);
        mFormat24 = a.getTextAttr(Attrs.format24Hour);
        mTimeZone = a.getStringAttr(Attrs.timeZone);
        a.recycle();
        chooseFormat();
        onTimeChanged();
    }

    public CharSequence getFormat12Hour() { return mFormat12; }
    public CharSequence getFormat24Hour() { return mFormat24; }

    public void setFormat12Hour(CharSequence format) {
        mFormat12 = format;
        chooseFormat();
        onTimeChanged();
    }

    public void setFormat24Hour(CharSequence format) {
        mFormat24 = format;
        chooseFormat();
        onTimeChanged();
    }

    /** The pattern in use. */
    public CharSequence getFormat() { return mFormat; }

    public String getTimeZone() { return mTimeZone; }

    public void setTimeZone(String timeZone) {
        mTimeZone = timeZone;
        chooseFormat();
        onTimeChanged();
    }

    /** True when the locale's short time format is a 24-hour one. */
    public boolean is24HourModeEnabled() {
        java.text.DateFormat f = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, Locale.getDefault());
        if (!(f instanceof SimpleDateFormat)) return false;
        String p = stripQuoted(((SimpleDateFormat) f).toPattern());
        return p.indexOf('H') >= 0 || p.indexOf('k') >= 0;
    }

    /** Formats the time now. */
    public void refreshTime() {
        onTimeChanged();
    }

    private void chooseFormat() {
        CharSequence f;
        if (is24HourModeEnabled()) {
            f = mFormat24 != null ? mFormat24 : mFormat12 != null ? mFormat12 : DEFAULT_FORMAT_24_HOUR;
        } else {
            f = mFormat12 != null ? mFormat12 : mFormat24 != null ? mFormat24 : DEFAULT_FORMAT_12_HOUR;
        }
        mFormat = f;
        String unquoted = stripQuoted(f.toString());
        boolean hadSeconds = mHasSeconds;
        mHasSeconds = unquoted.indexOf('s') >= 0;
        try {
            mFormatter = new SimpleDateFormat(toJavaPattern(f.toString()), Locale.getDefault());
        } catch (IllegalArgumentException e) {
            android.util.Log.w("TextClock", "unsupported pattern \"" + f + "\": " + e.getMessage());
            mFormatter = new SimpleDateFormat(DEFAULT_FORMAT_24_HOUR.toString(), Locale.getDefault());
        }
        if (mTimeZone != null) mFormatter.setTimeZone(TimeZone.getTimeZone(mTimeZone));
        if (mTicking && hadSeconds != mHasSeconds) mTicker.run();
    }

    private void onTimeChanged() {
        setText(mFormatter.format(new Date()));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!mTicking) {
            mTicking = true;
            chooseFormat();
            mTicker.run();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mTicking) {
            mTicking = false;
            removeCallbacks(mTicker);
        }
    }

    /** The pattern without its quoted literals, to look for fields. */
    private static String stripQuoted(String pattern) {
        StringBuilder out = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '\'') quoted = !quoted;
            else if (!quoted) out.append(c);
        }
        return out.toString();
    }

    /** Android's DateFormat 'k' is hour 0-23, which SimpleDateFormat spells 'H'. */
    private static String toJavaPattern(String pattern) {
        StringBuilder out = new StringBuilder(pattern.length());
        boolean quoted = false;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '\'') quoted = !quoted;
            out.append(!quoted && c == 'k' ? 'H' : c);
        }
        return out.toString();
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return TextClock.class.getName();
    }
}
