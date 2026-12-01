package android.media;

import android.os.Handler;
import android.os.Looper;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Microphone input on a Core Audio input queue (denizen_media.mm), in the format asked for: 8-bit,
 * 16-bit or float PCM, mono or stereo, 4 to 192 kHz (Core Audio converts from the microphone's own
 * format). The queue runs from startRecording() to stop(). macOS asks the user for permission the
 * first time; while it is denied (or there is no microphone) reads return silence, as a muted
 * microphone does on Android, and never block for long.
 */
public class AudioRecord {
    public static final int STATE_UNINITIALIZED = 0;
    public static final int STATE_INITIALIZED = 1;

    public static final int RECORDSTATE_STOPPED = 1;
    public static final int RECORDSTATE_RECORDING = 3;

    public static final int SUCCESS = 0;
    public static final int ERROR = -1;
    public static final int ERROR_BAD_VALUE = -2;
    public static final int ERROR_INVALID_OPERATION = -3;
    public static final int ERROR_DEAD_OBJECT = -6;

    public static final int READ_BLOCKING = 0;
    public static final int READ_NON_BLOCKING = 1;

    /** Told when the recording head passes a marker or each period, on the looper given. */
    public interface OnRecordPositionUpdateListener {
        void onMarkerReached(AudioRecord recorder);
        void onPeriodicNotification(AudioRecord recorder);
    }

    private final int mSource;
    private final int mSampleRate;
    private final int mChannelMask;
    private final int mChannels;
    private final int mEncoding;
    private final int mBufferSizeInBytes;
    private final int mSessionId;
    private int mState = STATE_UNINITIALIZED;
    private int mRecordingState = RECORDSTATE_STOPPED;
    private long mNative;
    private int mReaders;  // threads between readHandle() and readDone(): stop() frees the capture after they leave
    private OnRecordPositionUpdateListener mPositionListener;
    private Handler mPositionHandler;
    private int mMarker;
    private int mPeriod;
    private long mNotifiedPeriods;
    private boolean mMarkerReached;
    private final Runnable mPositionTick = this::positionTick;
    private static int sNextSession = 1;

    public AudioRecord(int audioSource, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes) {
        mSource = audioSource;
        mSampleRate = sampleRateInHz;
        mChannelMask = channelConfig;
        mChannels = inputChannels(channelConfig);
        mEncoding = audioFormat == AudioFormat.ENCODING_DEFAULT ? AudioFormat.ENCODING_PCM_16BIT : audioFormat;
        mBufferSizeInBytes = bufferSizeInBytes;
        synchronized (AudioRecord.class) {
            mSessionId = sNextSession++;
        }
        int frame = frameBytes(mEncoding, mChannels);
        if (!supportedRate(sampleRateInHz) || frame <= 0) {
            android.util.Log.e("AudioRecord", "unsupported format: " + sampleRateInHz + " Hz, channel mask 0x"
                    + Integer.toHexString(channelConfig) + ", encoding " + audioFormat);
            return;
        }
        if (bufferSizeInBytes <= 0 || bufferSizeInBytes % frame != 0) {
            throw new IllegalArgumentException("Invalid audio buffer size " + bufferSizeInBytes
                    + " (frame size " + frame + ")");
        }
        mState = STATE_INITIALIZED;
    }

    /** Channels in an input mask (or a legacy configuration); 0 if it isn't mono or stereo. */
    private static int inputChannels(int mask) {
        switch (mask) {
            case AudioFormat.CHANNEL_IN_DEFAULT:
            case AudioFormat.CHANNEL_IN_MONO:
            case AudioFormat.CHANNEL_CONFIGURATION_MONO:
            case AudioFormat.CHANNEL_IN_LEFT:
            case AudioFormat.CHANNEL_IN_RIGHT:
                return 1;
            case AudioFormat.CHANNEL_IN_STEREO:
            case AudioFormat.CHANNEL_CONFIGURATION_STEREO:
                return 2;
            default:
                return 0;
        }
    }

    private static int frameBytes(int encoding, int channels) {
        if (channels <= 0) return 0;
        switch (encoding) {
            case AudioFormat.ENCODING_PCM_8BIT: return channels;
            case AudioFormat.ENCODING_DEFAULT:
            case AudioFormat.ENCODING_PCM_16BIT: return 2 * channels;
            case AudioFormat.ENCODING_PCM_FLOAT: return 4 * channels;
            default: return 0;
        }
    }

    private static boolean supportedRate(int rate) { return rate >= 4000 && rate <= 192000; }

    public static int getMinBufferSize(int sampleRateInHz, int channelConfig, int audioFormat) {
        int frame = frameBytes(audioFormat, inputChannels(channelConfig));
        if (!supportedRate(sampleRateInHz) || frame <= 0) return ERROR_BAD_VALUE;
        // About 40 ms, two of the input queue's 20 ms buffers.
        return Math.max(sampleRateInHz / 25, 256) * frame;
    }

    public int getState() { return mState; }
    public int getRecordingState() { synchronized (this) { return mRecordingState; } }
    public int getSampleRate() { return mSampleRate; }
    public int getAudioSource() { return mSource; }
    public int getAudioFormat() { return mEncoding; }
    public int getChannelConfiguration() { return mChannelMask; }
    public int getChannelCount() { return mChannels; }
    public int getAudioSessionId() { return mSessionId; }
    public int getBufferSizeInFrames() {
        int frame = frameBytes(mEncoding, mChannels);
        return frame > 0 ? mBufferSizeInBytes / frame : 0;
    }
    public AudioFormat getFormat() {
        return new AudioFormat.Builder().setSampleRate(mSampleRate).setEncoding(mEncoding)
                .setChannelMask(mChannelMask).build();
    }
    public AudioDeviceInfo getRoutedDevice() { return null; }
    public boolean setPreferredDevice(AudioDeviceInfo deviceInfo) { return true; }
    public AudioDeviceInfo getPreferredDevice() { return null; }

    public void startRecording() {
        if (mState != STATE_INITIALIZED) {
            throw new IllegalStateException("startRecording() called on an uninitialized AudioRecord.");
        }
        synchronized (this) {
            if (mNative != 0) return;
            // Core Audio converts to the queue's format; 8-bit is read from a 16-bit capture.
            int encoding = mEncoding == AudioFormat.ENCODING_PCM_FLOAT ? AudioFormat.ENCODING_PCM_FLOAT
                    : AudioFormat.ENCODING_PCM_16BIT;
            mNative = nativeStart(mSampleRate, mChannels, encoding, mBufferSizeInBytes);
            if (mNative == 0) return;  // no input: stays stopped, as Android when the start fails
            mRecordingState = RECORDSTATE_RECORDING;
            mNotifiedPeriods = 0;
            mMarkerReached = false;
        }
        schedulePositionTick();
    }

    public void startRecording(MediaSyncEvent syncEvent) { startRecording(); }

    public void stop() {
        if (mState != STATE_INITIALIZED) throw new IllegalStateException("stop() called on an uninitialized AudioRecord.");
        long h;
        synchronized (this) {
            h = mNative;
            mNative = 0;
            mRecordingState = RECORDSTATE_STOPPED;
        }
        if (mPositionHandler != null) mPositionHandler.removeCallbacks(mPositionTick);
        if (h == 0) return;
        nativeHalt(h);  // a read() in progress returns what it has
        synchronized (this) {
            while (mReaders > 0) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        nativeFree(h);
    }

    public void release() {
        try {
            if (mState == STATE_INITIALIZED) stop();
        } catch (IllegalStateException ignored) {
            // already stopped
        }
        mState = STATE_UNINITIALIZED;
    }

    // ---------------------------------------------------------------- reads

    private long readHandle() {
        synchronized (this) {
            if (mNative != 0) mReaders++;
            return mNative;
        }
    }

    private void readDone() {
        synchronized (this) {
            mReaders--;
            notifyAll();
        }
    }

    private static int result(int n) { return n < 0 ? 0 : n; }

    public int read(byte[] audioData, int offsetInBytes, int sizeInBytes) {
        return read(audioData, offsetInBytes, sizeInBytes, READ_BLOCKING);
    }

    public int read(byte[] audioData, int offsetInBytes, int sizeInBytes, int readMode) {
        if (mState != STATE_INITIALIZED || mEncoding == AudioFormat.ENCODING_PCM_FLOAT) return ERROR_INVALID_OPERATION;
        if (audioData == null || offsetInBytes < 0 || sizeInBytes < 0 || offsetInBytes + sizeInBytes > audioData.length
                || (readMode != READ_BLOCKING && readMode != READ_NON_BLOCKING)) {
            return ERROR_BAD_VALUE;
        }
        long h = readHandle();
        if (h == 0) return ERROR_INVALID_OPERATION;
        try {
            boolean eightBit = mEncoding == AudioFormat.ENCODING_PCM_8BIT;
            int size = eightBit ? sizeInBytes - sizeInBytes % mChannels : sizeInBytes - sizeInBytes % (2 * mChannels);
            return result(nativeReadBytes(h, audioData, offsetInBytes, size, eightBit, readMode == READ_BLOCKING));
        } finally {
            readDone();
        }
    }

    public int read(short[] audioData, int offsetInShorts, int sizeInShorts) {
        return read(audioData, offsetInShorts, sizeInShorts, READ_BLOCKING);
    }

    public int read(short[] audioData, int offsetInShorts, int sizeInShorts, int readMode) {
        if (mState != STATE_INITIALIZED || mEncoding != AudioFormat.ENCODING_PCM_16BIT) return ERROR_INVALID_OPERATION;
        if (audioData == null || offsetInShorts < 0 || sizeInShorts < 0
                || offsetInShorts + sizeInShorts > audioData.length
                || (readMode != READ_BLOCKING && readMode != READ_NON_BLOCKING)) {
            return ERROR_BAD_VALUE;
        }
        long h = readHandle();
        if (h == 0) return ERROR_INVALID_OPERATION;
        try {
            return result(nativeReadShorts(h, audioData, offsetInShorts, sizeInShorts - sizeInShorts % mChannels,
                    readMode == READ_BLOCKING));
        } finally {
            readDone();
        }
    }

    public int read(float[] audioData, int offsetInFloats, int sizeInFloats, int readMode) {
        if (mState != STATE_INITIALIZED || mEncoding != AudioFormat.ENCODING_PCM_FLOAT) return ERROR_INVALID_OPERATION;
        if (audioData == null || offsetInFloats < 0 || sizeInFloats < 0
                || offsetInFloats + sizeInFloats > audioData.length
                || (readMode != READ_BLOCKING && readMode != READ_NON_BLOCKING)) {
            return ERROR_BAD_VALUE;
        }
        long h = readHandle();
        if (h == 0) return ERROR_INVALID_OPERATION;
        try {
            return result(nativeReadFloats(h, audioData, offsetInFloats, sizeInFloats - sizeInFloats % mChannels,
                    readMode == READ_BLOCKING));
        } finally {
            readDone();
        }
    }

    public int read(ByteBuffer audioBuffer, int sizeInBytes) {
        return read(audioBuffer, sizeInBytes, READ_BLOCKING);
    }

    /** Reads into the buffer from its position (which it doesn't move, as on Android). */
    public int read(ByteBuffer audioBuffer, int sizeInBytes, int readMode) {
        if (mState != STATE_INITIALIZED) return ERROR_INVALID_OPERATION;
        if (audioBuffer == null || sizeInBytes < 0) return ERROR_BAD_VALUE;
        int size = Math.min(sizeInBytes, audioBuffer.remaining());
        int n;
        if (mEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
            float[] f = new float[size / 4];
            n = read(f, 0, f.length, readMode);
            if (n > 0) {
                ByteBuffer b = audioBuffer.duplicate().order(ByteOrder.nativeOrder());
                b.asFloatBuffer().put(f, 0, n);
                n *= 4;
            }
        } else {
            byte[] b = new byte[size];
            n = read(b, 0, size, readMode);
            if (n > 0) audioBuffer.duplicate().put(b, 0, n);
        }
        return n;
    }

    // ---------------------------------------------------------------- position notifications

    public void setRecordPositionUpdateListener(OnRecordPositionUpdateListener listener) {
        setRecordPositionUpdateListener(listener, null);
    }

    public void setRecordPositionUpdateListener(OnRecordPositionUpdateListener listener, Handler handler) {
        if (mPositionHandler != null) mPositionHandler.removeCallbacks(mPositionTick);
        mPositionListener = listener;
        Looper looper = handler != null ? handler.getLooper() : Looper.myLooper();
        mPositionHandler = listener == null ? null : new Handler(looper != null ? looper : Looper.getMainLooper());
        schedulePositionTick();
    }

    public int setNotificationMarkerPosition(int markerInFrames) {
        if (mState != STATE_INITIALIZED) return ERROR_INVALID_OPERATION;
        mMarker = markerInFrames;
        mMarkerReached = false;
        schedulePositionTick();
        return SUCCESS;
    }

    public int getNotificationMarkerPosition() { return mMarker; }

    public int setPositionNotificationPeriod(int periodInFrames) {
        if (mState != STATE_INITIALIZED) return ERROR_INVALID_OPERATION;
        mPeriod = Math.max(periodInFrames, 0);
        schedulePositionTick();
        return SUCCESS;
    }

    public int getPositionNotificationPeriod() { return mPeriod; }

    /** Polls the frames captured at the period's pace, only while recording with a listener. */
    private void schedulePositionTick() {
        Handler h = mPositionHandler;
        if (h == null || mPositionListener == null || getRecordingState() != RECORDSTATE_RECORDING) return;
        if (mPeriod <= 0 && (mMarker <= 0 || mMarkerReached)) return;
        h.removeCallbacks(mPositionTick);
        int frames = mPeriod > 0 ? mPeriod : 1024;
        h.postDelayed(mPositionTick, Math.max(5, frames * 1000L / mSampleRate));
    }

    private void positionTick() {
        long h;
        synchronized (this) {
            h = mNative;
        }
        OnRecordPositionUpdateListener l = mPositionListener;
        if (h == 0 || l == null) return;
        long frames = nativeFramesCaptured(h);
        if (mMarker > 0 && !mMarkerReached && frames >= mMarker) {
            mMarkerReached = true;
            l.onMarkerReached(this);
        }
        if (mPeriod > 0) {
            long periods = frames / mPeriod;
            while (mNotifiedPeriods < periods && mPositionListener != null) {
                mNotifiedPeriods++;
                l.onPeriodicNotification(this);
            }
        }
        schedulePositionTick();
    }

    @Override
    protected void finalize() throws Throwable {
        try {
            release();
        } finally {
            super.finalize();
        }
    }

    /** Builds an AudioRecord: 16-bit mono at 44.1 kHz from the microphone unless told otherwise. */
    public static class Builder {
        private int mSource = MediaRecorder.AudioSource.DEFAULT;
        private AudioFormat mFormat;
        private int mBufferSize = -1;

        public Builder() {}

        public Builder setAudioSource(int source) {
            if (source < MediaRecorder.AudioSource.DEFAULT || source > MediaRecorder.AudioSource.UNPROCESSED + 10) {
                throw new IllegalArgumentException("Invalid audio source " + source);
            }
            mSource = source;
            return this;
        }

        public Builder setAudioFormat(AudioFormat format) {
            if (format == null) throw new IllegalArgumentException("Illegal null AudioFormat argument");
            mFormat = format;
            return this;
        }

        public Builder setBufferSizeInBytes(int bufferSizeInBytes) {
            if (bufferSizeInBytes <= 0) throw new IllegalArgumentException("Invalid buffer size " + bufferSizeInBytes);
            mBufferSize = bufferSizeInBytes;
            return this;
        }

        public Builder setAudioAttributes(AudioAttributes attributes) { return this; }
        public Builder setContext(android.content.Context context) { return this; }
        public Builder setPrivacySensitive(boolean privacySensitive) { return this; }

        public AudioRecord build() {
            int rate = mFormat == null || mFormat.getSampleRate() == AudioFormat.SAMPLE_RATE_UNSPECIFIED
                    ? 44100 : mFormat.getSampleRate();
            int mask = mFormat == null || mFormat.getChannelMask() == AudioFormat.CHANNEL_INVALID
                    ? AudioFormat.CHANNEL_IN_MONO : mFormat.getChannelMask();
            int encoding = mFormat == null ? AudioFormat.ENCODING_PCM_16BIT : mFormat.getEncoding();
            if (encoding == AudioFormat.ENCODING_INVALID || encoding == AudioFormat.ENCODING_DEFAULT) {
                encoding = AudioFormat.ENCODING_PCM_16BIT;
            }
            int size = mBufferSize > 0 ? mBufferSize : getMinBufferSize(rate, mask, encoding);
            if (size <= 0) throw new UnsupportedOperationException("Cannot create AudioRecord: unsupported format");
            AudioRecord r = new AudioRecord(mSource, rate, mask, encoding, size);
            if (r.getState() == STATE_UNINITIALIZED) {
                throw new UnsupportedOperationException("Cannot create AudioRecord");
            }
            return r;
        }
    }

    private static native long nativeStart(int sampleRate, int channels, int encoding, int bufferBytes);
    private static native void nativeHalt(long capture);
    private static native void nativeFree(long capture);
    private static native int nativeReadBytes(long capture, byte[] data, int offset, int size, boolean eightBit,
            boolean blocking);
    private static native int nativeReadShorts(long capture, short[] data, int offset, int size, boolean blocking);
    private static native int nativeReadFloats(long capture, float[] data, int offset, int size, boolean blocking);
    private static native long nativeFramesCaptured(long capture);
}
