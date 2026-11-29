package android.location;

/** A geographic fix: latitude, longitude, time and accuracy. */
public class Location {
    private final String mProvider;
    private double mLatitude;
    private double mLongitude;
    private long mTime;
    private float mAccuracy;
    private double mAltitude;

    public Location(String provider) { mProvider = provider; }

    public Location(Location l) {
        this(l.mProvider);
        mLatitude = l.mLatitude;
        mLongitude = l.mLongitude;
        mTime = l.mTime;
        mAccuracy = l.mAccuracy;
        mAltitude = l.mAltitude;
    }

    public String getProvider() { return mProvider; }
    public double getLatitude() { return mLatitude; }
    public void setLatitude(double latitude) { mLatitude = latitude; }
    public double getLongitude() { return mLongitude; }
    public void setLongitude(double longitude) { mLongitude = longitude; }
    public long getTime() { return mTime; }
    public void setTime(long time) { mTime = time; }
    public float getAccuracy() { return mAccuracy; }
    public void setAccuracy(float accuracy) { mAccuracy = accuracy; }
    public boolean hasAccuracy() { return mAccuracy > 0; }
    public double getAltitude() { return mAltitude; }
    public void setAltitude(double altitude) { mAltitude = altitude; }
}
