package android.app;

import android.service.notification.StatusBarNotification;
import android.util.Log;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Posts notifications and keeps their channels. Notifications are logged and kept (as
 * getActiveNotifications reports them), not yet shown in Notification Center; channels and
 * groups are kept for the process, in creation order, and alert nothing.
 */
public class NotificationManager {
    public static final int IMPORTANCE_UNSPECIFIED = -1000;
    public static final int IMPORTANCE_NONE = 0;
    public static final int IMPORTANCE_MIN = 1;
    public static final int IMPORTANCE_LOW = 2;
    public static final int IMPORTANCE_DEFAULT = 3;
    public static final int IMPORTANCE_HIGH = 4;
    public static final int IMPORTANCE_MAX = 5;
    public static final int INTERRUPTION_FILTER_ALL = 1;

    private final Map<String, NotificationChannel> mChannels = new LinkedHashMap<>();
    private final Map<String, NotificationChannelGroup> mGroups = new LinkedHashMap<>();
    private final Map<String, StatusBarNotification> mActive = new LinkedHashMap<>();  // key: tag|id

    NotificationManager() {}

    // ---------------------------------------------------------------- channels

    /** As on Android: creating an existing channel updates only its name and description. */
    public synchronized void createNotificationChannel(NotificationChannel channel) {
        NotificationChannel existing = mChannels.get(channel.getId());
        if (existing != null) {
            existing.setName(channel.getName());
            existing.setDescription(channel.getDescription());
            return;
        }
        mChannels.put(channel.getId(), channel);
    }

    public void createNotificationChannels(List<NotificationChannel> channels) {
        for (NotificationChannel c : channels) createNotificationChannel(c);
    }

    public synchronized NotificationChannel getNotificationChannel(String channelId) { return mChannels.get(channelId); }
    public synchronized List<NotificationChannel> getNotificationChannels() { return new ArrayList<>(mChannels.values()); }
    public synchronized void deleteNotificationChannel(String channelId) { mChannels.remove(channelId); }

    public synchronized void createNotificationChannelGroup(NotificationChannelGroup group) {
        mGroups.put(group.getId(), group);
    }

    public void createNotificationChannelGroups(List<NotificationChannelGroup> groups) {
        for (NotificationChannelGroup g : groups) createNotificationChannelGroup(g);
    }

    public synchronized NotificationChannelGroup getNotificationChannelGroup(String groupId) {
        NotificationChannelGroup g = mGroups.get(groupId);
        if (g != null) fillChannels(g);
        return g;
    }

    public synchronized List<NotificationChannelGroup> getNotificationChannelGroups() {
        for (NotificationChannelGroup g : mGroups.values()) fillChannels(g);
        return new ArrayList<>(mGroups.values());
    }

    public synchronized void deleteNotificationChannelGroup(String groupId) {
        mGroups.remove(groupId);
        mChannels.values().removeIf(c -> groupId.equals(c.getGroup()));
    }

    private void fillChannels(NotificationChannelGroup g) {
        g.mChannels.clear();
        for (NotificationChannel c : mChannels.values()) {
            if (g.getId().equals(c.getGroup())) g.mChannels.add(c);
        }
    }

    // ---------------------------------------------------------------- notifications

    public void notify(int id, Notification notification) { notify(null, id, notification); }

    public synchronized void notify(String tag, int id, Notification notification) {
        String pkg = ActivityThread.currentApplication() == null ? ""
                : ActivityThread.currentApplication().getPackageName();
        mActive.put(tag + "|" + id, new StatusBarNotification(pkg, id, tag, notification, System.currentTimeMillis()));
        Log.i("NotificationManager", "notification " + id + ": " + notification.extras.getCharSequence(Notification.EXTRA_TITLE)
                + " / " + notification.extras.getCharSequence(Notification.EXTRA_TEXT));
    }

    public void cancel(int id) { cancel(null, id); }
    public synchronized void cancel(String tag, int id) { mActive.remove(tag + "|" + id); }
    public synchronized void cancelAll() { mActive.clear(); }

    public synchronized StatusBarNotification[] getActiveNotifications() {
        return mActive.values().toArray(new StatusBarNotification[0]);
    }

    public boolean areNotificationsEnabled() { return true; }
    public boolean areNotificationsPaused() { return false; }
    public int getImportance() { return IMPORTANCE_DEFAULT; }
    public int getCurrentInterruptionFilter() { return INTERRUPTION_FILTER_ALL; }
    public boolean isNotificationPolicyAccessGranted() { return false; }
    public boolean canUseFullScreenIntent() { return false; }
}
