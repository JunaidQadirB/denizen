package android.text.format;

import android.content.Context;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Date and time formats that follow the user's locale, and Android's own format codes
 * (format(CharSequence, ...)), which are SimpleDateFormat's patterns with 'k' meaning
 * 0-23 hours as in ICU and 'A'/'a' both meaning AM/PM.
 */
public class DateFormat {
    @Deprecated public static final char QUOTE = '\'';
    @Deprecated public static final char AM_PM = 'a';
    @Deprecated public static final char CAPITAL_AM_PM = 'A';
    @Deprecated public static final char DATE = 'd';
    @Deprecated public static final char DAY = 'E';
    @Deprecated public static final char HOUR = 'h';
    @Deprecated public static final char HOUR_OF_DAY = 'k';
    @Deprecated public static final char MINUTE = 'm';
    @Deprecated public static final char MONTH = 'M';
    @Deprecated public static final char STANDALONE_MONTH = 'L';
    @Deprecated public static final char SECONDS = 's';
    @Deprecated public static final char TIME_ZONE = 'z';
    @Deprecated public static final char YEAR = 'y';

    public DateFormat() {}

    /** Whether the locale's short time format uses 24-hour time (no system setting overrides it here). */
    public static boolean is24HourFormat(Context context) {
        java.text.DateFormat f = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, locale(context));
        if (!(f instanceof SimpleDateFormat)) return false;
        String pattern = ((SimpleDateFormat) f).toPattern();
        return pattern.indexOf('H') >= 0 || pattern.indexOf('k') >= 0;
    }

    private static Locale locale(Context context) {
        if (context != null) {
            android.os.LocaleList locales = context.getResources().getConfiguration().getLocales();
            if (locales != null && !locales.isEmpty()) return locales.get(0);
        }
        return Locale.getDefault();
    }

    /**
     * The best pattern for a skeleton such as "MMMd" or "EEEMMMd" in a locale: the skeleton's
     * fields in the locale's medium date order, joined as the locale joins them.
     */
    public static String getBestDateTimePattern(Locale locale, String skeleton) {
        boolean hasTime = skeleton.matches(".*[hHkKjmsa].*");
        boolean hasDate = skeleton.matches(".*[yMLdEc].*");
        if (hasTime && !hasDate) {
            boolean seconds = skeleton.indexOf('s') >= 0;
            boolean h24 = skeleton.indexOf('H') >= 0 || skeleton.indexOf('k') >= 0;
            boolean h12 = skeleton.indexOf('h') >= 0 || skeleton.indexOf('K') >= 0;
            if (!h24 && !h12) {
                java.text.DateFormat f = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, locale);
                h24 = f instanceof SimpleDateFormat && ((SimpleDateFormat) f).toPattern().indexOf('H') >= 0;
            }
            return (h24 ? "HH:mm" : "h:mm") + (seconds ? ":ss" : "") + (h24 ? "" : " a");
        }
        StringBuilder out = new StringBuilder();
        char[] order = getDateFormatOrder(locale);
        if (skeleton.indexOf('E') >= 0) {
            int n = count(skeleton, 'E');
            out.append(n >= 4 ? "EEEE" : "EEE").append(", ");
        }
        boolean textMonth = count(skeleton, 'M') + count(skeleton, 'L') >= 3;
        for (char field : order) {
            int n;
            switch (field) {
                case 'd':
                    n = count(skeleton, 'd');
                    if (n > 0) append(out, n >= 2 ? "dd" : "d", textMonth ? " " : "/");
                    break;
                case 'M':
                    n = count(skeleton, 'M') + count(skeleton, 'L');
                    if (n > 0) append(out, n >= 4 ? "MMMM" : n == 3 ? "MMM" : n == 2 ? "MM" : "M", textMonth ? " " : "/");
                    break;
                default:
                    n = count(skeleton, 'y');
                    if (n > 0) append(out, n == 2 ? "yy" : "y", textMonth ? ", " : "/");
            }
        }
        String date = out.toString();
        if (!hasTime) return date;
        return date + " " + getBestDateTimePattern(locale, skeleton.replaceAll("[yMLdEc]", ""));
    }

    private static void append(StringBuilder out, String field, String separator) {
        if (out.length() > 0 && !out.toString().endsWith(", ")) out.append(separator);
        out.append(field);
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    public static java.text.DateFormat getTimeFormat(Context context) {
        return new SimpleDateFormat(is24HourFormat(context) ? "HH:mm" : "h:mm a", locale(context));
    }

    public static java.text.DateFormat getDateFormat(Context context) {
        return java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT, locale(context));
    }

    public static java.text.DateFormat getLongDateFormat(Context context) {
        return java.text.DateFormat.getDateInstance(java.text.DateFormat.LONG, locale(context));
    }

    public static java.text.DateFormat getMediumDateFormat(Context context) {
        return java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, locale(context));
    }

    public static char[] getDateFormatOrder(Context context) {
        return getDateFormatOrder(locale(context));
    }

    /** 'd', 'M' and 'y' in the order the locale's short date format puts them. */
    private static char[] getDateFormatOrder(Locale locale) {
        java.text.DateFormat f = java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT, locale);
        String pattern = f instanceof SimpleDateFormat ? ((SimpleDateFormat) f).toPattern() : "M/d/y";
        char[] order = new char[3];
        int n = 0;
        boolean quoted = false;
        for (int i = 0; i < pattern.length() && n < 3; i++) {
            char c = pattern.charAt(i);
            if (c == '\'') quoted = !quoted;
            if (quoted) continue;
            if (c == 'L') c = 'M';
            if ((c == 'd' || c == 'M' || c == 'y') && new String(order, 0, n).indexOf(c) < 0) order[n++] = c;
        }
        if (n < 3) return new char[] {'M', 'd', 'y'};
        return order;
    }

    public static CharSequence format(CharSequence inFormat, long inTimeInMillis) {
        return format(inFormat, new Date(inTimeInMillis));
    }

    public static CharSequence format(CharSequence inFormat, Date inDate) {
        Calendar c = Calendar.getInstance();
        c.setTime(inDate);
        return format(inFormat, c);
    }

    /** Android's codes: SimpleDateFormat's, with 'k' as 0-23 hours and 'A' as AM/PM. */
    public static CharSequence format(CharSequence inFormat, Calendar inDate) {
        StringBuilder pattern = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < inFormat.length(); i++) {
            char c = inFormat.charAt(i);
            if (c == '\'') quoted = !quoted;
            if (!quoted) {
                if (c == 'k') c = 'H';
                else if (c == 'A') c = 'a';
            }
            pattern.append(c);
        }
        SimpleDateFormat f = new SimpleDateFormat(pattern.toString(), Locale.getDefault());
        f.setTimeZone(inDate.getTimeZone());
        return f.format(inDate.getTime());
    }
}
