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
    public void setStreamVolume(int streamType, int index, int flags) {}
    public boolean isMusicActive() { return false; }
    public boolean isWiredHeadsetOn() { return false; }
    public boolean isBluetoothA2dpOn() { return false; }
    public int requestAudioFocus(OnAudioFocusChangeListener l, int streamType, int durationHint) { return AUDIOFOCUS_REQUEST_GRANTED; }
    public int abandonAudioFocus(OnAudioFocusChangeListener l) { return AUDIOFOCUS_REQUEST_GRANTED; }
}
