package android.os;

/**
 * @hide Android's registry of system service binders. There are no system services to bind
 * to here (managers are reached through Context.getSystemService), so it knows none: the
 * answer a device gives for a service that is not running. Libraries such as Shizuku look it
 * up by reflection and fall back when it returns null.
 */
public final class ServiceManager {
    private ServiceManager() {}

    public static IBinder getService(String name) { return null; }
    public static IBinder checkService(String name) { return null; }
    public static IBinder waitForService(String name) { return null; }
    public static String[] listServices() { return new String[0]; }
}
