package android.hardware;

import java.util.ArrayList;
import java.util.List;

/** The sensor service of a Mac: no motion, light or proximity sensors are reported. */
public abstract class SensorManager {
    public static final int SENSOR_DELAY_FASTEST = 0;
    public static final int SENSOR_DELAY_GAME = 1;
    public static final int SENSOR_DELAY_UI = 2;
    public static final int SENSOR_DELAY_NORMAL = 3;
    public static final float GRAVITY_EARTH = 9.80665f;

    /** @hide */
    public SensorManager() {}

    public Sensor getDefaultSensor(int type) { return null; }
    public List<Sensor> getSensorList(int type) { return new ArrayList<>(); }
    public boolean registerListener(SensorEventListener listener, Sensor sensor, int samplingPeriodUs) { return false; }
    public boolean registerListener(SensorEventListener listener, Sensor sensor, int samplingPeriodUs,
            android.os.Handler handler) { return false; }
    public void unregisterListener(SensorEventListener listener) {}
    public void unregisterListener(SensorEventListener listener, Sensor sensor) {}

    /** @hide */
    public static SensorManager create() { return new SensorManager() {}; }
}
