package android.os;

/** Device identity. SDK_INT is the API level apps may rely on from this framework. */
public class Build {
    public static final String MANUFACTURER = "Apple";
    public static final String BRAND = "apple";
    public static final String MODEL = "Mac";
    public static final String DEVICE = "mac";
    public static final String PRODUCT = "apk-on-mac";
    public static final String HARDWARE = "arm64";

    public static class VERSION {
        public static final int SDK_INT = 28;
        public static final String RELEASE = "9";
        public static final String CODENAME = "REL";
    }

    public static class VERSION_CODES {
        public static final int P = 28;
    }
}
