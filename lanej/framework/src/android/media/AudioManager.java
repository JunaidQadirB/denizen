package android.media;

/** The audio service: volumes as fixed values, sound effects ignored (the Mac plays none). */
public class AudioManager {
    public static final int STREAM_VOICE_CALL = 0;
    public static final int STREAM_SYSTEM = 1;
    public static final int STREAM_RING = 2;
    public static final int STREAM_MUSIC = 3;
    public static final int STREAM_ALARM = 4;
    public static final int STREAM_NOTIFICATION = 5;
    public static final int RINGER_MODE_SILENT = 0;
    public static final int RINGER_MODE_VIBRATE = 1;
    public static final int RINGER_MODE_NORMAL = 2;
    public static final int FX_KEY_CLICK = 0;
    public static final int AUDIOFOCUS_GAIN = 1;
    public static final int AUDIOFOCUS_REQUEST_GRANTED = 1;
    public static final int AUDIOFOCUS_LOSS = -1;
    public static final int AUDIOFOCUS_NONE = 0;
    public static final int AUDIOFOCUS_GAIN_TRANSIENT = 2;
    public static final int AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK = 3;
    public static final int AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE = 4;
    public static final int AUDIOFOCUS_LOSS_TRANSIENT = -2;
    public static final int AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK = -3;
    public static final int AUDIOFOCUS_REQUEST_FAILED = 0;
    public static final int AUDIOFOCUS_REQUEST_DELAYED = 2;
    public static final int AUDIO_SESSION_ID_GENERATE = 0;
    public static final int ERROR = -1;
    public static final int MODE_NORMAL = 0;
    public static final String ACTION_AUDIO_BECOMING_NOISY = "android.media.AUDIO_BECOMING_NOISY";

    /** Told when another player takes or gives back the audio focus. */
    public interface OnAudioFocusChangeListener {
        void onAudioFocusChange(int focusChange);
    }

    private int mMode = MODE_NORMAL;
    private boolean mSpeakerphoneOn;

    /** @hide */
    public AudioManager() {}

    public void playSoundEffect(int effectType) {}
    public void playSoundEffect(int effectType, float volume) {}
    public int getRingerMode() { return RINGER_MODE_NORMAL; }
    public int getMode() { return mMode; }
    /** Recorded (MODE_IN_CALL and the like change no routing on a Mac). */
    public void setMode(int mode) { mMode = mode; }
    /** Recorded; output goes to the Mac's current output device either way. */
    public void setSpeakerphoneOn(boolean on) { mSpeakerphoneOn = on; }
    public boolean isSpeakerphoneOn() { return mSpeakerphoneOn; }
    public int getStreamVolume(int streamType) { return 8; }
    public int getStreamMaxVolume(int streamType) { return 15; }
    public int getStreamMinVolume(int streamType) { return 0; }
    public float getStreamVolumeDb(int streamType, int index, int deviceType) {
        return index <= 0 ? Float.NEGATIVE_INFINITY : (float) (20 * Math.log10(index / 15.0));
    }
    public boolean isStreamMute(int streamType) { return false; }
    public boolean isVolumeFixed() { return false; }
    /** Media buttons do not reach apps here: registration is accepted and nothing is delivered. */
    @Deprecated public void registerMediaButtonEventReceiver(android.content.ComponentName eventReceiver) {}
    @Deprecated public void unregisterMediaButtonEventReceiver(android.content.ComponentName eventReceiver) {}
    @Deprecated public void registerMediaButtonEventReceiver(android.app.PendingIntent eventReceiver) {}
    @Deprecated public void unregisterMediaButtonEventReceiver(android.app.PendingIntent eventReceiver) {}
    public void setStreamVolume(int streamType, int index, int flags) {}
    public boolean isMusicActive() { return false; }
    public boolean isWiredHeadsetOn() { return false; }
    public boolean isBluetoothA2dpOn() { return false; }
    public int requestAudioFocus(OnAudioFocusChangeListener l, int streamType, int durationHint) { return AUDIOFOCUS_REQUEST_GRANTED; }
    public int abandonAudioFocus(OnAudioFocusChangeListener l) { return AUDIOFOCUS_REQUEST_GRANTED; }
    /** No other app competes for the Mac's audio here: focus is always granted and never taken away. */
    public int requestAudioFocus(AudioFocusRequest focusRequest) {
        if (focusRequest == null) throw new NullPointerException("Illegal null AudioFocusRequest");
        return AUDIOFOCUS_REQUEST_GRANTED;
    }
    public int abandonAudioFocusRequest(AudioFocusRequest focusRequest) {
        if (focusRequest == null) throw new IllegalArgumentException("Illegal null AudioFocusRequest");
        return AUDIOFOCUS_REQUEST_GRANTED;
    }

    private static final java.util.concurrent.atomic.AtomicInteger sNextSessionId = new java.util.concurrent.atomic.AtomicInteger(1);

    /** A new audio session id; effects (android.media.audiofx) are not available to attach to it. */
    public int generateAudioSessionId() { return sNextSessionId.incrementAndGet(); }
}
