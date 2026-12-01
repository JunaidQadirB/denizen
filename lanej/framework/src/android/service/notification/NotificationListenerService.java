package android.service.notification;

import android.app.Service;
import android.content.ComponentName;
import android.content.Intent;
import android.os.IBinder;

/**
 * A service the system binds to report every app's notifications. Nothing here posts other apps'
 * notifications and the user cannot grant notification access, so the system never binds it:
 * its callbacks are never called, and calls that need a connection fail as on a device where
 * access was not granted.
 */
public abstract class NotificationListenerService extends Service {
    public static final String SERVICE_INTERFACE = "android.service.notification.NotificationListenerService";
    public static final int INTERRUPTION_FILTER_UNKNOWN = 0;
    public static final int INTERRUPTION_FILTER_ALL = 1;
    public static final int INTERRUPTION_FILTER_PRIORITY = 2;
    public static final int INTERRUPTION_FILTER_NONE = 3;
    public static final int INTERRUPTION_FILTER_ALARMS = 4;
    public static final int HINT_HOST_DISABLE_EFFECTS = 1;
    public static final int HINT_HOST_DISABLE_NOTIFICATION_EFFECTS = 1 << 1;
    public static final int HINT_HOST_DISABLE_CALL_EFFECTS = 1 << 2;
    public static final int REASON_CLICK = 1;
    public static final int REASON_CANCEL = 2;
    public static final int REASON_CANCEL_ALL = 3;
    public static final int REASON_APP_CANCEL = 8;
    public static final int NOTIFICATION_CHANNEL_OR_GROUP_ADDED = 1;
    public static final int NOTIFICATION_CHANNEL_OR_GROUP_UPDATED = 2;
    public static final int NOTIFICATION_CHANNEL_OR_GROUP_DELETED = 3;
    public static final String META_DATA_DEFAULT_FILTER_TYPES = "android.service.notification.default_filter_types";
    public static final String META_DATA_DISABLED_FILTER_TYPES = "android.service.notification.disabled_filter_types";
    public static final int FLAG_FILTER_TYPE_CONVERSATIONS = 1;
    public static final int FLAG_FILTER_TYPE_ALERTING = 2;
    public static final int FLAG_FILTER_TYPE_SILENT = 4;
    public static final int FLAG_FILTER_TYPE_ONGOING = 8;

    public NotificationListenerService() {}

    @Override
    public IBinder onBind(Intent intent) { return null; }

    public void onNotificationPosted(StatusBarNotification sbn) {}
    public void onNotificationPosted(StatusBarNotification sbn, RankingMap rankingMap) { onNotificationPosted(sbn); }
    public void onNotificationRemoved(StatusBarNotification sbn) {}
    public void onNotificationRemoved(StatusBarNotification sbn, RankingMap rankingMap) { onNotificationRemoved(sbn); }
    public void onNotificationRemoved(StatusBarNotification sbn, RankingMap rankingMap, int reason) {
        onNotificationRemoved(sbn, rankingMap);
    }
    public void onListenerConnected() {}
    public void onListenerDisconnected() {}
    public void onNotificationRankingUpdate(RankingMap rankingMap) {}
    public void onListenerHintsChanged(int hints) {}
    public void onInterruptionFilterChanged(int interruptionFilter) {}
    public void onSilentStatusBarIconsVisibilityChanged(boolean hideSilentStatusIcons) {}

    /** Never connected: Android logs and does nothing. */
    public final void cancelNotification(String key) {}
    public final void cancelNotifications(String[] keys) {}
    public final void cancelAllNotifications() {}
    public final void snoozeNotification(String key, long durationMs) {}
    public final void setNotificationsShown(String[] keys) {}
    public final void requestListenerHints(int hints) {}
    public final void requestInterruptionFilter(int interruptionFilter) {}
    public final void requestUnbind() {}
    public final void migrateNotificationFilter(int defaultTypes, java.util.List<String> disallowedPkgs) {}

    /** Not connected: Android returns null from these. */
    public StatusBarNotification[] getActiveNotifications() { return null; }
    public StatusBarNotification[] getActiveNotifications(String[] keys) { return null; }
    public StatusBarNotification[] getSnoozedNotifications() { return null; }
    public RankingMap getCurrentRanking() { return null; }
    public final int getCurrentListenerHints() { return 0; }
    public final int getCurrentInterruptionFilter() { return INTERRUPTION_FILTER_UNKNOWN; }

    /** There is no notification-access setting to grant, so a rebind request is refused. */
    public static void requestRebind(ComponentName componentName) {
        throw new SecurityException("Notification listener access is not available");
    }

    public static void requestUnbind(ComponentName componentName) {}

    /** The ranking of the current notifications: always empty here. */
    public static class RankingMap implements android.os.Parcelable {
        public RankingMap() {}

        public String[] getOrderedKeys() { return new String[0]; }
        public boolean getRanking(String key, Ranking outRanking) { return false; }

        @Override public int describeContents() { return 0; }
        @Override public void writeToParcel(android.os.Parcel dest, int flags) {}

        public static final Creator<RankingMap> CREATOR = new Creator<RankingMap>() {
            @Override public RankingMap createFromParcel(android.os.Parcel in) { return new RankingMap(); }
            @Override public RankingMap[] newArray(int size) { return new RankingMap[size]; }
        };
    }

    /** One notification's ranking. */
    public static class Ranking {
        public static final int VISIBILITY_NO_OVERRIDE = -1000;
        public static final int USER_SENTIMENT_NEGATIVE = -1;
        public static final int USER_SENTIMENT_NEUTRAL = 0;
        public static final int USER_SENTIMENT_POSITIVE = 1;

        private String mKey;

        public Ranking() {}

        public String getKey() { return mKey; }
        public int getRank() { return -1; }
        public boolean isAmbient() { return false; }
        public boolean matchesInterruptionFilter() { return true; }
        public int getLockscreenVisibilityOverride() { return VISIBILITY_NO_OVERRIDE; }
        public int getSuppressedVisualEffects() { return 0; }
        public int getImportance() { return android.app.NotificationManager.IMPORTANCE_DEFAULT; }
        public CharSequence getImportanceExplanation() { return null; }
        public String getOverrideGroupKey() { return null; }
        public int getUserSentiment() { return USER_SENTIMENT_NEUTRAL; }
        public boolean isSuspended() { return false; }
        public boolean canShowBadge() { return true; }
        public boolean isConversation() { return false; }
    }
}
