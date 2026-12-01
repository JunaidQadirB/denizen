package android.speech;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.util.concurrent.Executor;

/**
 * Speech recognition. No recognition service is installed here, so this behaves as Android does
 * on a device without one: isRecognitionAvailable is false, a recognizer can be created, and
 * startListening reports ERROR_CLIENT to the listener (Android's "bind to recognition service
 * failed" path) on the main thread.
 */
public class SpeechRecognizer {
    private static final String TAG = "SpeechRecognizer";

    public static final String RESULTS_RECOGNITION = "results_recognition";
    public static final String CONFIDENCE_SCORES = "confidence_scores";
    public static final String RESULTS_ALTERNATIVES = "results_alternatives";
    public static final String DETECTED_LANGUAGE = "detected_language";
    public static final String LANGUAGE_DETECTION_CONFIDENCE_LEVEL = "language_detection_confidence_level";
    public static final String TOP_LOCALE_ALTERNATIVES = "top_locale_alternatives";
    public static final String LANGUAGE_SWITCH_RESULT = "language_switch_result";

    public static final int ERROR_NETWORK_TIMEOUT = 1;
    public static final int ERROR_NETWORK = 2;
    public static final int ERROR_AUDIO = 3;
    public static final int ERROR_SERVER = 4;
    public static final int ERROR_CLIENT = 5;
    public static final int ERROR_SPEECH_TIMEOUT = 6;
    public static final int ERROR_NO_MATCH = 7;
    public static final int ERROR_RECOGNIZER_BUSY = 8;
    public static final int ERROR_INSUFFICIENT_PERMISSIONS = 9;
    public static final int ERROR_TOO_MANY_REQUESTS = 10;
    public static final int ERROR_SERVER_DISCONNECTED = 11;
    public static final int ERROR_LANGUAGE_NOT_SUPPORTED = 12;
    public static final int ERROR_LANGUAGE_UNAVAILABLE = 13;
    public static final int ERROR_CANNOT_CHECK_SUPPORT = 14;
    public static final int ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS = 15;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private RecognitionListener mListener;
    private boolean mDestroyed;

    private SpeechRecognizer() {}

    public static boolean isRecognitionAvailable(Context context) { return false; }
    public static boolean isOnDeviceRecognitionAvailable(Context context) { return false; }

    public static SpeechRecognizer createSpeechRecognizer(Context context) {
        return createSpeechRecognizer(context, null);
    }

    public static SpeechRecognizer createSpeechRecognizer(Context context, ComponentName serviceComponent) {
        if (context == null) throw new IllegalArgumentException("Context cannot be null");
        checkMainThread();
        return new SpeechRecognizer();
    }

    public static SpeechRecognizer createOnDeviceSpeechRecognizer(Context context) {
        return createSpeechRecognizer(context);
    }

    private static void checkMainThread() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            throw new RuntimeException("SpeechRecognizer should be used only from the application's main thread");
        }
    }

    public void setRecognitionListener(RecognitionListener listener) {
        checkMainThread();
        mListener = listener;
    }

    public void startListening(Intent recognizerIntent) {
        if (recognizerIntent == null) throw new IllegalArgumentException("intent must not be null");
        checkMainThread();
        Log.e(TAG, "no selected voice recognition service");
        reportError(ERROR_CLIENT);
    }

    public void stopListening() {
        checkMainThread();
        reportError(ERROR_CLIENT);
    }

    public void cancel() { checkMainThread(); }

    public void checkRecognitionSupport(Intent recognizerIntent, Executor executor, RecognitionSupportCallback supportListener) {
        executor.execute(() -> supportListener.onError(ERROR_CANNOT_CHECK_SUPPORT));
    }

    public void triggerModelDownload(Intent recognizerIntent) {}

    public void destroy() {
        mDestroyed = true;
        mListener = null;
    }

    private void reportError(int error) {
        mHandler.post(() -> {
            RecognitionListener l = mListener;
            if (l != null && !mDestroyed) l.onError(error);
        });
    }
}
