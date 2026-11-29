package android.os;

/** Device identity. SDK_INT is the API level apps may rely on from this framework. */
public class Build {
    /** @hide Whether this is a debuggable (userdebug or eng) build; an app on the Mac runs a release one. */
    public static final boolean IS_DEBUGGABLE = false;
    public static final String MANUFACTURER = "Apple";
    public static final String BRAND = "apple";
    public static final String MODEL = "Mac";
    public static final String DEVICE = "mac";
    public static final String PRODUCT = "Denizen";
    public static final String HARDWARE = "arm64";
    public static final String ID = "DENIZEN";
    public static final String DISPLAY = "Denizen";
    public static final String BOARD = "mac";
    public static final String BOOTLOADER = "unknown";
    public static final String HOST = "localhost";
    public static final String TAGS = "release-keys";
    public static final String TYPE = "user";
    public static final String USER = "denizen";
    public static final String FINGERPRINT = "apple/denizen/mac:9/DENIZEN/1:user/release-keys";
    public static final String RADIO = "unknown";
    public static final String SERIAL = "unknown";
    public static final String CPU_ABI = "arm64-v8a";
    public static final String CPU_ABI2 = "";
    public static final String[] SUPPORTED_ABIS = {"arm64-v8a"};
    public static final String[] SUPPORTED_64_BIT_ABIS = {"arm64-v8a"};
    public static final String[] SUPPORTED_32_BIT_ABIS = {};
    public static final long TIME = 0L;
    public static final String UNKNOWN = "unknown";

    public static String getSerial() { return UNKNOWN; }
    public static String getRadioVersion() { return null; }

    public static class VERSION {
        public static final int SDK_INT = 28;
        public static final String RELEASE = "9";
        public static final String CODENAME = "REL";
        public static final String INCREMENTAL = "1";
        public static final String SDK = "28";
        public static final String SECURITY_PATCH = "2026-11-01";
        public static final String BASE_OS = "";
        public static final int PREVIEW_SDK_INT = 0;
        public static final String RELEASE_OR_CODENAME = "9";
    }

    public static class VERSION_CODES {
        public static final int BASE = 1;
        public static final int CUPCAKE = 3;
        public static final int DONUT = 4;
        public static final int ECLAIR = 5;
        public static final int FROYO = 8;
        public static final int GINGERBREAD = 9;
        public static final int HONEYCOMB = 11;
        public static final int HONEYCOMB_MR1 = 12;
        public static final int HONEYCOMB_MR2 = 13;
        public static final int ICE_CREAM_SANDWICH = 14;
        public static final int ICE_CREAM_SANDWICH_MR1 = 15;
        public static final int JELLY_BEAN = 16;
        public static final int JELLY_BEAN_MR1 = 17;
        public static final int JELLY_BEAN_MR2 = 18;
        public static final int KITKAT = 19;
        public static final int KITKAT_WATCH = 20;
        public static final int LOLLIPOP = 21;
        public static final int LOLLIPOP_MR1 = 22;
        public static final int M = 23;
        public static final int N = 24;
        public static final int N_MR1 = 25;
        public static final int O = 26;
        public static final int O_MR1 = 27;
        public static final int P = 28;
        public static final int Q = 29;
        public static final int R = 30;
        public static final int S = 31;
        public static final int S_V2 = 32;
        public static final int TIRAMISU = 33;
        public static final int UPSIDE_DOWN_CAKE = 34;
        public static final int VANILLA_ICE_CREAM = 35;
        public static final int BAKLAVA = 36;
        public static final int CUR_DEVELOPMENT = 10000;
    }
}
