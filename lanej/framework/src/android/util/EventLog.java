package android.util;

/** Android's binary event log. Events go to the app's log here, as text. */
public class EventLog {
    private EventLog() {}

    public static int writeEvent(int tag, int value) { return log(tag, String.valueOf(value)); }
    public static int writeEvent(int tag, long value) { return log(tag, String.valueOf(value)); }
    public static int writeEvent(int tag, float value) { return log(tag, String.valueOf(value)); }
    public static int writeEvent(int tag, String str) { return log(tag, str); }
    public static int writeEvent(int tag, Object... list) { return log(tag, java.util.Arrays.toString(list)); }

    private static int log(int tag, String text) {
        Log.i("EventLog", tag + ": " + text);
        return text.length();
    }
}
