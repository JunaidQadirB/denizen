package android.os;

/**
 * @hide Android's system properties. There is no property service here: every read returns the
 * caller's default, except the few a Mac can answer.
 */
public class SystemProperties {
    private SystemProperties() {}

    public static String get(String key) { return get(key, ""); }

    public static String get(String key, String def) {
        switch (key) {
            case "ro.build.version.sdk": return Integer.toString(Build.VERSION.SDK_INT);
            case "ro.product.cpu.abi": return "arm64-v8a";
            case "ro.debuggable": return "0";
            default: return def;
        }
    }

    public static int getInt(String key, int def) {
        try {
            String v = get(key, null);
            return v == null || v.isEmpty() ? def : Integer.decode(v);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static long getLong(String key, long def) {
        try {
            String v = get(key, null);
            return v == null || v.isEmpty() ? def : Long.decode(v);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static boolean getBoolean(String key, boolean def) {
        String v = get(key, null);
        if (v == null || v.isEmpty()) return def;
        switch (v) {
            case "1": case "y": case "yes": case "on": case "true": return true;
            case "0": case "n": case "no": case "off": case "false": return false;
            default: return def;
        }
    }

    public static void set(String key, String val) {}
}
