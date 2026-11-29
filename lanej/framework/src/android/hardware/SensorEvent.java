package android.hardware;

/** One reading from a sensor. */
public class SensorEvent {
    public final float[] values;
    public Sensor sensor;
    public int accuracy;
    public long timestamp;

    SensorEvent(int valueSize) { values = new float[valueSize]; }
}
