package android.media;

import android.os.Handler;
import android.os.Looper;
import android.view.Surface;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Audio recording to a file on a Core Audio input queue (denizen_media.mm). Every audio encoder is
 * AAC here (HE-AAC for HE_AAC): Core Audio has no AMR, Opus-in-Ogg or Vorbis encoder. MPEG_4 and
 * the default write an MPEG-4 (m4a) file, THREE_GPP a 3GP file, AAC_ADTS raw ADTS; the formats with
 * no matching encoder get MPEG-4. Video recording is not supported: prepare() fails with a video
 * source. The microphone permission and a denied microphone behave as for AudioRecord.
 */
public class MediaRecorder {
    public static final int MEDIA_RECORDER_ERROR_UNKNOWN = 1;
    public static final int MEDIA_ERROR_SERVER_DIED = 100;
    public static final int MEDIA_RECORDER_INFO_UNKNOWN = 1;
    public static final int MEDIA_RECORDER_INFO_MAX_DURATION_REACHED = 800;
    public static final int MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED = 801;

    public final class AudioSource {
        private AudioSource() {}
        public static final int DEFAULT = 0;
        public static final int MIC = 1;
        public static final int VOICE_UPLINK = 2;
        public static final int VOICE_DOWNLINK = 3;
        public static final int VOICE_CALL = 4;
        public static final int CAMCORDER = 5;
        public static final int VOICE_RECOGNITION = 6;
        public static final int VOICE_COMMUNICATION = 7;
        public static final int REMOTE_SUBMIX = 8;
        public static final int UNPROCESSED = 9;
        public static final int VOICE_PERFORMANCE = 10;
    }

    public final class VideoSource {
        private VideoSource() {}
        public static final int DEFAULT = 0;
        public static final int CAMERA = 1;
        public static final int SURFACE = 2;
    }

    public final class OutputFormat {
        private OutputFormat() {}
        public static final int DEFAULT = 0;
        public static final int THREE_GPP = 1;
        public static final int MPEG_4 = 2;
        public static final int RAW_AMR = 3;
        public static final int AMR_NB = 3;
        public static final int AMR_WB = 4;
        public static final int AAC_ADTS = 6;
        public static final int MPEG_2_TS = 8;
        public static final int WEBM = 9;
        public static final int OGG = 11;
    }

    public final class AudioEncoder {
        private AudioEncoder() {}
        public static final int DEFAULT = 0;
        public static final int AMR_NB = 1;
        public static final int AMR_WB = 2;
        public static final int AAC = 3;
        public static final int HE_AAC = 4;
        public static final int AAC_ELD = 5;
        public static final int VORBIS = 6;
        public static final int OPUS = 7;
    }

    public final class VideoEncoder {
        private VideoEncoder() {}
        public static final int DEFAULT = 0;
        public static final int H263 = 1;
        public static final int H264 = 2;
        public static final int MPEG_4_SP = 3;
        public static final int VP8 = 4;
        public static final int HEVC = 5;
    }

    public interface OnErrorListener {
        void onError(MediaRecorder mr, int what, int extra);
    }

    public interface OnInfoListener {
        void onInfo(MediaRecorder mr, int what, int extra);
    }

    // Android's states.
    private static final int INITIAL = 0;
    private static final int INITIALIZED = 1;      // audio source set
    private static final int CONFIGURED = 2;       // output format set
    private static final int PREPARED = 3;
    private static final int RECORDING = 4;
    private static final int RELEASED = 5;

    private final Handler mHandler;
    private int mState = INITIAL;
    private boolean mHasVideo;
    private int mOutputFormat = OutputFormat.DEFAULT;
    private int mEncoder = AudioEncoder.DEFAULT;
    private int mSampleRate;
    private int mChannels = 1;
    private int mBitRate;
    private int mMaxDurationMs;
    private String mPath;
    private FileDescriptor mFd;
    private File mTempFile;  // recording for an output descriptor, copied into it at stop
    private long mNative;
    private OnErrorListener mOnError;
    private OnInfoListener mOnInfo;
    private final Runnable mMaxDuration = this::maxDurationReached;

    public MediaRecorder() {
        Looper looper = Looper.myLooper();
        mHandler = new Handler(looper != null ? looper : Looper.getMainLooper());
    }

    public MediaRecorder(android.content.Context context) {
        this();
    }

    public static final int getAudioSourceMax() { return AudioSource.VOICE_PERFORMANCE; }

    public void setAudioSource(int audioSource) {
        if (mState != INITIAL && mState != INITIALIZED) throw new IllegalStateException("setAudioSource called in state " + mState);
        mState = INITIALIZED;
    }

    public void setVideoSource(int videoSource) {
        if (mState != INITIAL && mState != INITIALIZED) throw new IllegalStateException("setVideoSource called in state " + mState);
        mHasVideo = true;
        mState = INITIALIZED;
    }

    public void setOutputFormat(int outputFormat) {
        if (mState != INITIALIZED) throw new IllegalStateException("setOutputFormat called in state " + mState);
        mOutputFormat = outputFormat;
        mState = CONFIGURED;
    }

    public void setAudioEncoder(int audioEncoder) {
        checkConfigured("setAudioEncoder");
        mEncoder = audioEncoder;
    }

    public void setAudioSamplingRate(int samplingRate) {
        if (samplingRate <= 0) throw new IllegalArgumentException("Audio sampling rate is not positive");
        mSampleRate = samplingRate;
    }

    public void setAudioChannels(int numChannels) {
        if (numChannels <= 0) throw new IllegalArgumentException("Number of channels is not positive");
        mChannels = Math.min(numChannels, 2);
    }

    public void setAudioEncodingBitRate(int bitRate) {
        if (bitRate <= 0) throw new IllegalArgumentException("Audio encoding bit rate is not positive");
        mBitRate = bitRate;
    }

    public void setMaxDuration(int maxDurationMs) { mMaxDurationMs = Math.max(maxDurationMs, 0); }
    public void setMaxFileSize(long maxFilesizeBytes) {}
    public void setOutputFile(String path) { mPath = path; mFd = null; }
    public void setOutputFile(File file) { setOutputFile(file.getAbsolutePath()); }
    public void setOutputFile(FileDescriptor fd) { mFd = fd; mPath = null; }
    public void setVideoEncoder(int videoEncoder) {}
    public void setVideoSize(int width, int height) {}
    public void setVideoFrameRate(int rate) {}
    public void setVideoEncodingBitRate(int bitRate) {}
    public void setOrientationHint(int degrees) {}
    public void setLocation(float latitude, float longitude) {}
    public void setPreviewDisplay(Surface sv) {}
    public void setAudioSessionId(int sessionId) {}
    public Surface getSurface() { throw new IllegalStateException("video recording is not supported"); }
    public void setOnErrorListener(OnErrorListener l) { mOnError = l; }
    public void setOnInfoListener(OnInfoListener listener) { mOnInfo = listener; }

    private void checkConfigured(String what) {
        if (mState != CONFIGURED) throw new IllegalStateException(what + " called in state " + mState);
    }

    public void prepare() throws IOException {
        checkConfigured("prepare");
        if (mHasVideo) throw new IOException("prepare failed: video recording is not supported");
        if (mPath == null && mFd == null) throw new IOException("No valid output file");
        if (mFd != null && !mFd.valid()) throw new IOException("invalid output file descriptor");
        mState = PREPARED;
    }

    public void start() {
        if (mState != PREPARED) throw new IllegalStateException("start called in state " + mState);
        String path = mPath;
        if (mFd != null) {
            try {
                mTempFile = File.createTempFile("recording", ".m4a");
            } catch (IOException e) {
                throw new IllegalStateException("start failed: no temporary file", e);
            }
            path = mTempFile.getPath();
        }
        int rate = mSampleRate > 0 ? mSampleRate : defaultRate(mEncoder);
        rate = Math.max(8000, Math.min(48000, rate));
        mNative = nativeStart(path, mOutputFormat, mEncoder, rate, mChannels, mBitRate);
        if (mNative == 0) {
            if (mTempFile != null) mTempFile.delete();
            mTempFile = null;
            throw new IllegalStateException("start failed.");
        }
        mState = RECORDING;
        if (mMaxDurationMs > 0) mHandler.postDelayed(mMaxDuration, mMaxDurationMs);
    }

    private static int defaultRate(int encoder) {
        switch (encoder) {
            case AudioEncoder.AMR_NB: return 8000;
            case AudioEncoder.AMR_WB: return 16000;
            default: return 44100;
        }
    }

    public void pause() {
        if (mState != RECORDING) throw new IllegalStateException("pause called in state " + mState);
        if (mNative != 0) nativeSetPaused(mNative, true);
    }

    public void resume() {
        if (mState != RECORDING) throw new IllegalStateException("resume called in state " + mState);
        if (mNative != 0) nativeSetPaused(mNative, false);
    }

    /** Android ends the recording at the maximum duration and tells OnInfoListener; stop() follows. */
    private void maxDurationReached() {
        if (mState != RECORDING || mNative == 0) return;
        finish();
        if (mOnInfo != null) mOnInfo.onInfo(this, MEDIA_RECORDER_INFO_MAX_DURATION_REACHED, 0);
    }

    /** Stops the capture, writes the file out and, for a descriptor, copies it there. */
    private void finish() {
        mHandler.removeCallbacks(mMaxDuration);
        long h = mNative;
        mNative = 0;
        if (h != 0) nativeStop(h);
        File tmp = mTempFile;
        mTempFile = null;
        if (tmp == null) return;
        try (FileInputStream in = new FileInputStream(tmp);
                FileOutputStream out = new FileOutputStream(mFd)) {
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        } catch (IOException e) {
            android.util.Log.e("MediaRecorder", "could not write the recording to its descriptor", e);
            if (mOnError != null) mOnError.onError(this, MEDIA_RECORDER_ERROR_UNKNOWN, 0);
        } finally {
            tmp.delete();
        }
    }

    public void stop() {
        if (mState != RECORDING) throw new IllegalStateException("stop called in state " + mState);
        finish();
        mState = INITIAL;
    }

    public int getMaxAmplitude() {
        if (mState == INITIAL || mState == RELEASED) throw new IllegalStateException("getMaxAmplitude called in state " + mState);
        long h = mNative;
        return h != 0 ? nativeMaxAmplitude(h) : 0;
    }

    public void reset() {
        if (mState == RECORDING) finish();
        mState = INITIAL;
        mHasVideo = false;
        mOutputFormat = OutputFormat.DEFAULT;
        mEncoder = AudioEncoder.DEFAULT;
        mSampleRate = 0;
        mChannels = 1;
        mBitRate = 0;
        mMaxDurationMs = 0;
        mPath = null;
        mFd = null;
    }

    public void release() {
        if (mState == RECORDING) finish();
        mState = RELEASED;
    }

    @Override
    protected void finalize() throws Throwable {
        try {
            release();
        } finally {
            super.finalize();
        }
    }

    private static native long nativeStart(String path, int outputFormat, int encoder, int sampleRate, int channels,
            int bitRate);
    private static native void nativeStop(long capture);
    private static native void nativeSetPaused(long capture, boolean paused);
    private static native int nativeMaxAmplitude(long capture);
}
