package android.provider;

import android.app.ActivityThread;
import android.content.ContentResolver;
import android.net.Uri;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.SecureRandom;

/**
 * System settings an app may read. There is no settings provider here: a name resolves to
 * what an untouched device would report, or to the caller's default when there is none.
 * Writes are not allowed to apps on Android 6+ either, so none are offered.
 */
public final class Settings {
    public static final String ACTION_SETTINGS = "android.settings.SETTINGS";
    public static final String ACTION_APPLICATION_DETAILS_SETTINGS = "android.settings.APPLICATION_DETAILS_SETTINGS";
    public static final String ACTION_APP_NOTIFICATION_SETTINGS = "android.settings.APP_NOTIFICATION_SETTINGS";
    public static final String ACTION_CHANNEL_NOTIFICATION_SETTINGS = "android.settings.CHANNEL_NOTIFICATION_SETTINGS";
    public static final String ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS = "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS";
    public static final String ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS = "android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS";
    public static final String ACTION_MANAGE_OVERLAY_PERMISSION = "android.settings.action.MANAGE_OVERLAY_PERMISSION";
    public static final String ACTION_REQUEST_SCHEDULE_EXACT_ALARM = "android.settings.REQUEST_SCHEDULE_EXACT_ALARM";
    public static final String EXTRA_APP_PACKAGE = "android.provider.extra.APP_PACKAGE";
    public static final String EXTRA_CHANNEL_ID = "android.provider.extra.CHANNEL_ID";

    private Settings() {}

    public static boolean canDrawOverlays(android.content.Context context) { return false; }

    /** One table of settings: its values for names it knows, else the caller's default. */
    private abstract static class Table {
        abstract String value(String name);

        String get(String name) {
            return name == null ? null : value(name);
        }

        int getInt(String name, int def) {
            String v = get(name);
            try {
                return v == null ? def : Integer.parseInt(v);
            } catch (NumberFormatException e) {
                return def;
            }
        }

        int getInt(String name) throws SettingNotFoundException {
            String v = get(name);
            if (v == null) throw new SettingNotFoundException(name);
            try {
                return Integer.parseInt(v);
            } catch (NumberFormatException e) {
                throw new SettingNotFoundException(name);
            }
        }

        long getLong(String name, long def) {
            String v = get(name);
            try {
                return v == null ? def : Long.parseLong(v);
            } catch (NumberFormatException e) {
                return def;
            }
        }

        float getFloat(String name, float def) {
            String v = get(name);
            try {
                return v == null ? def : Float.parseFloat(v);
            } catch (NumberFormatException e) {
                return def;
            }
        }
    }

    public static class SettingNotFoundException extends Exception {
        public SettingNotFoundException(String msg) {
            super(msg);
        }
    }

    public static class NameValueTable {
        public static final String NAME = "name";
        public static final String VALUE = "value";
    }

    public static final class System extends NameValueTable {
        public static final Uri CONTENT_URI = Uri.parse("content://settings/system");
        public static final Uri DEFAULT_RINGTONE_URI = Uri.parse("content://settings/system/ringtone");
        public static final Uri DEFAULT_NOTIFICATION_URI = Uri.parse("content://settings/system/notification_sound");
        public static final Uri DEFAULT_ALARM_ALERT_URI = Uri.parse("content://settings/system/alarm_alert");
        public static final String TIME_12_24 = "time_12_24";
        public static final String SCREEN_BRIGHTNESS = "screen_brightness";
        public static final String FONT_SCALE = "font_scale";

        private static final Table TABLE = new Table() {
            @Override
            String value(String name) {
                switch (name) {
                    case FONT_SCALE: return "1.0";
                    case SCREEN_BRIGHTNESS: return "128";
                    case TIME_12_24: return android.text.format.DateFormat.macUses24HourClock() ? "24" : "12";
                    case "ringtone": return DEFAULT_RINGTONE_URI.toString();
                    case "notification_sound": return DEFAULT_NOTIFICATION_URI.toString();
                    case "alarm_alert": return DEFAULT_ALARM_ALERT_URI.toString();
                    default: return null;
                }
            }
        };

        public static String getString(ContentResolver resolver, String name) { return TABLE.get(name); }
        public static int getInt(ContentResolver resolver, String name, int def) { return TABLE.getInt(name, def); }
        public static int getInt(ContentResolver resolver, String name) throws SettingNotFoundException { return TABLE.getInt(name); }
        public static long getLong(ContentResolver resolver, String name, long def) { return TABLE.getLong(name, def); }
        public static float getFloat(ContentResolver resolver, String name, float def) { return TABLE.getFloat(name, def); }
        public static Uri getUriFor(String name) { return Uri.withAppendedPath(CONTENT_URI, name); }
        public static boolean canWrite(android.content.Context context) { return false; }
    }

    public static final class Global extends NameValueTable {
        /** @hide */
        public static final String SQLITE_COMPATIBILITY_WAL_FLAGS = "sqlite_compatibility_wal_flags";
        public static final Uri CONTENT_URI = Uri.parse("content://settings/global");
        public static final String AIRPLANE_MODE_ON = "airplane_mode_on";
        public static final String AUTO_TIME = "auto_time";
        public static final String AUTO_TIME_ZONE = "auto_time_zone";
        public static final String ANIMATOR_DURATION_SCALE = "animator_duration_scale";
        public static final String TRANSITION_ANIMATION_SCALE = "transition_animation_scale";
        public static final String WINDOW_ANIMATION_SCALE = "window_animation_scale";
        public static final String DEVICE_NAME = "device_name";
        public static final String DEVELOPMENT_SETTINGS_ENABLED = "development_settings_enabled";
        public static final String ADB_ENABLED = "adb_enabled";
        public static final String WIFI_SLEEP_POLICY = "wifi_sleep_policy";
        public static final int WIFI_SLEEP_POLICY_NEVER = 2;

        private static final Table TABLE = new Table() {
            @Override
            String value(String name) {
                switch (name) {
                    case AIRPLANE_MODE_ON:
                    case DEVELOPMENT_SETTINGS_ENABLED:
                    case ADB_ENABLED:
                        return "0";
                    case AUTO_TIME:
                    case AUTO_TIME_ZONE:
                        return "1";
                    case ANIMATOR_DURATION_SCALE:
                    case TRANSITION_ANIMATION_SCALE:
                    case WINDOW_ANIMATION_SCALE:
                        return "1.0";
                    case WIFI_SLEEP_POLICY:
                        return String.valueOf(WIFI_SLEEP_POLICY_NEVER);
                    default:
                        return null;
                }
            }
        };

        public static String getString(ContentResolver resolver, String name) { return TABLE.get(name); }
        public static int getInt(ContentResolver resolver, String name, int def) { return TABLE.getInt(name, def); }
        public static int getInt(ContentResolver resolver, String name) throws SettingNotFoundException { return TABLE.getInt(name); }
        public static long getLong(ContentResolver resolver, String name, long def) { return TABLE.getLong(name, def); }
        public static float getFloat(ContentResolver resolver, String name, float def) { return TABLE.getFloat(name, def); }
        public static Uri getUriFor(String name) { return Uri.withAppendedPath(CONTENT_URI, name); }
    }

    public static final class Secure extends NameValueTable {
        public static final Uri CONTENT_URI = Uri.parse("content://settings/secure");
        public static final String ANDROID_ID = "android_id";
        public static final String ACCESSIBILITY_ENABLED = "accessibility_enabled";
        public static final String DEFAULT_INPUT_METHOD = "default_input_method";
        public static final String LOCATION_MODE = "location_mode";

        private static final Table TABLE = new Table() {
            @Override
            String value(String name) {
                switch (name) {
                    case ANDROID_ID: return androidId();
                    case ACCESSIBILITY_ENABLED: return "0";
                    case LOCATION_MODE: return "0";
                    default: return null;
                }
            }
        };

        public static String getString(ContentResolver resolver, String name) { return TABLE.get(name); }
        public static int getInt(ContentResolver resolver, String name, int def) { return TABLE.getInt(name, def); }
        public static int getInt(ContentResolver resolver, String name) throws SettingNotFoundException { return TABLE.getInt(name); }
        public static long getLong(ContentResolver resolver, String name, long def) { return TABLE.getLong(name, def); }
        public static float getFloat(ContentResolver resolver, String name, float def) { return TABLE.getFloat(name, def); }
        public static Uri getUriFor(String name) { return Uri.withAppendedPath(CONTENT_URI, name); }

        private static String sAndroidId;

        /**
         * As on Android 8+: 16 hex digits, the same for this app on every launch and different
         * for every app. Drawn at random the first time and kept in the app's data directory.
         */
        private static synchronized String androidId() {
            if (sAndroidId != null) return sAndroidId;
            android.app.Application app = ActivityThread.currentApplication();
            File file = app == null ? null : new File(app.getApplicationInfo().dataDir, ".android_id");
            try {
                if (file != null && file.isFile()) {
                    String id = new String(Files.readAllBytes(file.toPath()), StandardCharsets.US_ASCII).trim();
                    if (id.matches("[0-9a-f]{16}")) return sAndroidId = id;
                }
                String id = String.format("%016x", new SecureRandom().nextLong());
                if (file != null) {
                    File dir = file.getParentFile();
                    if (dir != null && (dir.isDirectory() || dir.mkdirs())) {
                        Files.write(file.toPath(), id.getBytes(StandardCharsets.US_ASCII));
                    }
                }
                return sAndroidId = id;
            } catch (IOException e) {
                return sAndroidId = String.format("%016x", new SecureRandom().nextLong());
            }
        }
    }
}
