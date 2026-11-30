package android.media;

import java.nio.ByteBuffer;

/**
 * Plays PCM the app writes, on a Core Audio output queue (denizen_audio.mm). Streaming
 * mode: write() copies into a buffer that the queue drains, blocking while the buffer is
 * full and the track is playing. MODE_STATIC tracks are held whole and play from the start.
 * 8-bit, 16-bit and float PCM; mono or stereo (more channels are mixed to stereo by Core Audio).
 */
public class AudioTrack {
    public static final int STATE_UNINITIALIZED = 0;
    public static final int STATE_INITIALIZED = 1;
    public static final int STATE_NO_STATIC_DATA = 2;

    public static final int PLAYSTATE_STOPPED = 1;
    public static final int PLAYSTATE_PAUSED = 2;
    public static final int PLAYSTATE_PLAYING = 3;

    public static final int MODE_STATIC = 0;
    public static final int MODE_STREAM = 1;

    public static final int WRITE_BLOCKING = 0;
    public static final int WRITE_NON_BLOCKING = 1;

    public static final int SUCCESS = 0;
    public static final int ERROR = -1;
    public static final int ERROR_BAD_VALUE = -2;
    public static final int ERROR_INVALID_OPERATION = -3;
    public static final int ERROR_DEAD_OBJECT = -6;

    public static final int PERFORMANCE_MODE_NONE = 0;
    public static final int PERFORMANCE_MODE_LOW_LATENCY = 1;
    public static final int PERFORMANCE_MODE_POWER_SAVING = 2;

    /** The output rate Core Audio mixes at by default. */
    private static final int NATIVE_RATE = 48000;

    private final AudioAttributes mAttributes;
    private final int mEncoding;
    private final int mSampleRate;
    private final int mChannelMask;
    private final int mChannels;
    private final int mMode;
    private final int mBufferSizeInBytes;
    private final int mSessionId;
    private long mNative;
    private int mState = STATE_UNINITIALIZED;
    private int mPlayState = PLAYSTATE_STOPPED;
    private float mVolume = 1f;
    private static int sNextSession = 1;

    @Deprecated
    public AudioTrack(int streamType, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes,
            int mode) {
        this(new AudioAttributes.Builder().build(), new AudioFormat.Builder().setSampleRate(sampleRateInHz)
                .setChannelMask(channelConfig).setEncoding(audioFormat).build(), bufferSizeInBytes, mode, 0);
    }

    @Deprecated
    public AudioTrack(int streamType, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes,
            int mode, int sessionId) {
        this(streamType, sampleRateInHz, channelConfig, audioFormat, bufferSizeInBytes, mode);
    }

    public AudioTrack(AudioAttributes attributes, AudioFormat format, int bufferSizeInBytes, int mode, int sessionId) {
        mAttributes = attributes;
        mEncoding = format.getEncoding();
        mSampleRate = format.getSampleRate() == AudioFormat.SAMPLE_RATE_UNSPECIFIED ? NATIVE_RATE : format.getSampleRate();
        mChannelMask = format.getChannelMask() == AudioFormat.CHANNEL_INVALID
                ? AudioFormat.CHANNEL_OUT_STEREO : format.getChannelMask();
        mChannels = AudioFormat.channelCount(mChannelMask);
        mMode = mode;
        int frameBytes = AudioFormat.bytesPerSample(mEncoding) * mChannels;
        if (mChannels <= 0 || frameBytes <= 0 || bufferSizeInBytes <= 0 || bufferSizeInBytes % frameBytes != 0) {
            throw new IllegalArgumentException("Invalid audio buffer size " + bufferSizeInBytes + " for " + format);
        }
        mBufferSizeInBytes = bufferSizeInBytes;
        synchronized (AudioTrack.class) {
            mSessionId = sessionId > 0 ? sessionId : sNextSession++;
        }
        mNative = nativeCreate(mSampleRate, mChannels, bufferSizeInBytes / frameBytes, mode == MODE_STATIC);
        if (mNative != 0) mState = mode == MODE_STATIC ? STATE_NO_STATIC_DATA : STATE_INITIALIZED;
    }

    public static int getMinBufferSize(int sampleRateInHz, int channelConfig, int audioFormat) {
        int channels = AudioFormat.channelCount(channelConfig);
        int bytes = AudioFormat.bytesPerSample(audioFormat);
        if (channels <= 0 || bytes <= 0 || sampleRateInHz < 4000 || sampleRateInHz > 192000) return ERROR_BAD_VALUE;
        // About 40 ms, as a phone's mixer asks for.
        return Math.max(sampleRateInHz / 25, 256) * channels * bytes;
    }

    public static int getNativeOutputSampleRate(int streamType) { return NATIVE_RATE; }

    public static float getMinVolume() { return 0f; }
    public static float getMaxVolume() { return 1f; }

    public int getState() { return mState; }
    public int getPlayState() { synchronized (this) { return mPlayState; } }
    public int getSampleRate() { return mSampleRate; }
    public int getPlaybackRate() { return mSampleRate; }
    public int getAudioFormat() { return mEncoding; }
    public int getChannelConfiguration() { return mChannelMask; }
    public int getChannelCount() { return mChannels; }
    public AudioFormat getFormat() {
        return new AudioFormat.Builder().setEncoding(mEncoding).setSampleRate(mSampleRate)
                .setChannelMask(mChannelMask).build();
    }
    public int getAudioSessionId() { return mSessionId; }
    public int getBufferSizeInFrames() { return mBufferSizeInBytes / frameBytes(); }
    public int getBufferCapacityInFrames() { return getBufferSizeInFrames(); }
    public int setBufferSizeInFrames(int bufferSizeInFrames) { return getBufferSizeInFrames(); }
    public int getPerformanceMode() { return PERFORMANCE_MODE_NONE; }
    public int getUnderrunCount() { return 0; }
    public AudioDeviceInfo getRoutedDevice() { return null; }
    public boolean setPreferredDevice(AudioDeviceInfo deviceInfo) { return true; }
    public AudioDeviceInfo getPreferredDevice() { return null; }

    /** Frames played since the last flush or stop, as a 32-bit wrapping count. */
    public int getPlaybackHeadPosition() {
        long h = mNative;
        return h == 0 ? 0 : (int) nativeFramesPlayed(h);
    }

    private int frameBytes() { return AudioFormat.bytesPerSample(mEncoding) * mChannels; }

    private void checkInitialized() {
        if (mState == STATE_UNINITIALIZED) throw new IllegalStateException("play() called on uninitialized AudioTrack.");
    }

    public void play() {
        checkInitialized();
        synchronized (this) {
            if (mNative == 0) return;
            nativePlay(mNative);
            mPlayState = PLAYSTATE_PLAYING;
        }
    }

    public void pause() {
        checkInitialized();
        synchronized (this) {
            if (mNative == 0) return;
            nativePause(mNative);
            mPlayState = PLAYSTATE_PAUSED;
        }
    }

    public void stop() {
        checkInitialized();
        synchronized (this) {
            if (mNative == 0) return;
            nativeStop(mNative);
            mPlayState = PLAYSTATE_STOPPED;
        }
    }

    public void flush() {
        long h = mNative;
        if (h != 0 && mMode == MODE_STREAM) nativeFlush(h);
    }

    public void release() {
        long h;
        synchronized (this) {
            h = mNative;
            mNative = 0;
            mState = STATE_UNINITIALIZED;
            mPlayState = PLAYSTATE_STOPPED;
        }
        if (h != 0) nativeRelease(h);
    }

    public int reloadStaticData() {
        long h = mNative;
        if (h == 0 || mMode != MODE_STATIC) return ERROR_INVALID_OPERATION;
        nativeRewind(h);
        return SUCCESS;
    }

    public int setVolume(float gain) {
        mVolume = Math.max(0f, Math.min(1f, gain));
        long h = mNative;
        if (h != 0) nativeSetVolume(h, mVolume);
        return SUCCESS;
    }

    @Deprecated
    public int setStereoVolume(float leftGain, float rightGain) { return setVolume(Math.max(leftGain, rightGain)); }

    public int setPlaybackRate(int sampleRateInHz) { return sampleRateInHz == mSampleRate ? SUCCESS : ERROR_BAD_VALUE; }
    public int setPlaybackHeadPosition(int positionInFrames) { return SUCCESS; }
    public int setLoopPoints(int startInFrames, int endInFrames, int loopCount) { return SUCCESS; }
    public int setNotificationMarkerPosition(int markerInFrames) { return SUCCESS; }
    public int setPositionNotificationPeriod(int periodInFrames) { return SUCCESS; }
    public void setPlaybackPositionUpdateListener(OnPlaybackPositionUpdateListener listener) {}
    public void setPlaybackPositionUpdateListener(OnPlaybackPositionUpdateListener listener,
            android.os.Handler handler) {}
    public int attachAuxEffect(int effectId) { return SUCCESS; }
    public int setAuxEffectSendLevel(float level) { return SUCCESS; }

    public boolean getTimestamp(AudioTimestamp timestamp) {
        long h = mNative;
        if (h == 0 || getPlayState() != PLAYSTATE_PLAYING) return false;
        timestamp.framePosition = nativeFramesPlayed(h);
        timestamp.nanoTime = System.nanoTime();
        return true;
    }

    // --- write ---

    public int write(byte[] audioData, int offsetInBytes, int sizeInBytes) {
        return write(audioData, offsetInBytes, sizeInBytes, WRITE_BLOCKING);
    }

    public int write(byte[] audioData, int offsetInBytes, int sizeInBytes, int writeMode) {
        if (mEncoding != AudioFormat.ENCODING_PCM_8BIT && mEncoding != AudioFormat.ENCODING_PCM_16BIT) {
            return ERROR_INVALID_OPERATION;
        }
        if (audioData == null || offsetInBytes < 0 || sizeInBytes < 0 || offsetInBytes + sizeInBytes > audioData.length) {
            return ERROR_BAD_VALUE;
        }
        long h = mNative;
        if (h == 0) return ERROR_INVALID_OPERATION;
        int frame = frameBytes();
        int n = nativeWriteBytes(h, audioData, offsetInBytes, sizeInBytes - sizeInBytes % frame,
                mEncoding == AudioFormat.ENCODING_PCM_8BIT, writeMode == WRITE_BLOCKING);
        return written(n);
    }

    public int write(short[] audioData, int offsetInShorts, int sizeInShorts) {
        return write(audioData, offsetInShorts, sizeInShorts, WRITE_BLOCKING);
    }

    public int write(short[] audioData, int offsetInShorts, int sizeInShorts, int writeMode) {
        if (mEncoding != AudioFormat.ENCODING_PCM_16BIT) return ERROR_INVALID_OPERATION;
        if (audioData == null || offsetInShorts < 0 || sizeInShorts < 0
                || offsetInShorts + sizeInShorts > audioData.length) {
            return ERROR_BAD_VALUE;
        }
        long h = mNative;
        if (h == 0) return ERROR_INVALID_OPERATION;
        int n = nativeWriteShorts(h, audioData, offsetInShorts, sizeInShorts - sizeInShorts % mChannels,
                writeMode == WRITE_BLOCKING);
        return written(n);
    }

    public int write(float[] audioData, int offsetInFloats, int sizeInFloats, int writeMode) {
        if (mEncoding != AudioFormat.ENCODING_PCM_FLOAT) return ERROR_INVALID_OPERATION;
        if (audioData == null || offsetInFloats < 0 || sizeInFloats < 0
                || offsetInFloats + sizeInFloats > audioData.length) {
            return ERROR_BAD_VALUE;
        }
        long h = mNative;
        if (h == 0) return ERROR_INVALID_OPERATION;
        int n = nativeWriteFloats(h, audioData, offsetInFloats, sizeInFloats - sizeInFloats % mChannels,
                writeMode == WRITE_BLOCKING);
        return written(n);
    }

    public int write(ByteBuffer audioData, int sizeInBytes, int writeMode) {
        if (audioData == null || sizeInBytes < 0 || sizeInBytes > audioData.remaining()) return ERROR_BAD_VALUE;
        int pos = audioData.position();
        int n;
        if (mEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
            int count = sizeInBytes / 4;
            float[] f = new float[count];
            audioData.duplicate().order(audioData.order()).asFloatBuffer().get(f);
            n = write(f, 0, count, writeMode);
            if (n > 0) n *= 4;
        } else {
            byte[] b = new byte[sizeInBytes];
            audioData.duplicate().get(b);
            n = write(b, 0, sizeInBytes, writeMode);
        }
        if (n > 0) audioData.position(pos + n);
        return n;
    }

    public int write(ByteBuffer audioData, int sizeInBytes, int writeMode, long timestamp) {
        return write(audioData, sizeInBytes, writeMode);
    }

    private int written(int n) {
        if (n < 0) return ERROR_DEAD_OBJECT;
        if (mMode == MODE_STATIC && mState == STATE_NO_STATIC_DATA && n > 0) mState = STATE_INITIALIZED;
        return n;
    }

    @Override
    protected void finalize() throws Throwable {
        try {
            release();
        } finally {
            super.finalize();
        }
    }

    /** Called when the playback head reaches a marker or a period (never, here). */
    public interface OnPlaybackPositionUpdateListener {
        void onMarkerReached(AudioTrack track);
        void onPeriodicNotification(AudioTrack track);
    }

    /** Builds an AudioTrack; unset fields take Android's defaults. */
    public static class Builder {
        private AudioAttributes mAttributes = new AudioAttributes.Builder().build();
        private AudioFormat mFormat;
        private int mBufferSize = -1;
        private int mMode = MODE_STREAM;
        private int mSessionId = 0;

        public Builder() {}

        public Builder setAudioAttributes(AudioAttributes attributes) {
            if (attributes == null) throw new IllegalArgumentException("Illegal null AudioAttributes argument");
            mAttributes = attributes;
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

        public Builder setTransferMode(int mode) {
            if (mode != MODE_STREAM && mode != MODE_STATIC) throw new IllegalArgumentException("Invalid transfer mode " + mode);
            mMode = mode;
            return this;
        }

        public Builder setSessionId(int sessionId) { mSessionId = sessionId; return this; }
        public Builder setPerformanceMode(int performanceMode) { return this; }
        public Builder setOffloadedPlayback(boolean offload) { return this; }
        public Builder setEncapsulationMode(int encapsulationMode) { return this; }

        public AudioTrack build() {
            AudioFormat f = mFormat != null ? mFormat : new AudioFormat.Builder().build();
            int size = mBufferSize;
            if (size < 0) {
                int rate = f.getSampleRate() == 0 ? NATIVE_RATE : f.getSampleRate();
                int mask = f.getChannelMask() == 0 ? AudioFormat.CHANNEL_OUT_STEREO : f.getChannelMask();
                size = getMinBufferSize(rate, mask, f.getEncoding());
            }
            return new AudioTrack(mAttributes, f, size, mMode, mSessionId);
        }
    }

    private static native long nativeCreate(int sampleRate, int channels, int capacityFrames, boolean isStatic);
    private static native int nativeWriteShorts(long track, short[] data, int offset, int count, boolean blocking);
    private static native int nativeWriteFloats(long track, float[] data, int offset, int count, boolean blocking);
    private static native int nativeWriteBytes(long track, byte[] data, int offset, int count, boolean eightBit,
            boolean blocking);
    private static native void nativePlay(long track);
    private static native void nativePause(long track);
    private static native void nativeStop(long track);
    private static native void nativeFlush(long track);
    private static native void nativeRewind(long track);
    private static native void nativeRelease(long track);
    private static native void nativeSetVolume(long track, float volume);
    private static native long nativeFramesPlayed(long track);
}
