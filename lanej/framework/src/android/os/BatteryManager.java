package android.os;

/**
 * Battery state. A Mac's battery is not read yet: it reports full and on power, which is
 * what an app on a desktop should assume (no battery-saving cutbacks).
 */
public class BatteryManager {
    public static final String EXTRA_STATUS = "status";
    public static final String EXTRA_HEALTH = "health";
    public static final String EXTRA_PRESENT = "present";
    public static final String EXTRA_LEVEL = "level";
    public static final String EXTRA_SCALE = "scale";
    public static final String EXTRA_ICON_SMALL = "icon-small";
    public static final String EXTRA_PLUGGED = "plugged";
    public static final String EXTRA_VOLTAGE = "voltage";
    public static final String EXTRA_TEMPERATURE = "temperature";
    public static final String EXTRA_TECHNOLOGY = "technology";
    public static final String EXTRA_BATTERY_LOW = "battery_low";
    public static final int BATTERY_STATUS_UNKNOWN = 1;
    public static final int BATTERY_STATUS_CHARGING = 2;
    public static final int BATTERY_STATUS_DISCHARGING = 3;
    public static final int BATTERY_STATUS_NOT_CHARGING = 4;
    public static final int BATTERY_STATUS_FULL = 5;
    public static final int BATTERY_HEALTH_UNKNOWN = 1;
    public static final int BATTERY_HEALTH_GOOD = 2;
    public static final int BATTERY_PLUGGED_AC = 1;
    public static final int BATTERY_PLUGGED_USB = 2;
    public static final int BATTERY_PLUGGED_WIRELESS = 4;
    public static final int BATTERY_PROPERTY_CHARGE_COUNTER = 1;
    public static final int BATTERY_PROPERTY_CURRENT_NOW = 2;
    public static final int BATTERY_PROPERTY_CURRENT_AVERAGE = 3;
    public static final int BATTERY_PROPERTY_CAPACITY = 4;
    public static final int BATTERY_PROPERTY_ENERGY_COUNTER = 5;
    public static final int BATTERY_PROPERTY_STATUS = 6;
    public static final String ACTION_CHARGING = "android.os.action.CHARGING";
    public static final String ACTION_DISCHARGING = "android.os.action.DISCHARGING";

    public BatteryManager() {}

    public boolean isCharging() { return true; }

    public int getIntProperty(int id) {
        switch (id) {
            case BATTERY_PROPERTY_CAPACITY: return 100;
            case BATTERY_PROPERTY_STATUS: return BATTERY_STATUS_FULL;
            default: return Integer.MIN_VALUE;
        }
    }

    public long getLongProperty(int id) { return Long.MIN_VALUE; }

    public long computeChargeTimeRemaining() { return 0; }

    /** @hide The sticky ACTION_BATTERY_CHANGED intent. */
    public static android.content.Intent stickyIntent() {
        return new android.content.Intent("android.intent.action.BATTERY_CHANGED")
                .putExtra(EXTRA_STATUS, BATTERY_STATUS_FULL).putExtra(EXTRA_HEALTH, BATTERY_HEALTH_GOOD)
                .putExtra(EXTRA_PRESENT, true).putExtra(EXTRA_LEVEL, 100).putExtra(EXTRA_SCALE, 100)
                .putExtra(EXTRA_PLUGGED, BATTERY_PLUGGED_AC).putExtra(EXTRA_VOLTAGE, 12000)
                .putExtra(EXTRA_TEMPERATURE, 300).putExtra(EXTRA_TECHNOLOGY, "Li-ion")
                .putExtra(EXTRA_BATTERY_LOW, false);
    }
}
