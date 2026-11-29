package android.view;

/** The common base of MotionEvent and KeyEvent. */
public abstract class InputEvent {
    InputEvent() {}

    public abstract int getDeviceId();

    public final InputDevice getDevice() { return InputDevice.getDevice(getDeviceId()); }

    public abstract int getSource();

    /** Whether the event came from a source of this class (the SOURCE_CLASS bits and the rest). */
    public boolean isFromSource(int source) { return (getSource() & source) == source; }

    public abstract long getEventTime();
}
