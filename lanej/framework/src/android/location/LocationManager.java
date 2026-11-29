package android.location;

/**
 * The location service. No provider is wired to the Mac's location yet, so location reads as
 * off: apps take the path they take when the user has turned location off.
 */
public class LocationManager {
    public static final String GPS_PROVIDER = "gps";
    public static final String NETWORK_PROVIDER = "network";
    public static final String PASSIVE_PROVIDER = "passive";
    public static final String FUSED_PROVIDER = "fused";
    public static final String PROVIDERS_CHANGED_ACTION = "android.location.PROVIDERS_CHANGED";
    public static final String MODE_CHANGED_ACTION = "android.location.MODE_CHANGED";

    /** @hide */
    public LocationManager() {}

    public boolean isLocationEnabled() { return false; }
    public boolean isProviderEnabled(String provider) { return false; }
    public Location getLastKnownLocation(String provider) { return null; }
    public java.util.List<String> getAllProviders() { return new java.util.ArrayList<>(); }
    public java.util.List<String> getProviders(boolean enabledOnly) { return new java.util.ArrayList<>(); }
    public void requestLocationUpdates(String provider, long minTimeMs, float minDistanceM, LocationListener listener) {}
    public void requestLocationUpdates(String provider, long minTimeMs, float minDistanceM, LocationListener listener,
            android.os.Looper looper) {}
    public void removeUpdates(LocationListener listener) {}
}
