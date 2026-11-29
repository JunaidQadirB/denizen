package android.media;

/** What a sound is for (usage) and what it is (content type), as a notification channel records. */
public final class AudioAttributes {
    public static final int USAGE_UNKNOWN = 0;
    public static final int USAGE_MEDIA = 1;
    public static final int USAGE_VOICE_COMMUNICATION = 2;
    public static final int USAGE_ALARM = 4;
    public static final int USAGE_NOTIFICATION = 5;
    public static final int USAGE_NOTIFICATION_RINGTONE = 6;
    public static final int USAGE_NOTIFICATION_EVENT = 10;
    public static final int USAGE_ASSISTANCE_SONIFICATION = 13;
    public static final int USAGE_GAME = 14;
    public static final int CONTENT_TYPE_UNKNOWN = 0;
    public static final int CONTENT_TYPE_SPEECH = 1;
    public static final int CONTENT_TYPE_MUSIC = 2;
    public static final int CONTENT_TYPE_MOVIE = 3;
    public static final int CONTENT_TYPE_SONIFICATION = 4;

    private final int mUsage;
    private final int mContentType;
    private final int mFlags;

    private AudioAttributes(int usage, int contentType, int flags) {
        mUsage = usage;
        mContentType = contentType;
        mFlags = flags;
    }

    public int getUsage() { return mUsage; }
    public int getContentType() { return mContentType; }
    public int getFlags() { return mFlags; }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof AudioAttributes)) return false;
        AudioAttributes a = (AudioAttributes) o;
        return a.mUsage == mUsage && a.mContentType == mContentType && a.mFlags == mFlags;
    }

    @Override
    public int hashCode() {
        return (mUsage * 31 + mContentType) * 31 + mFlags;
    }

    public static final class Builder {
        private int mUsage = USAGE_UNKNOWN;
        private int mContentType = CONTENT_TYPE_UNKNOWN;
        private int mFlags;

        public Builder() {}

        public Builder(AudioAttributes a) {
            mUsage = a.mUsage;
            mContentType = a.mContentType;
            mFlags = a.mFlags;
        }

        public Builder setUsage(int usage) { mUsage = usage; return this; }
        public Builder setContentType(int contentType) { mContentType = contentType; return this; }
        public Builder setFlags(int flags) { mFlags |= flags; return this; }
        public Builder setLegacyStreamType(int streamType) { return this; }
        public AudioAttributes build() { return new AudioAttributes(mUsage, mContentType, mFlags); }
    }
}
