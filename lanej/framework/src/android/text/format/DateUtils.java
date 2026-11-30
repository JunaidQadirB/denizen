package android.text.format;

import android.content.Context;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Times as people read them: "5 minutes ago", "in 2 days", "1:05:07", or a date and
 * time chosen by FORMAT_* flags. English phrasing for relative spans.
 */
public class DateUtils {
    public static final long SECOND_IN_MILLIS = 1000;
    public static final long MINUTE_IN_MILLIS = SECOND_IN_MILLIS * 60;
    public static final long HOUR_IN_MILLIS = MINUTE_IN_MILLIS * 60;
    public static final long DAY_IN_MILLIS = HOUR_IN_MILLIS * 24;
    public static final long WEEK_IN_MILLIS = DAY_IN_MILLIS * 7;
    @Deprecated public static final long YEAR_IN_MILLIS = WEEK_IN_MILLIS * 52;

    public static final int FORMAT_SHOW_TIME = 0x00001;
    public static final int FORMAT_SHOW_WEEKDAY = 0x00002;
    public static final int FORMAT_SHOW_YEAR = 0x00004;
    public static final int FORMAT_NO_YEAR = 0x00008;
    public static final int FORMAT_SHOW_DATE = 0x00010;
    public static final int FORMAT_NO_MONTH_DAY = 0x00020;
    @Deprecated public static final int FORMAT_12HOUR = 0x00040;
    @Deprecated public static final int FORMAT_24HOUR = 0x00080;
    @Deprecated public static final int FORMAT_CAP_AMPM = 0x00100;
    public static final int FORMAT_NO_NOON = 0x00200;
    @Deprecated public static final int FORMAT_CAP_NOON = 0x00400;
    public static final int FORMAT_NO_MIDNIGHT = 0x00800;
    @Deprecated public static final int FORMAT_CAP_MIDNIGHT = 0x01000;
    @Deprecated public static final int FORMAT_UTC = 0x02000;
    public static final int FORMAT_ABBREV_TIME = 0x04000;
    public static final int FORMAT_ABBREV_WEEKDAY = 0x08000;
    public static final int FORMAT_ABBREV_MONTH = 0x10000;
    public static final int FORMAT_NUMERIC_DATE = 0x20000;
    public static final int FORMAT_ABBREV_RELATIVE = 0x40000;
    public static final int FORMAT_ABBREV_ALL = 0x80000;

    public DateUtils() {}

    public static CharSequence getRelativeTimeSpanString(long startTime) {
        return getRelativeTimeSpanString(startTime, System.currentTimeMillis(), MINUTE_IN_MILLIS);
    }

    public static CharSequence getRelativeTimeSpanString(long time, long now, long minResolution) {
        return getRelativeTimeSpanString(time, now, minResolution, FORMAT_NUMERIC_DATE | FORMAT_SHOW_YEAR);
    }

    /**
     * "N units ago" or "in N units" in the largest unit up to days (no smaller than
     * minResolution); spans of a week or more give the date instead.
     */
    public static CharSequence getRelativeTimeSpanString(long time, long now, long minResolution, int flags) {
        boolean abbrev = (flags & (FORMAT_ABBREV_RELATIVE | FORMAT_ABBREV_ALL)) != 0;
        boolean past = now >= time;
        long duration = Math.abs(now - time);
        long count;
        String unit;
        if (duration < MINUTE_IN_MILLIS && minResolution < MINUTE_IN_MILLIS) {
            count = duration / SECOND_IN_MILLIS;
            unit = abbrev ? "sec." : count == 1 ? "second" : "seconds";
        } else if (duration < HOUR_IN_MILLIS && minResolution < HOUR_IN_MILLIS) {
            count = duration / MINUTE_IN_MILLIS;
            unit = abbrev ? "min." : count == 1 ? "minute" : "minutes";
        } else if (duration < DAY_IN_MILLIS && minResolution < DAY_IN_MILLIS) {
            count = duration / HOUR_IN_MILLIS;
            unit = abbrev ? "hr." : count == 1 ? "hour" : "hours";
        } else if (duration < WEEK_IN_MILLIS && minResolution < WEEK_IN_MILLIS) {
            long days = dayDistance(time, now);
            if (days == 0) return "Today";
            if (days == 1) return past ? "Yesterday" : "Tomorrow";
            count = days;
            unit = count == 1 ? "day" : "days";
        } else if (minResolution == WEEK_IN_MILLIS) {
            count = duration / WEEK_IN_MILLIS;
            unit = abbrev ? "wk." : count == 1 ? "week" : "weeks";
        } else {
            return formatDateRange(null, time, time, flags);
        }
        return past ? count + " " + unit + " ago" : "In " + count + " " + unit;
    }

    private static long dayDistance(long a, long b) {
        Calendar ca = Calendar.getInstance();
        ca.setTimeInMillis(a);
        Calendar cb = Calendar.getInstance();
        cb.setTimeInMillis(b);
        long da = julianDay(ca);
        long db = julianDay(cb);
        return Math.abs(db - da);
    }

    private static long julianDay(Calendar c) {
        long offset = c.get(Calendar.ZONE_OFFSET) + c.get(Calendar.DST_OFFSET);
        return Math.floorDiv(c.getTimeInMillis() + offset, DAY_IN_MILLIS);
    }

    public static CharSequence getRelativeTimeSpanString(Context c, long millis, boolean withPreposition) {
        long now = System.currentTimeMillis();
        long span = Math.abs(now - millis);
        String result;
        if (span < DAY_IN_MILLIS && isToday(millis)) {
            result = formatDateTime(c, millis, FORMAT_SHOW_TIME);
            return withPreposition ? "at " + result : result;
        }
        result = formatDateTime(c, millis, FORMAT_SHOW_DATE | FORMAT_ABBREV_MONTH
                | (sameYear(millis, now) ? FORMAT_NO_YEAR : FORMAT_SHOW_YEAR));
        return withPreposition ? "on " + result : result;
    }

    public static CharSequence getRelativeTimeSpanString(Context c, long millis) {
        return getRelativeTimeSpanString(c, millis, false);
    }

    /** The relative span, then the time: "5 minutes ago, 10:30". */
    public static CharSequence getRelativeDateTimeString(Context c, long time, long minResolution,
            long transitionResolution, int flags) {
        long now = System.currentTimeMillis();
        CharSequence span = Math.abs(now - time) < transitionResolution
                ? getRelativeTimeSpanString(time, now, minResolution, flags)
                : formatDateTime(c, time, FORMAT_SHOW_DATE | FORMAT_ABBREV_MONTH);
        return span + ", " + formatDateTime(c, time, FORMAT_SHOW_TIME);
    }

    private static boolean sameYear(long a, long b) {
        Calendar ca = Calendar.getInstance();
        ca.setTimeInMillis(a);
        Calendar cb = Calendar.getInstance();
        cb.setTimeInMillis(b);
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR);
    }

    public static boolean isToday(long when) {
        return dayDistance(when, System.currentTimeMillis()) == 0;
    }

    /** "MM:SS" under an hour, else "H:MM:SS". */
    public static String formatElapsedTime(long elapsedSeconds) {
        return formatElapsedTime(null, elapsedSeconds);
    }

    public static String formatElapsedTime(StringBuilder recycle, long elapsedSeconds) {
        long hours = elapsedSeconds / 3600;
        long minutes = (elapsedSeconds % 3600) / 60;
        long seconds = elapsedSeconds % 60;
        String s = hours > 0 ? String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
                : String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds);
        if (recycle != null) {
            recycle.setLength(0);
            recycle.append(s);
        }
        return s;
    }

    public static String formatDateTime(Context context, long millis, int flags) {
        return formatDateRange(context, millis, millis, flags);
    }

    /** One date (and time) by flags, or "start – end" when they differ. */
    public static String formatDateRange(Context context, long startMillis, long endMillis, int flags) {
        String start = format(context, startMillis, flags);
        if (endMillis == startMillis) return start;
        String end = format(context, endMillis, flags);
        return start.equals(end) ? start : start + " – " + end;
    }

    private static String format(Context context, long millis, int flags) {
        boolean abbrevAll = (flags & FORMAT_ABBREV_ALL) != 0;
        boolean showTime = (flags & FORMAT_SHOW_TIME) != 0;
        // With no SHOW_DATE, SHOW_TIME or SHOW_WEEKDAY, Android shows the date.
        boolean showDate = (flags & FORMAT_SHOW_DATE) != 0
                || (!showTime && (flags & FORMAT_SHOW_WEEKDAY) == 0);
        Date date = new Date(millis);
        StringBuilder pattern = new StringBuilder();
        if ((flags & FORMAT_SHOW_WEEKDAY) != 0) {
            pattern.append((flags & FORMAT_ABBREV_WEEKDAY) != 0 || abbrevAll ? "EEE" : "EEEE");
            if (showDate && (flags & FORMAT_NO_MONTH_DAY) == 0) pattern.append(", ");
        }
        if (showDate && (flags & FORMAT_NO_MONTH_DAY) == 0) {
            boolean year = (flags & FORMAT_SHOW_YEAR) != 0
                    || ((flags & FORMAT_NO_YEAR) == 0 && !sameYear(millis, System.currentTimeMillis()));
            if ((flags & FORMAT_NUMERIC_DATE) != 0) {
                pattern.append(year ? "M/d/yyyy" : "M/d");
            } else {
                pattern.append((flags & FORMAT_ABBREV_MONTH) != 0 || abbrevAll ? "MMM d" : "MMMM d");
                if (year) pattern.append(", yyyy");
            }
        }
        String text = pattern.length() == 0 ? "" : new SimpleDateFormat(pattern.toString(), Locale.getDefault()).format(date);
        if (!showTime) return text;
        boolean h24 = (flags & FORMAT_24HOUR) != 0
                || ((flags & FORMAT_12HOUR) == 0 && context != null && DateFormat.is24HourFormat(context));
        String time = new SimpleDateFormat(h24 ? "HH:mm" : "h:mm a", Locale.getDefault()).format(date);
        return text.isEmpty() ? time : text + ", " + time;
    }
}
