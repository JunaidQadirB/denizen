package android.media;

import android.net.Uri;

/** The default sounds, by the URIs Android gives them (nothing plays them here yet). */
public class RingtoneManager {
    public static final int TYPE_RINGTONE = 1;
    public static final int TYPE_NOTIFICATION = 2;
    public static final int TYPE_ALARM = 4;
    public static final int TYPE_ALL = 7;

    public static Uri getDefaultUri(int type) {
        switch (type) {
            case TYPE_RINGTONE: return android.provider.Settings.System.DEFAULT_RINGTONE_URI;
            case TYPE_ALARM: return android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI;
            case TYPE_NOTIFICATION: return android.provider.Settings.System.DEFAULT_NOTIFICATION_URI;
            default: return null;
        }
    }
}
