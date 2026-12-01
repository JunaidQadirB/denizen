package android.speech.tts;

/**
 * Told how each utterance with an id goes: started, done, stopped or failed. Calls come on the
 * main thread here (Android makes them on a binder thread; apps post to the UI either way).
 */
public abstract class UtteranceProgressListener {
    public UtteranceProgressListener() {}

    public abstract void onStart(String utteranceId);
    public abstract void onDone(String utteranceId);
    @Deprecated
    public abstract void onError(String utteranceId);

    public void onError(String utteranceId, int errorCode) {
        onError(utteranceId);
    }

    public void onStop(String utteranceId, boolean interrupted) {}
    public void onBeginSynthesis(String utteranceId, int sampleRateInHz, int audioFormat, int channelCount) {}
    public void onAudioAvailable(String utteranceId, byte[] audio) {}
    public void onRangeStart(String utteranceId, int start, int end, int frame) {}
}
