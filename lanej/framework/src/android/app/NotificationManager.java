package android.app;

import android.util.Log;
import java.util.HashMap;
import java.util.Map;

/** Posts notifications. They are logged and kept, not yet shown in Notification Center. */
public class NotificationManager {
    public static final int IMPORTANCE_NONE = 0;
    public static final int IMPORTANCE_MIN = 1;
    public static final int IMPORTANCE_LOW = 2;
    public static final int IMPORTANCE_DEFAULT = 3;
    public static final int IMPORTANCE_HIGH = 4;

    private final Map<String, NotificationChannel> mChannels = new HashMap<>();
    private final Map<Integer, Notification> mActive = new HashMap<>();

    NotificationManager() {}

    public void createNotificationChannel(NotificationChannel channel) { mChannels.put(channel.getId(), channel); }
    public NotificationChannel getNotificationChannel(String channelId) { return mChannels.get(channelId); }
    public void deleteNotificationChannel(String channelId) { mChannels.remove(channelId); }
    public void notify(int id, Notification notification) { notify(null, id, notification); }

    public void notify(String tag, int id, Notification notification) {
        mActive.put(id, notification);
        Log.i("NotificationManager", "notification " + id + ": " + notification.extras.getCharSequence(Notification.EXTRA_TITLE)
                + " / " + notification.extras.getCharSequence(Notification.EXTRA_TEXT));
    }

    public void cancel(int id) { mActive.remove(id); }
    public void cancel(String tag, int id) { mActive.remove(id); }
    public void cancelAll() { mActive.clear(); }
    public boolean areNotificationsEnabled() { return true; }
}
