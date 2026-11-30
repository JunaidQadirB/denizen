package android.media;

/** A PCM format: encoding, sample rate and channel mask (API 21). */
public final class AudioFormat {
    public static final int ENCODING_INVALID = 0;
    public static final int ENCODING_DEFAULT = 1;
    public static final int ENCODING_PCM_16BIT = 2;
    public static final int ENCODING_PCM_8BIT = 3;
    public static final int ENCODING_PCM_FLOAT = 4;
    public static final int ENCODING_PCM_24BIT_PACKED = 21;
    public static final int ENCODING_PCM_32BIT = 22;

    public static final int SAMPLE_RATE_UNSPECIFIED = 0;

    public static final int CHANNEL_INVALID = 0;
    public static final int CHANNEL_OUT_DEFAULT = 1;
    public static final int CHANNEL_OUT_FRONT_LEFT = 0x4;
    public static final int CHANNEL_OUT_FRONT_RIGHT = 0x8;
    public static final int CHANNEL_OUT_MONO = CHANNEL_OUT_FRONT_LEFT;
    public static final int CHANNEL_OUT_STEREO = CHANNEL_OUT_FRONT_LEFT | CHANNEL_OUT_FRONT_RIGHT;
    @Deprecated public static final int CHANNEL_CONFIGURATION_MONO = 2;
    @Deprecated public static final int CHANNEL_CONFIGURATION_STEREO = 3;
    public static final int CHANNEL_IN_DEFAULT = 1;
    public static final int CHANNEL_IN_LEFT = 0x4;
    public static final int CHANNEL_IN_RIGHT = 0x8;
    public static final int CHANNEL_IN_MONO = 0x10;
    public static final int CHANNEL_IN_STEREO = 0xc;

    private final int mEncoding;
    private final int mSampleRate;
    private final int mChannelMask;

    private AudioFormat(int encoding, int sampleRate, int channelMask) {
        mEncoding = encoding;
        mSampleRate = sampleRate;
        mChannelMask = channelMask;
    }

    public int getEncoding() { return mEncoding; }
    public int getSampleRate() { return mSampleRate; }
    public int getChannelMask() { return mChannelMask; }
    public int getChannelCount() { return channelCount(mChannelMask); }

    public int getFrameSizeInBytes() { return bytesPerSample(mEncoding) * getChannelCount(); }

    /** @hide Channels in an output (or legacy configuration) mask; 0 if it names none. */
    static int channelCount(int mask) {
        switch (mask) {
            case CHANNEL_OUT_DEFAULT:
            case CHANNEL_CONFIGURATION_MONO:
            case CHANNEL_IN_MONO:
                return 1;
            case CHANNEL_CONFIGURATION_STEREO:
                return 2;
            default:
                return Integer.bitCount(mask);
        }
    }

    /** @hide Bytes in one sample of an encoding, 0 if it isn't linear PCM. */
    static int bytesPerSample(int encoding) {
        switch (encoding) {
            case ENCODING_PCM_8BIT: return 1;
            case ENCODING_DEFAULT:
            case ENCODING_PCM_16BIT: return 2;
            case ENCODING_PCM_24BIT_PACKED: return 3;
            case ENCODING_PCM_FLOAT:
            case ENCODING_PCM_32BIT: return 4;
            default: return 0;
        }
    }

    @Override
    public String toString() {
        return "AudioFormat{encoding=" + mEncoding + ", rate=" + mSampleRate + ", mask=0x"
                + Integer.toHexString(mChannelMask) + "}";
    }

    /** Builds an AudioFormat; unset fields take Android's defaults (16-bit, the device rate, stereo). */
    public static final class Builder {
        private int mEncoding = ENCODING_PCM_16BIT;
        private int mSampleRate = SAMPLE_RATE_UNSPECIFIED;
        private int mChannelMask = CHANNEL_INVALID;

        public Builder() {}

        public Builder(AudioFormat af) {
            mEncoding = af.mEncoding;
            mSampleRate = af.mSampleRate;
            mChannelMask = af.mChannelMask;
        }

        public Builder setEncoding(int encoding) {
            if (encoding == ENCODING_DEFAULT) encoding = ENCODING_PCM_16BIT;
            if (bytesPerSample(encoding) == 0) throw new IllegalArgumentException("Invalid encoding " + encoding);
            mEncoding = encoding;
            return this;
        }

        public Builder setSampleRate(int sampleRate) {
            if (sampleRate != SAMPLE_RATE_UNSPECIFIED && (sampleRate < 4000 || sampleRate > 192000)) {
                throw new IllegalArgumentException("Invalid sample rate " + sampleRate);
            }
            mSampleRate = sampleRate;
            return this;
        }

        public Builder setChannelMask(int channelMask) {
            if (channelMask == CHANNEL_INVALID) throw new IllegalArgumentException("Invalid zero channel mask");
            mChannelMask = channelMask;
            return this;
        }

        public Builder setChannelIndexMask(int channelIndexMask) {
            mChannelMask = channelIndexMask;
            return this;
        }

        public AudioFormat build() {
            return new AudioFormat(mEncoding, mSampleRate, mChannelMask);
        }
    }
}
