package android.app;

import android.media.AudioAttributes;
import android.net.Uri;

/**
 * A category of notifications and how they alert. Kept by NotificationManager; nothing is
 * shown on the Mac yet, so the alerting settings are recorded and reported back as set.
 */
public final class NotificationChannel {
    public static final String DEFAULT_CHANNEL_ID = "miscellaneous";

    private final String mId;
    private CharSequence mName;
    private int mImportance;
    private String mDescription;
    private String mGroup;
    private boolean mShowBadge = true;
    private boolean mLights;
    private int mLightColor;
    private boolean mVibration;
    private long[] mVibrationPattern;
    private Uri mSound = android.provider.Settings.System.DEFAULT_NOTIFICATION_URI;
    private AudioAttributes mAudioAttributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    private int mLockscreenVisibility = Notification.VISIBILITY_PRIVATE;
    private boolean mBypassDnd;
    private boolean mAllowBubbles;

    public NotificationChannel(String id, CharSequence name, int importance) {
        mId = id;
        mName = name;
        mImportance = importance;
    }

    public String getId() { return mId; }
    public CharSequence getName() { return mName; }
    public void setName(CharSequence name) { mName = name; }
    public int getImportance() { return mImportance; }
    public void setImportance(int importance) { mImportance = importance; }
    public String getDescription() { return mDescription; }
    public void setDescription(String description) { mDescription = description; }
    public String getGroup() { return mGroup; }
    public void setGroup(String groupId) { mGroup = groupId; }
    public boolean canShowBadge() { return mShowBadge; }
    public void setShowBadge(boolean showBadge) { mShowBadge = showBadge; }
    public boolean shouldShowLights() { return mLights; }
    public void enableLights(boolean lights) { mLights = lights; }
    public int getLightColor() { return mLightColor; }
    public void setLightColor(int argb) { mLightColor = argb; }
    public boolean shouldVibrate() { return mVibration; }
    public void enableVibration(boolean vibration) { mVibration = vibration; }
    public long[] getVibrationPattern() { return mVibrationPattern; }

    public void setVibrationPattern(long[] pattern) {
        mVibration = pattern != null && pattern.length > 0;
        mVibrationPattern = pattern;
    }

    public Uri getSound() { return mSound; }
    public AudioAttributes getAudioAttributes() { return mAudioAttributes; }

    public void setSound(Uri sound, AudioAttributes audioAttributes) {
        mSound = sound;
        mAudioAttributes = audioAttributes;
    }

    public int getLockscreenVisibility() { return mLockscreenVisibility; }
    public void setLockscreenVisibility(int visibility) { mLockscreenVisibility = visibility; }
    public boolean canBypassDnd() { return mBypassDnd; }
    public void setBypassDnd(boolean bypassDnd) { mBypassDnd = bypassDnd; }
    public boolean canBubble() { return mAllowBubbles; }
    public void setAllowBubbles(boolean allowBubbles) { mAllowBubbles = allowBubbles; }
    public boolean isBlockable() { return true; }
    public boolean isImportanceLockedByCriticalDeviceFunction() { return false; }
    public boolean hasUserSetImportance() { return false; }
    public boolean hasUserSetSound() { return false; }
    public String getParentChannelId() { return null; }
    public String getConversationId() { return null; }
}
