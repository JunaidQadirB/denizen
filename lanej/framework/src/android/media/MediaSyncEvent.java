package android.media;

/** An event a recording can start on (AudioRecord.startRecording(MediaSyncEvent)): started at once here. */
public class MediaSyncEvent {
    public static final int SYNC_EVENT_NONE = 0;
    public static final int SYNC_EVENT_PRESENTATION_COMPLETE = 1;

    private final int mType;
    private int mAudioSession;

    private MediaSyncEvent(int type) {
        mType = type;
    }

    public static MediaSyncEvent createEvent(int eventType) {
        if (eventType != SYNC_EVENT_NONE && eventType != SYNC_EVENT_PRESENTATION_COMPLETE) {
            throw new IllegalArgumentException(eventType + "is not a valid MediaSyncEvent type.");
        }
        return new MediaSyncEvent(eventType);
    }

    public MediaSyncEvent setAudioSessionId(int audioSessionId) {
        if (audioSessionId <= 0) throw new IllegalArgumentException(audioSessionId + " is not a valid session ID.");
        mAudioSession = audioSessionId;
        return this;
    }

    public int getType() { return mType; }
    public int getAudioSessionId() { return mAudioSession; }
}
