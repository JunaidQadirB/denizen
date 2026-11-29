package android.view;

/** An input device; the Mac's keyboard and mouse. */
public final class InputDevice {
    public static final int SOURCE_CLASS_BUTTON = 0x00000001;
    public static final int SOURCE_CLASS_POINTER = 0x00000002;
    public static final int SOURCE_KEYBOARD = 0x00000100 | SOURCE_CLASS_BUTTON;
    public static final int SOURCE_TOUCHSCREEN = 0x00001000 | SOURCE_CLASS_POINTER;
    public static final int SOURCE_MOUSE = 0x00002000 | SOURCE_CLASS_POINTER;

    private InputDevice() {}

    public static InputDevice getDevice(int id) { return null; }
    public static int[] getDeviceIds() { return new int[0]; }
}
