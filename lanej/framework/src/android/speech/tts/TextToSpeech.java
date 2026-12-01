package android.speech.tts;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Text to speech, spoken by the Mac's voices (AVSpeechSynthesizer). The engine is ready at
 * once: OnInitListener hears SUCCESS on the main thread. Utterances queue (QUEUE_ADD) or replace
 * the queue (QUEUE_FLUSH) and are spoken one at a time, each reported to the
 * UtteranceProgressListener as started, then done or stopped. Languages and voices are the
 * Mac's installed voices. Writing speech to a file, earcons and custom sounds are not supported
 * (ERROR). AVFoundation loads the first time the app speaks or asks about voices.
 */
public class TextToSpeech {
    public static final int SUCCESS = 0;
    public static final int ERROR = -1;
    public static final int STOPPED = -2;
    public static final int ERROR_SYNTHESIS = -3;
    public static final int ERROR_SERVICE = -4;
    public static final int ERROR_OUTPUT = -5;
    public static final int ERROR_NETWORK = -6;
    public static final int ERROR_NETWORK_TIMEOUT = -7;
    public static final int ERROR_INVALID_REQUEST = -8;
    public static final int ERROR_NOT_INSTALLED_YET = -9;
    public static final int QUEUE_FLUSH = 0;
    public static final int QUEUE_ADD = 1;
    public static final int LANG_COUNTRY_VAR_AVAILABLE = 2;
    public static final int LANG_COUNTRY_AVAILABLE = 1;
    public static final int LANG_AVAILABLE = 0;
    public static final int LANG_MISSING_DATA = -1;
    public static final int LANG_NOT_SUPPORTED = -2;
    public static final String ACTION_TTS_QUEUE_PROCESSING_COMPLETED =
            "android.speech.tts.TTS_QUEUE_PROCESSING_COMPLETED";

    /** The one engine here, as getEngines and getDefaultEngine name it. */
    private static final String ENGINE_NAME = "com.apple.speech.synthesis";
    private static final String ENGINE_LABEL = "macOS Speech";
    private static final int MAX_INPUT_LENGTH = 4000;

    /** Told when the engine is ready (always SUCCESS here). */
    public interface OnInitListener {
        void onInit(int status);
    }

    /** The old per-utterance completion callback. */
    @Deprecated
    public interface OnUtteranceCompletedListener {
        void onUtteranceCompleted(String utteranceId);
    }

    /** The parameter keys and engine intents, as Android names them. */
    public class Engine {
        public static final int DEFAULT_RATE = 100;
        public static final int DEFAULT_PITCH = 100;
        public static final float DEFAULT_VOLUME = 1.0f;
        public static final float DEFAULT_PAN = 0.0f;
        public static final int DEFAULT_STREAM = 3;  // AudioManager.STREAM_MUSIC
        public static final int USE_DEFAULTS = 0;
        public static final String KEY_PARAM_UTTERANCE_ID = "utteranceId";
        public static final String KEY_PARAM_STREAM = "streamType";
        public static final String KEY_PARAM_VOLUME = "volume";
        public static final String KEY_PARAM_PAN = "pan";
        public static final String KEY_PARAM_SESSION_ID = "sessionId";
        public static final String KEY_FEATURE_NETWORK_SYNTHESIS = "networkTts";
        public static final String KEY_FEATURE_EMBEDDED_SYNTHESIS = "embeddedTts";
        public static final String KEY_FEATURE_NOT_INSTALLED = "notInstalled";
        public static final String INTENT_ACTION_TTS_SERVICE = "android.intent.action.TTS_SERVICE";
        public static final String SERVICE_META_DATA = "android.speech.tts";
        public static final String ACTION_CHECK_TTS_DATA = "android.speech.tts.engine.CHECK_TTS_DATA";
        public static final String ACTION_INSTALL_TTS_DATA = "android.speech.tts.engine.INSTALL_TTS_DATA";
        public static final String ACTION_TTS_DATA_INSTALLED = "android.speech.tts.engine.TTS_DATA_INSTALLED";
        public static final String ACTION_GET_SAMPLE_TEXT = "android.speech.tts.engine.GET_SAMPLE_TEXT";
        public static final String EXTRA_AVAILABLE_VOICES = "availableVoices";
        public static final String EXTRA_UNAVAILABLE_VOICES = "unavailableVoices";
        public static final String EXTRA_CHECK_VOICE_DATA_FOR = "checkVoiceDataFor";
        public static final String EXTRA_SAMPLE_TEXT = "sampleText";
        public static final int CHECK_VOICE_DATA_PASS = 1;
        public static final int CHECK_VOICE_DATA_FAIL = 0;
        @Deprecated public static final int CHECK_VOICE_DATA_BAD_DATA = -1;
        @Deprecated public static final int CHECK_VOICE_DATA_MISSING_DATA = -2;
        @Deprecated public static final int CHECK_VOICE_DATA_MISSING_VOLUME = -3;

        public Engine() {}
    }

    /** An installed engine. */
    public static class EngineInfo {
        public String name;
        public String label;
        public int icon;
        public boolean system;
        public int priority;

        public EngineInfo() {}

        @Override
        public String toString() { return "EngineInfo{name=" + name + "}"; }
    }

    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final Context mContext;
    private UtteranceProgressListener mProgressListener;
    private OnUtteranceCompletedListener mCompletedListener;
    private MacSpeech mSpeech;
    private float mRate = 1.0f;
    private float mPitch = 1.0f;
    private Voice mVoice;
    private Locale mLanguage;
    private List<Voice> mVoices;
    private boolean mShutdown;

    public TextToSpeech(Context context, OnInitListener listener) {
        this(context, listener, null);
    }

    /** The engine name is accepted; there is one engine here. */
    public TextToSpeech(Context context, OnInitListener listener, String engine) {
        mContext = context;
        if (listener != null) mMain.post(() -> listener.onInit(SUCCESS));
    }

    public static int getMaxSpeechInputLength() { return MAX_INPUT_LENGTH; }

    public int speak(CharSequence text, int queueMode, Bundle params, String utteranceId) {
        if (mShutdown || text == null || text.length() > MAX_INPUT_LENGTH) return ERROR;
        float volume = params == null ? Engine.DEFAULT_VOLUME : params.getFloat(Engine.KEY_PARAM_VOLUME, Engine.DEFAULT_VOLUME);
        speaker().speak(text.toString(), utteranceId, mRate, mPitch, volume, voiceId(), queueMode == QUEUE_FLUSH);
        return SUCCESS;
    }

    @Deprecated
    public int speak(String text, int queueMode, HashMap<String, String> params) {
        return speak(text, queueMode, toBundle(params), params == null ? null : params.get(Engine.KEY_PARAM_UTTERANCE_ID));
    }

    public int playSilentUtterance(long durationInMs, int queueMode, String utteranceId) {
        if (mShutdown) return ERROR;
        speaker().silence(durationInMs, utteranceId, queueMode == QUEUE_FLUSH);
        return SUCCESS;
    }

    @Deprecated
    public int playSilence(long durationInMs, int queueMode, HashMap<String, String> params) {
        return playSilentUtterance(durationInMs, queueMode,
                params == null ? null : params.get(Engine.KEY_PARAM_UTTERANCE_ID));
    }

    /** Earcons (named sounds) are not supported here. */
    public int playEarcon(String earcon, int queueMode, Bundle params, String utteranceId) { return ERROR; }
    @Deprecated
    public int playEarcon(String earcon, int queueMode, HashMap<String, String> params) { return ERROR; }
    public int addEarcon(String earcon, String packagename, int resourceId) { return ERROR; }
    public int addEarcon(String earcon, File file) { return ERROR; }
    public int addSpeech(String text, String packagename, int resourceId) { return ERROR; }
    public int addSpeech(CharSequence text, String packagename, int resourceId) { return ERROR; }
    public int addSpeech(String text, String filename) { return ERROR; }
    public int addSpeech(CharSequence text, File file) { return ERROR; }

    /** Writing speech to a file is not supported here. */
    public int synthesizeToFile(CharSequence text, Bundle params, File file, String utteranceId) { return ERROR; }

    @Deprecated
    public int synthesizeToFile(String text, HashMap<String, String> params, String filename) { return ERROR; }

    public int stop() {
        if (mSpeech != null) mSpeech.stop();
        return SUCCESS;
    }

    public boolean isSpeaking() {
        return mSpeech != null && mSpeech.isSpeaking();
    }

    /** Stops speaking and releases the engine; this object can no longer speak. */
    public void shutdown() {
        mShutdown = true;
        if (mSpeech != null) {
            mSpeech.destroy();
            mSpeech = null;
        }
    }

    /** 1.0 is the normal rate; Android's range maps onto the Mac voice's (clamped there). */
    public int setSpeechRate(float speechRate) {
        if (speechRate <= 0) return ERROR;
        mRate = speechRate;
        return SUCCESS;
    }

    /** 1.0 is the normal pitch; the Mac voice takes 0.5 to 2.0. */
    public int setPitch(float pitch) {
        if (pitch <= 0) return ERROR;
        mPitch = pitch;
        return SUCCESS;
    }

    public int setAudioAttributes(AudioAttributes audioAttributes) {
        return audioAttributes == null ? ERROR : SUCCESS;
    }

    /** Chooses the best Mac voice for loc (its country's, else its language's) and returns the availability. */
    public int setLanguage(Locale loc) {
        if (loc == null) return LANG_NOT_SUPPORTED;
        int availability = isLanguageAvailable(loc);
        if (availability < LANG_AVAILABLE) return availability;
        Voice best = null;
        for (Voice v : voices()) {
            if (!v.getLocale().getLanguage().equals(loc.getLanguage())) continue;
            boolean country = v.getLocale().getCountry().equals(loc.getCountry());
            if (best == null || (country && !best.getLocale().getCountry().equals(loc.getCountry()))
                    || (country == best.getLocale().getCountry().equals(loc.getCountry())
                            && v.getQuality() > best.getQuality())) {
                best = v;
            }
        }
        mVoice = best;
        mLanguage = loc;
        return availability;
    }

    public int isLanguageAvailable(Locale loc) {
        if (loc == null) return LANG_NOT_SUPPORTED;
        boolean language = false;
        for (Voice v : voices()) {
            if (!v.getLocale().getLanguage().equals(loc.getLanguage())) continue;
            if (!loc.getCountry().isEmpty() && v.getLocale().getCountry().equals(loc.getCountry())) {
                return LANG_COUNTRY_AVAILABLE;
            }
            language = true;
        }
        return language ? LANG_AVAILABLE : LANG_NOT_SUPPORTED;
    }

    @Deprecated
    public Locale getLanguage() {
        if (mLanguage != null) return mLanguage;
        Voice v = getVoice();
        return v == null ? null : v.getLocale();
    }

    public Locale getDefaultLanguage() {
        Voice v = getDefaultVoice();
        return v == null ? Locale.getDefault() : v.getLocale();
    }

    public Set<Locale> getAvailableLanguages() {
        Set<Locale> out = new HashSet<>();
        for (Voice v : voices()) out.add(v.getLocale());
        return out;
    }

    public Set<Voice> getVoices() { return new HashSet<>(voices()); }

    public Voice getVoice() { return mVoice != null ? mVoice : getDefaultVoice(); }

    public Voice getDefaultVoice() {
        String id = MacSpeech.defaultVoice();
        for (Voice v : voices()) {
            if (v.getName().equals(id)) return v;
        }
        return voices().isEmpty() ? null : voices().get(0);
    }

    public int setVoice(Voice voice) {
        if (voice == null) return ERROR;
        for (Voice v : voices()) {
            if (v.getName().equals(voice.getName())) {
                mVoice = v;
                mLanguage = v.getLocale();
                return SUCCESS;
            }
        }
        return ERROR;
    }

    @Deprecated
    public Set<String> getFeatures(Locale locale) { return new HashSet<>(); }

    public List<EngineInfo> getEngines() {
        EngineInfo info = new EngineInfo();
        info.name = ENGINE_NAME;
        info.label = ENGINE_LABEL;
        info.system = true;
        List<EngineInfo> out = new ArrayList<>();
        out.add(info);
        return out;
    }

    public String getDefaultEngine() { return ENGINE_NAME; }
    @Deprecated public boolean areDefaultsEnforced() { return false; }
    @Deprecated public int setEngineByPackageName(String enginePackageName) { return SUCCESS; }

    public int setOnUtteranceProgressListener(UtteranceProgressListener listener) {
        mProgressListener = listener;
        return SUCCESS;
    }

    @Deprecated
    public int setOnUtteranceCompletedListener(OnUtteranceCompletedListener listener) {
        mCompletedListener = listener;
        return SUCCESS;
    }

    private synchronized MacSpeech speaker() {
        if (mSpeech == null) mSpeech = new MacSpeech(this::onEvent);
        return mSpeech;
    }

    private String voiceId() { return mVoice == null ? null : mVoice.getName(); }

    /** The Mac's voices as Android Voices, read once. */
    private synchronized List<Voice> voices() {
        if (mVoices != null) return mVoices;
        String[] raw = MacSpeech.voices();
        List<Voice> out = new ArrayList<>();
        for (int i = 0; i + 3 < raw.length; i += 4) {
            int quality;
            switch (raw[i + 3]) {
                case "3": quality = Voice.QUALITY_VERY_HIGH; break;
                case "2": quality = Voice.QUALITY_HIGH; break;
                default: quality = Voice.QUALITY_NORMAL; break;
            }
            out.add(new Voice(raw[i], Locale.forLanguageTag(raw[i + 1]), quality, Voice.LATENCY_NORMAL, false,
                    Collections.<String>emptySet()));
        }
        mVoices = Collections.unmodifiableList(out);
        return mVoices;
    }

    /** From MacSpeech, on the main thread. */
    private void onEvent(int type, String utteranceId, int arg) {
        if (mShutdown) return;
        UtteranceProgressListener l = mProgressListener;
        switch (type) {
            case MacSpeech.EVENT_START:
                if (l != null) l.onStart(utteranceId);
                break;
            case MacSpeech.EVENT_DONE:
                if (l != null) l.onDone(utteranceId);
                if (mCompletedListener != null) mCompletedListener.onUtteranceCompleted(utteranceId);
                break;
            case MacSpeech.EVENT_STOPPED:
                if (l != null) l.onStop(utteranceId, arg != 0);
                break;
            case MacSpeech.EVENT_ERROR:
                if (l != null) l.onError(utteranceId, ERROR_SYNTHESIS);
                break;
            default:
                throw new IllegalStateException("unknown speech event " + type);
        }
    }

    private static Bundle toBundle(HashMap<String, String> params) {
        Bundle b = new Bundle();
        if (params == null) return b;
        String volume = params.get(Engine.KEY_PARAM_VOLUME);
        if (volume != null) {
            try {
                b.putFloat(Engine.KEY_PARAM_VOLUME, Float.parseFloat(volume));
            } catch (NumberFormatException e) {
                b.putFloat(Engine.KEY_PARAM_VOLUME, Engine.DEFAULT_VOLUME);  // as Android ignores a bad value
            }
        }
        return b;
    }
}
