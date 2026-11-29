package android.location;

/** Told about new fixes. */
public interface LocationListener {
    void onLocationChanged(Location location);

    default void onProviderEnabled(String provider) {}

    default void onProviderDisabled(String provider) {}
}
