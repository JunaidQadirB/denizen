package android.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.os.Bundle;

/** A notification. Built and kept; showing it on the Mac is not wired yet. */
public class Notification {
    public static final int FLAG_ONGOING_EVENT = 0x00000002;
    public static final int FLAG_NO_CLEAR = 0x00000020;
    public static final int FLAG_AUTO_CANCEL = 0x00000010;
    public static final int FLAG_FOREGROUND_SERVICE = 0x00000040;
    public static final int PRIORITY_DEFAULT = 0;
    public static final int PRIORITY_LOW = -1;
    public static final int PRIORITY_HIGH = 1;
    public static final int VISIBILITY_PUBLIC = 1;
    public static final int VISIBILITY_PRIVATE = 0;
    public static final int DEFAULT_ALL = ~0;
    public static final String CATEGORY_SERVICE = "service";
    public static final String EXTRA_TITLE = "android.title";
    public static final String EXTRA_TEXT = "android.text";

    public int flags;
    public int icon;
    public long when;
    public CharSequence tickerText;
    public PendingIntent contentIntent;
    public PendingIntent deleteIntent;
    public Bundle extras = new Bundle();
    public int priority;
    public int visibility;
    public String category;
    public int color;

    public Notification() {}

    public String getChannelId() { return extras.getString("denizen.channel"); }

    /** Builds a Notification. */
    /** An expanded notification layout (big text, inbox, messaging). */
    public abstract static class Style {
        public void setBuilder(Builder builder) {}
    }

    /** Long text in the expanded notification. */
    public static class BigTextStyle extends Style {
        public BigTextStyle() {}
        public BigTextStyle(Builder builder) {}
        public BigTextStyle bigText(CharSequence cs) { return this; }
        public BigTextStyle setBigContentTitle(CharSequence title) { return this; }
        public BigTextStyle setSummaryText(CharSequence cs) { return this; }
    }

    public static class Builder {
        private final Notification mN = new Notification();

        public Builder(Context context) {}

        public Builder(Context context, String channelId) {
            mN.extras.putString("denizen.channel", channelId);
        }

        public Builder setContentTitle(CharSequence title) { mN.extras.putCharSequence(EXTRA_TITLE, title); return this; }
        public Builder setContentText(CharSequence text) { mN.extras.putCharSequence(EXTRA_TEXT, text); return this; }
        public Builder setSubText(CharSequence text) { return this; }
        public Builder setTicker(CharSequence tickerText) { mN.tickerText = tickerText; return this; }
        public Builder setSmallIcon(int icon) { mN.icon = icon; return this; }
        public Builder setSmallIcon(Icon icon) { return this; }
        public Builder setLargeIcon(Bitmap b) { return this; }
        public Builder setContentIntent(PendingIntent intent) { mN.contentIntent = intent; return this; }
        public Builder setDeleteIntent(PendingIntent intent) { mN.deleteIntent = intent; return this; }
        public Builder setOngoing(boolean ongoing) { flag(FLAG_ONGOING_EVENT, ongoing); return this; }
        public Builder setAutoCancel(boolean autoCancel) { flag(FLAG_AUTO_CANCEL, autoCancel); return this; }
        public Builder setOnlyAlertOnce(boolean onlyAlertOnce) { return this; }
        public Builder setWhen(long when) { mN.when = when; return this; }
        public Builder setShowWhen(boolean show) { return this; }
        public Builder setPriority(int pri) { mN.priority = pri; return this; }
        public Builder setVisibility(int visibility) { mN.visibility = visibility; return this; }
        public Builder setCategory(String category) { mN.category = category; return this; }
        public Builder setColor(int argb) { mN.color = argb; return this; }
        public Builder setDefaults(int defaults) { return this; }
        public Builder setStyle(Style style) { return this; }
        public Builder setProgress(int max, int progress, boolean indeterminate) { return this; }
        public Builder setChannelId(String channelId) { mN.extras.putString("denizen.channel", channelId); return this; }
        public Builder addAction(int icon, CharSequence title, PendingIntent intent) { return this; }
        public Builder setExtras(Bundle extras) { if (extras != null) mN.extras.putAll(extras); return this; }
        public Bundle getExtras() { return mN.extras; }
        public Notification build() { return mN; }

        private void flag(int mask, boolean value) {
            mN.flags = value ? mN.flags | mask : mN.flags & ~mask;
        }
    }
}
