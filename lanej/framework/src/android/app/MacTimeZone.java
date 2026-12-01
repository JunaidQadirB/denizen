package android.app;

import org.apache.harmony.luni.internal.util.TimezoneGetter;

/**
 * @hide The default time zone is the Mac's. Android reads persist.sys.timezone; libcore here
 * falls back to /etc/timezone, which macOS does not have, and so to GMT. macOS keeps its zone as
 * the /etc/localtime symlink into its zoneinfo tree (/var/db/timezone/zoneinfo/Asia/Karachi),
 * whose path past "zoneinfo/" is the Olson id. java.util.TimeZone asks the first time an app
 * wants the default; zone rules come from ICU, as they already do here.
 */
final class MacTimeZone extends TimezoneGetter {
    private static final String LOCALTIME = "/etc/localtime";
    private static final String ZONEINFO = "/zoneinfo/";

    private MacTimeZone() {}

    static void install() {
        if (TimezoneGetter.getInstance() == null) TimezoneGetter.setInstance(new MacTimeZone());
    }

    /** The Olson id, from $TZ when set (as on any Unix), else from the symlink; null leaves libcore's default. */
    @Override
    public String getId() {
        String tz = System.getenv("TZ");
        if (tz != null && !tz.isEmpty() && tz.indexOf('/') > 0 && !tz.startsWith(":")) return tz;
        try {
            String target = android.system.Os.readlink(LOCALTIME);
            int at = target.lastIndexOf(ZONEINFO);
            return at < 0 ? null : target.substring(at + ZONEINFO.length());
        } catch (android.system.ErrnoException e) {
            return null;
        }
    }
}
