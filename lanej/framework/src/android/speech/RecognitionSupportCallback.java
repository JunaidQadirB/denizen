package android.speech;

/** Where a recognizer reports the languages it supports. */
public interface RecognitionSupportCallback {
    void onSupportResult(RecognitionSupport recognitionSupport);

    void onError(int error);
}
