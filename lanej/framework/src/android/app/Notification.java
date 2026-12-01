package android.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.util.ArrayList;

/** A notification. Built and kept; showing it on the Mac is not wired yet. */
public class Notification implements android.os.Parcelable {
    /** Notifications travel in Bundles as Parcelables (AndroidX keeps Notification[] as Parcelable[]). */
    public static final android.os.Parcelable.Creator<Notification> CREATOR =
            new android.os.Parcelable.Creator<Notification>() {
                @Override
                public Notification createFromParcel(android.os.Parcel in) {
                    Notification n = new Notification();
                    n.flags = in.readInt();
                    n.icon = in.readInt();
                    n.number = in.readInt();
                    n.when = in.readLong();
                    n.priority = in.readInt();
                    n.visibility = in.readInt();
                    n.color = in.readInt();
                    Bundle b = in.readBundle();
                    if (b != null) n.extras = b;
                    return n;
                }

                @Override
                public Notification[] newArray(int size) { return new Notification[size]; }
            };

    @Override public int describeContents() { return 0; }

    /** The fields a receiver of the parcel reads back; PendingIntents and views stay behind. */
    @Override
    public void writeToParcel(android.os.Parcel out, int parcelFlags) {
        out.writeInt(flags);
        out.writeInt(icon);
        out.writeInt(number);
        out.writeLong(when);
        out.writeInt(priority);
        out.writeInt(visibility);
        out.writeInt(color);
        out.writeBundle(extras);
    }

    public static final int FLAG_SHOW_LIGHTS = 0x00000001;
    public static final int FLAG_ONGOING_EVENT = 0x00000002;
    public static final int FLAG_INSISTENT = 0x00000004;
    public static final int FLAG_ONLY_ALERT_ONCE = 0x00000008;
    public static final int FLAG_AUTO_CANCEL = 0x00000010;
    public static final int FLAG_NO_CLEAR = 0x00000020;
    public static final int FLAG_FOREGROUND_SERVICE = 0x00000040;
    public static final int FLAG_HIGH_PRIORITY = 0x00000080;
    public static final int FLAG_LOCAL_ONLY = 0x00000100;
    public static final int FLAG_GROUP_SUMMARY = 0x00000200;
    public static final int FLAG_BUBBLE = 0x00001000;
    public static final int PRIORITY_MIN = -2;
    public static final int PRIORITY_LOW = -1;
    public static final int PRIORITY_DEFAULT = 0;
    public static final int PRIORITY_HIGH = 1;
    public static final int PRIORITY_MAX = 2;
    public static final int VISIBILITY_SECRET = -1;
    public static final int VISIBILITY_PRIVATE = 0;
    public static final int VISIBILITY_PUBLIC = 1;
    public static final int DEFAULT_SOUND = 1;
    public static final int DEFAULT_VIBRATE = 2;
    public static final int DEFAULT_LIGHTS = 4;
    public static final int DEFAULT_ALL = ~0;
    public static final int STREAM_DEFAULT = -1;
    public static final int COLOR_DEFAULT = 0;
    public static final AudioAttributes AUDIO_ATTRIBUTES_DEFAULT = new AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build();
    public static final int BADGE_ICON_NONE = 0;
    public static final int BADGE_ICON_SMALL = 1;
    public static final int BADGE_ICON_LARGE = 2;
    public static final int GROUP_ALERT_ALL = 0;
    public static final int GROUP_ALERT_SUMMARY = 1;
    public static final int GROUP_ALERT_CHILDREN = 2;
    public static final String CATEGORY_CALL = "call";
    public static final String CATEGORY_MESSAGE = "msg";
    public static final String CATEGORY_EMAIL = "email";
    public static final String CATEGORY_EVENT = "event";
    public static final String CATEGORY_PROMO = "promo";
    public static final String CATEGORY_ALARM = "alarm";
    public static final String CATEGORY_PROGRESS = "progress";
    public static final String CATEGORY_SOCIAL = "social";
    public static final String CATEGORY_ERROR = "err";
    public static final String CATEGORY_TRANSPORT = "transport";
    public static final String CATEGORY_SYSTEM = "sys";
    public static final String CATEGORY_SERVICE = "service";
    public static final String CATEGORY_REMINDER = "reminder";
    public static final String CATEGORY_RECOMMENDATION = "recommendation";
    public static final String CATEGORY_STATUS = "status";
    public static final String EXTRA_TITLE = "android.title";
    public static final String EXTRA_TITLE_BIG = "android.title.big";
    public static final String EXTRA_TEXT = "android.text";
    public static final String EXTRA_SUB_TEXT = "android.subText";
    public static final String EXTRA_INFO_TEXT = "android.infoText";
    public static final String EXTRA_BIG_TEXT = "android.bigText";
    public static final String EXTRA_SUMMARY_TEXT = "android.summaryText";
    public static final String EXTRA_PROGRESS = "android.progress";
    public static final String EXTRA_PROGRESS_MAX = "android.progressMax";
    public static final String EXTRA_PROGRESS_INDETERMINATE = "android.progressIndeterminate";
    public static final String EXTRA_SHOW_WHEN = "android.showWhen";
    public static final String EXTRA_SHOW_CHRONOMETER = "android.showChronometer";
    public static final String EXTRA_PEOPLE = "android.people";
    public static final String EXTRA_TEMPLATE = "android.template";
    public static final String EXTRA_MEDIA_SESSION = "android.mediaSession";

    public int flags;
    public int icon;
    public int iconLevel;
    public int number;
    public long when;
    public CharSequence tickerText;
    public PendingIntent contentIntent;
    public PendingIntent deleteIntent;
    public PendingIntent fullScreenIntent;
    public Bundle extras = new Bundle();
    public int priority;
    public int visibility;
    public String category;
    public int color = COLOR_DEFAULT;
    public int defaults;
    public Uri sound;
    @Deprecated public int audioStreamType = STREAM_DEFAULT;
    public AudioAttributes audioAttributes;
    public long[] vibrate;
    public int ledARGB;
    public int ledOnMS;
    public int ledOffMS;
    public RemoteViews contentView;
    public RemoteViews bigContentView;
    public RemoteViews headsUpContentView;
    public Bitmap largeIcon;
    public Action[] actions;
    public Notification publicVersion;

    private String mGroupKey;
    private String mSortKey;
    private String mShortcutId;
    private long mTimeout;
    private int mBadgeIcon;
    private int mGroupAlertBehavior = GROUP_ALERT_ALL;
    private Icon mSmallIcon;
    private Icon mLargeIcon;
    private BubbleMetadata mBubbleMetadata;

    public Notification() {
        when = System.currentTimeMillis();
    }

    public String getChannelId() { return extras.getString("denizen.channel"); }
    public String getGroup() { return mGroupKey; }
    public String getSortKey() { return mSortKey; }
    public String getShortcutId() { return mShortcutId; }
    public long getTimeoutAfter() { return mTimeout; }
    public int getBadgeIconType() { return mBadgeIcon; }
    public int getGroupAlertBehavior() { return mGroupAlertBehavior; }
    public Icon getSmallIcon() { return mSmallIcon; }
    public Icon getLargeIcon() { return mLargeIcon; }
    public BubbleMetadata getBubbleMetadata() { return mBubbleMetadata; }

    /** A button on a notification. */
    public static class Action {
        public static final int SEMANTIC_ACTION_NONE = 0;
        public static final int SEMANTIC_ACTION_REPLY = 1;
        public static final int SEMANTIC_ACTION_MARK_AS_READ = 2;
        public static final int SEMANTIC_ACTION_MARK_AS_UNREAD = 3;
        public static final int SEMANTIC_ACTION_DELETE = 4;
        public static final int SEMANTIC_ACTION_ARCHIVE = 5;
        public static final int SEMANTIC_ACTION_MUTE = 6;
        public static final int SEMANTIC_ACTION_UNMUTE = 7;
        public static final int SEMANTIC_ACTION_THUMBS_UP = 8;
        public static final int SEMANTIC_ACTION_THUMBS_DOWN = 9;
        public static final int SEMANTIC_ACTION_CALL = 10;

        @Deprecated public int icon;
        public CharSequence title;
        public PendingIntent actionIntent;
        private final Icon mIcon;
        private final Bundle mExtras;
        private final boolean mAllowGeneratedReplies;
        private final int mSemanticAction;
        private final boolean mContextual;
        private final boolean mAuthenticationRequired;
        private final RemoteInput[] mRemoteInputs;

        @Deprecated
        public Action(int icon, CharSequence title, PendingIntent intent) {
            this(null, title, intent, new Bundle(), true, SEMANTIC_ACTION_NONE, false, false, null);
            this.icon = icon;
        }

        private Action(Icon icon, CharSequence title, PendingIntent intent, Bundle extras, boolean allowGeneratedReplies,
                int semanticAction, boolean contextual, boolean authenticationRequired, RemoteInput[] remoteInputs) {
            mIcon = icon;
            this.title = title;
            actionIntent = intent;
            mExtras = extras;
            mAllowGeneratedReplies = allowGeneratedReplies;
            mSemanticAction = semanticAction;
            mContextual = contextual;
            mAuthenticationRequired = authenticationRequired;
            mRemoteInputs = remoteInputs;
        }

        public Icon getIcon() { return mIcon; }
        public Bundle getExtras() { return mExtras; }
        public boolean getAllowGeneratedReplies() { return mAllowGeneratedReplies; }
        public int getSemanticAction() { return mSemanticAction; }
        public boolean isContextual() { return mContextual; }
        public boolean isAuthenticationRequired() { return mAuthenticationRequired; }
        public RemoteInput[] getRemoteInputs() { return mRemoteInputs; }
        public RemoteInput[] getDataOnlyRemoteInputs() { return null; }

        /** Builds an Action. */
        public static final class Builder {
            private final Icon mIcon;
            private final CharSequence mTitle;
            private final PendingIntent mIntent;
            private final Bundle mExtras = new Bundle();
            private final ArrayList<RemoteInput> mRemoteInputs = new ArrayList<>();
            private boolean mAllowGeneratedReplies = true;
            private int mSemanticAction = SEMANTIC_ACTION_NONE;
            private boolean mContextual;
            private boolean mAuthenticationRequired;

            @Deprecated
            public Builder(int icon, CharSequence title, PendingIntent intent) {
                this((Icon) null, title, intent);
            }

            public Builder(Icon icon, CharSequence title, PendingIntent intent) {
                mIcon = icon;
                mTitle = title;
                mIntent = intent;
            }

            public Builder(Action action) {
                this(action.getIcon(), action.title, action.actionIntent);
                mExtras.putAll(action.getExtras());
            }

            public Builder addExtras(Bundle extras) { if (extras != null) mExtras.putAll(extras); return this; }
            public Bundle getExtras() { return mExtras; }
            public Builder addRemoteInput(RemoteInput remoteInput) { mRemoteInputs.add(remoteInput); return this; }
            public Builder setAllowGeneratedReplies(boolean allow) { mAllowGeneratedReplies = allow; return this; }
            public Builder setSemanticAction(int semanticAction) { mSemanticAction = semanticAction; return this; }
            public Builder setContextual(boolean isContextual) { mContextual = isContextual; return this; }
            public Builder setAuthenticationRequired(boolean required) { mAuthenticationRequired = required; return this; }
            public Builder setEmphasisHint(int hint) { return this; }
            public Builder setStyleHint(int hint) { return this; }

            public Action build() {
                return new Action(mIcon, mTitle, mIntent, mExtras, mAllowGeneratedReplies, mSemanticAction,
                        mContextual, mAuthenticationRequired,
                        mRemoteInputs.isEmpty() ? null : mRemoteInputs.toArray(new RemoteInput[0]));
            }
        }
    }

    /** How a conversation shows as a bubble (kept, not shown). */
    public static final class BubbleMetadata {
        private final PendingIntent mIntent;
        private final Icon mIcon;
        private final String mShortcutId;
        private int mDesiredHeight;
        private int mFlags;
        private PendingIntent mDeleteIntent;

        private BubbleMetadata(PendingIntent intent, Icon icon, String shortcutId) {
            mIntent = intent;
            mIcon = icon;
            mShortcutId = shortcutId;
        }

        public PendingIntent getIntent() { return mIntent; }
        public Icon getIcon() { return mIcon; }
        public String getShortcutId() { return mShortcutId; }
        public int getDesiredHeight() { return mDesiredHeight; }
        public int getDesiredHeightResId() { return 0; }
        public PendingIntent getDeleteIntent() { return mDeleteIntent; }
        public boolean getAutoExpandBubble() { return (mFlags & 1) != 0; }
        public boolean isNotificationSuppressed() { return (mFlags & 2) != 0; }

        /** Builds a BubbleMetadata. */
        public static final class Builder {
            private final BubbleMetadata mMeta;

            public Builder(PendingIntent intent, Icon icon) { mMeta = new BubbleMetadata(intent, icon, null); }
            public Builder(String shortcutId) { mMeta = new BubbleMetadata(null, null, shortcutId); }

            public Builder setDesiredHeight(int height) { mMeta.mDesiredHeight = height; return this; }
            public Builder setDesiredHeightResId(int heightResId) { return this; }
            public Builder setDeleteIntent(PendingIntent deleteIntent) { mMeta.mDeleteIntent = deleteIntent; return this; }
            public Builder setAutoExpandBubble(boolean v) { mMeta.mFlags = v ? mMeta.mFlags | 1 : mMeta.mFlags & ~1; return this; }
            public Builder setSuppressNotification(boolean v) { mMeta.mFlags = v ? mMeta.mFlags | 2 : mMeta.mFlags & ~2; return this; }
            public Builder setSuppressableBubble(boolean v) { return this; }
            public BubbleMetadata build() { return mMeta; }
        }
    }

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

    /** Transport controls for a media session (kept; notifications are not shown on the Mac yet). */
    public static class MediaStyle extends Style {
        private android.media.session.MediaSession.Token mToken;
        private int[] mActionsToShowInCompact;

        public MediaStyle() {}
        public MediaStyle(Builder builder) {}
        public MediaStyle setShowActionsInCompactView(int... actions) { mActionsToShowInCompact = actions; return this; }
        public MediaStyle setMediaSession(android.media.session.MediaSession.Token token) { mToken = token; return this; }
        public MediaStyle setRemotePlaybackInfo(CharSequence deviceName, int iconResource, PendingIntent chipIntent) { return this; }
    }

    /** A large picture in the expanded notification. */
    public static class BigPictureStyle extends Style {
        public BigPictureStyle() {}
        public BigPictureStyle(Builder builder) {}
        public BigPictureStyle setBigContentTitle(CharSequence title) { return this; }
        public BigPictureStyle setSummaryText(CharSequence cs) { return this; }
        public BigPictureStyle bigPicture(Bitmap b) { return this; }
        public BigPictureStyle bigPicture(Icon icon) { return this; }
        public BigPictureStyle bigLargeIcon(Bitmap b) { return this; }
        public BigPictureStyle bigLargeIcon(Icon icon) { return this; }
        public BigPictureStyle showBigPictureWhenCollapsed(boolean show) { return this; }
    }

    /** Several lines of text in the expanded notification. */
    public static class InboxStyle extends Style {
        public InboxStyle() {}
        public InboxStyle(Builder builder) {}
        public InboxStyle setBigContentTitle(CharSequence title) { return this; }
        public InboxStyle setSummaryText(CharSequence cs) { return this; }
        public InboxStyle addLine(CharSequence cs) { return this; }
    }

    /** The system's decorations around custom content views. */
    public static class DecoratedCustomViewStyle extends Style {
        public DecoratedCustomViewStyle() {}
    }

    public static class DecoratedMediaCustomViewStyle extends MediaStyle {
        public DecoratedMediaCustomViewStyle() {}
    }

    /** Builds a Notification. */
    public static class Builder {
        private final Notification mN = new Notification();
        private final ArrayList<Action> mActions = new ArrayList<>();

        public Builder(Context context) {}

        public Builder(Context context, String channelId) {
            mN.extras.putString("denizen.channel", channelId);
        }

        public Builder setContentTitle(CharSequence title) { mN.extras.putCharSequence(EXTRA_TITLE, title); return this; }
        public Builder setContentText(CharSequence text) { mN.extras.putCharSequence(EXTRA_TEXT, text); return this; }
        public Builder setSubText(CharSequence text) { mN.extras.putCharSequence(EXTRA_SUB_TEXT, text); return this; }
        public Builder setContentInfo(CharSequence info) { mN.extras.putCharSequence(EXTRA_INFO_TEXT, info); return this; }
        public Builder setSettingsText(CharSequence text) { return this; }
        public Builder setShortCriticalText(String text) { return this; }
        public Builder setTicker(CharSequence tickerText) { mN.tickerText = tickerText; return this; }
        public Builder setTicker(CharSequence tickerText, RemoteViews views) { mN.tickerText = tickerText; return this; }
        public Builder setSmallIcon(int icon) { mN.icon = icon; return this; }
        public Builder setSmallIcon(int icon, int level) { mN.icon = icon; mN.iconLevel = level; return this; }
        public Builder setSmallIcon(Icon icon) { mN.mSmallIcon = icon; return this; }
        public Builder setLargeIcon(Bitmap b) { mN.largeIcon = b; return this; }
        public Builder setLargeIcon(Icon icon) { mN.mLargeIcon = icon; return this; }
        public Builder setContent(RemoteViews views) { mN.contentView = views; return this; }
        public Builder setCustomContentView(RemoteViews views) { mN.contentView = views; return this; }
        public Builder setCustomBigContentView(RemoteViews views) { mN.bigContentView = views; return this; }
        public Builder setCustomHeadsUpContentView(RemoteViews views) { mN.headsUpContentView = views; return this; }
        public Builder setContentIntent(PendingIntent intent) { mN.contentIntent = intent; return this; }
        public Builder setDeleteIntent(PendingIntent intent) { mN.deleteIntent = intent; return this; }
        public Builder setFullScreenIntent(PendingIntent intent, boolean highPriority) {
            mN.fullScreenIntent = intent;
            flag(FLAG_HIGH_PRIORITY, highPriority);
            return this;
        }
        public Builder setOngoing(boolean ongoing) { flag(FLAG_ONGOING_EVENT, ongoing); return this; }
        public Builder setAutoCancel(boolean autoCancel) { flag(FLAG_AUTO_CANCEL, autoCancel); return this; }
        public Builder setOnlyAlertOnce(boolean onlyAlertOnce) { flag(FLAG_ONLY_ALERT_ONCE, onlyAlertOnce); return this; }
        public Builder setLocalOnly(boolean localOnly) { flag(FLAG_LOCAL_ONLY, localOnly); return this; }
        public Builder setGroupSummary(boolean isGroupSummary) { flag(FLAG_GROUP_SUMMARY, isGroupSummary); return this; }
        public Builder setWhen(long when) { mN.when = when; return this; }
        public Builder setShowWhen(boolean show) { mN.extras.putBoolean(EXTRA_SHOW_WHEN, show); return this; }
        public Builder setUsesChronometer(boolean b) { mN.extras.putBoolean(EXTRA_SHOW_CHRONOMETER, b); return this; }
        public Builder setChronometerCountDown(boolean countDown) { return this; }
        public Builder setPriority(int pri) { mN.priority = pri; return this; }
        public Builder setVisibility(int visibility) { mN.visibility = visibility; return this; }
        public Builder setPublicVersion(Notification n) { mN.publicVersion = n; return this; }
        public Builder setCategory(String category) { mN.category = category; return this; }
        public Builder setColor(int argb) { mN.color = argb; return this; }
        public Builder setColorized(boolean colorize) { return this; }
        public Builder setDefaults(int defaults) { mN.defaults = defaults; return this; }
        public Builder setSound(Uri sound) { mN.sound = sound; return this; }
        public Builder setSound(Uri sound, int streamType) { mN.sound = sound; mN.audioStreamType = streamType; return this; }
        public Builder setSound(Uri sound, AudioAttributes attributes) { mN.sound = sound; mN.audioAttributes = attributes; return this; }
        public Builder setVibrate(long[] pattern) { mN.vibrate = pattern; return this; }
        public Builder setLights(int argb, int onMs, int offMs) {
            mN.ledARGB = argb;
            mN.ledOnMS = onMs;
            mN.ledOffMS = offMs;
            return this;
        }
        public Builder setNumber(int number) { mN.number = number; return this; }
        public Builder setGroup(String groupKey) { mN.mGroupKey = groupKey; return this; }
        public Builder setGroupAlertBehavior(int behavior) { mN.mGroupAlertBehavior = behavior; return this; }
        public Builder setSortKey(String sortKey) { mN.mSortKey = sortKey; return this; }
        public Builder setShortcutId(String shortcutId) { mN.mShortcutId = shortcutId; return this; }
        public Builder setLocusId(android.content.LocusId locusId) { return this; }
        public Builder setTimeoutAfter(long durationMs) { mN.mTimeout = durationMs; return this; }
        public Builder setBadgeIconType(int icon) { mN.mBadgeIcon = icon; return this; }
        public Builder setBubbleMetadata(BubbleMetadata data) { mN.mBubbleMetadata = data; return this; }
        public Builder setAllowSystemGeneratedContextualActions(boolean allowed) { return this; }
        public Builder setRemoteInputHistory(CharSequence[] text) { return this; }
        public Builder setForegroundServiceBehavior(int behavior) { return this; }
        public Builder addPerson(String uri) { return this; }
        public Builder addPerson(Person person) { return this; }
        public Builder setStyle(Style style) { return this; }
        public Builder setProgress(int max, int progress, boolean indeterminate) {
            mN.extras.putInt(EXTRA_PROGRESS, progress);
            mN.extras.putInt(EXTRA_PROGRESS_MAX, max);
            mN.extras.putBoolean(EXTRA_PROGRESS_INDETERMINATE, indeterminate);
            return this;
        }
        public Builder setChannelId(String channelId) { mN.extras.putString("denizen.channel", channelId); return this; }
        public Builder addAction(int icon, CharSequence title, PendingIntent intent) {
            mActions.add(new Action(icon, title, intent));
            return this;
        }
        public Builder addAction(Action action) { if (action != null) mActions.add(action); return this; }
        public Builder setActions(Action... actions) {
            mActions.clear();
            for (Action a : actions) if (a != null) mActions.add(a);
            return this;
        }
        public Builder setExtras(Bundle extras) { if (extras != null) mN.extras.putAll(extras); return this; }
        public Builder addExtras(Bundle extras) { return setExtras(extras); }
        public Bundle getExtras() { return mN.extras; }

        public Notification build() {
            mN.actions = mActions.isEmpty() ? null : mActions.toArray(new Action[0]);
            return mN;
        }

        @Deprecated
        public Notification getNotification() { return build(); }

        private void flag(int mask, boolean value) {
            mN.flags = value ? mN.flags | mask : mN.flags & ~mask;
        }
    }
}
