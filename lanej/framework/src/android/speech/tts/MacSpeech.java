package android.speech.tts;

/**
 * @hide One TextToSpeech's native speaker: AVSpeechSynthesizer in libdenizen-speech.dylib
 * (denizen_speech.mm), opened the first time any app speaks or asks about voices, so apps that
 * never speak never load AVFoundation. Utterances queue natively and are spoken one at a time;
 * their events come back on the main thread through onEvent.
 */
final class MacSpeech {
    static final int EVENT_START = 1;
    static final int EVENT_DONE = 2;
    static final int EVENT_STOPPED = 3;
    static final int EVENT_ERROR = 4;

    /** Told each utterance's start, end (done), stop (arg 1 when it had started) or error. */
    interface Listener {
        void onEvent(int type, String utteranceId, int arg);
    }

    private static boolean sLoaded;

    private final Listener mListener;
    private long mPeer;

    MacSpeech(Listener listener) {
        ensureLoaded();
        mListener = listener;
        mPeer = nativeCreate(this);
    }

    static synchronized void ensureLoaded() {
        if (sLoaded) return;
        nativeLoad();  // throws UnsatisfiedLinkError, with the reason, when the library is missing
        sLoaded = true;
    }

    synchronized void speak(String text, String utteranceId, float rate, float pitch, float volume, String voiceId,
            boolean flush) {
        if (mPeer != 0) nativeSpeak(mPeer, text, utteranceId, rate, pitch, volume, voiceId, flush);
    }

    synchronized void silence(long durationMs, String utteranceId, boolean flush) {
        if (mPeer != 0) nativeSilence(mPeer, durationMs, utteranceId, flush);
    }

    synchronized void stop() {
        if (mPeer != 0) nativeStop(mPeer);
    }

    synchronized boolean isSpeaking() {
        return mPeer != 0 && nativeIsSpeaking(mPeer);
    }

    /** Stops without reporting, and frees the native speaker; later calls do nothing. */
    synchronized void destroy() {
        if (mPeer == 0) return;
        nativeDestroy(mPeer);
        mPeer = 0;
    }

    /** The Mac's voices, four strings each: identifier, BCP 47 language, name, quality (1 to 3). */
    static String[] voices() {
        ensureLoaded();
        return nativeVoices();
    }

    /** The identifier of the voice for the Mac's own language, or null. */
    static String defaultVoice() {
        ensureLoaded();
        return nativeDefaultVoice();
    }

    /** From native code, on the main thread. */
    private void onEvent(int type, String utteranceId, int arg) {
        mListener.onEvent(type, utteranceId, arg);
    }

    private static native void nativeLoad();
    private static native long nativeCreate(MacSpeech peer);
    private static native void nativeSpeak(long peer, String text, String utteranceId, float rate, float pitch,
            float volume, String voiceId, boolean flush);
    private static native void nativeSilence(long peer, long durationMs, String utteranceId, boolean flush);
    private static native void nativeStop(long peer);
    private static native boolean nativeIsSpeaking(long peer);
    private static native void nativeDestroy(long peer);
    private static native String[] nativeVoices();
    private static native String nativeDefaultVoice();
}
