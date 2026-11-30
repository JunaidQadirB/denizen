package android.media;

/** An audio input or output device. The Mac's default output is the only one reported. */
public final class AudioDeviceInfo {
    public static final int TYPE_UNKNOWN = 0;
    public static final int TYPE_BUILTIN_EARPIECE = 1;
    public static final int TYPE_BUILTIN_SPEAKER = 2;
    public static final int TYPE_WIRED_HEADSET = 3;
    public static final int TYPE_WIRED_HEADPHONES = 4;
    public static final int TYPE_BLUETOOTH_SCO = 7;
    public static final int TYPE_BLUETOOTH_A2DP = 8;
    public static final int TYPE_USB_DEVICE = 11;
    public static final int TYPE_BUILTIN_MIC = 15;

    private final int mType;

    AudioDeviceInfo(int type) { mType = type; }

    public int getId() { return 1; }
    public int getType() { return mType; }
    public CharSequence getProductName() { return "Mac"; }
    public String getAddress() { return ""; }
    public boolean isSink() { return mType != TYPE_BUILTIN_MIC; }
    public boolean isSource() { return mType == TYPE_BUILTIN_MIC; }
    public int[] getSampleRates() { return new int[] {44100, 48000}; }
    public int[] getChannelCounts() { return new int[] {1, 2}; }
}
