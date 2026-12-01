package android.text.format;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;

/**
 * @hide A broken-down local time, as Android's com.android.i18n.timezone.WallTime: the fields Time
 * and TimeFormatter read and write, converted to and from seconds since the epoch in a zone.
 * Android computes these from its tzdata file; here the zone is a java.util.TimeZone (ICU's zone
 * rules), and the arithmetic is GregorianCalendar's. Seconds are 32-bit, as on Android.
 */
final class WallTime {
    private final GregorianCalendar calendar = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
    private int year;
    private int month;
    private int monthDay;
    private int hour;
    private int minute;
    private int second;
    private int weekDay;
    private int yearDay;
    private int isDst;
    private int gmtOffsetSeconds;

    WallTime() {
        calendar.setGregorianChange(new java.util.Date(Long.MIN_VALUE));  // proleptic, like tzcode
    }

    /** Fills the fields with the local time in zone at timeSeconds. */
    void localtime(int timeSeconds, TimeZone zone) {
        calendar.setTimeZone(zone);
        calendar.setTimeInMillis(timeSeconds * 1000L);
        copyFieldsFromCalendar();
        isDst = zone.inDaylightTime(calendar.getTime()) ? 1 : 0;
        gmtOffsetSeconds = zone.getOffset(timeSeconds * 1000L) / 1000;
    }

    /**
     * Normalizes the fields (a month of 13 is next January) and returns their time in zone, in
     * seconds, or -1 when it does not fit in 32 bits. isDst > 0 or == 0 says which side of a DST
     * change an ambiguous wall time means, and corrects a time given with the other offset, as
     * tzcode's mktime does; isDst < 0 lets the zone decide.
     */
    int mktime(TimeZone zone) {
        calendar.setTimeZone(zone);
        calendar.setLenient(true);
        calendar.clear();
        calendar.set(year, month, monthDay, hour, minute, second);
        long millis = calendar.getTimeInMillis();
        if (isDst >= 0 && zone.useDaylightTime()) {
            boolean actual = zone.inDaylightTime(new java.util.Date(millis));
            if (actual != (isDst > 0)) {
                millis += actual ? zone.getDSTSavings() : -zone.getDSTSavings();
            }
        }
        long seconds = Math.floorDiv(millis, 1000L);
        if (seconds < Integer.MIN_VALUE || seconds > Integer.MAX_VALUE) return -1;
        localtime((int) seconds, zone);
        return (int) seconds;
    }

    private void copyFieldsFromCalendar() {
        year = calendar.get(Calendar.YEAR);
        if (calendar.get(Calendar.ERA) == GregorianCalendar.BC) year = 1 - year;
        month = calendar.get(Calendar.MONTH);
        monthDay = calendar.get(Calendar.DAY_OF_MONTH);
        hour = calendar.get(Calendar.HOUR_OF_DAY);
        minute = calendar.get(Calendar.MINUTE);
        second = calendar.get(Calendar.SECOND);
        weekDay = calendar.get(Calendar.DAY_OF_WEEK) - 1;
        yearDay = calendar.get(Calendar.DAY_OF_YEAR) - 1;
    }

    void setYear(int year) { this.year = year; }
    void setMonth(int month) { this.month = month; }
    void setMonthDay(int monthDay) { this.monthDay = monthDay; }
    void setHour(int hour) { this.hour = hour; }
    void setMinute(int minute) { this.minute = minute; }
    void setSecond(int second) { this.second = second; }
    void setWeekDay(int weekDay) { this.weekDay = weekDay; }
    void setYearDay(int yearDay) { this.yearDay = yearDay; }
    void setIsDst(int isDst) { this.isDst = isDst; }
    void setGmtOffset(int gmtOffsetSeconds) { this.gmtOffsetSeconds = gmtOffsetSeconds; }

    int getYear() { return year; }
    int getMonth() { return month; }
    int getMonthDay() { return monthDay; }
    int getHour() { return hour; }
    int getMinute() { return minute; }
    int getSecond() { return second; }
    int getWeekDay() { return weekDay; }
    int getYearDay() { return yearDay; }
    int getGmtOffset() { return gmtOffsetSeconds; }
    int getIsDst() { return isDst; }
}
