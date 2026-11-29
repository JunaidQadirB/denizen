package android.view;

/**
 * An input device. The Mac has two as far as apps see: its pointing device (mouse or trackpad,
 * id 0, which MotionEvents come from) and its keyboard (KeyCharacterMap.VIRTUAL_KEYBOARD).
 */
public final class InputDevice {
    public static final int SOURCE_CLASS_MASK = 0x000000ff;
    public static final int SOURCE_CLASS_NONE = 0x00000000;
    public static final int SOURCE_CLASS_BUTTON = 0x00000001;
    public static final int SOURCE_CLASS_POINTER = 0x00000002;
    public static final int SOURCE_CLASS_TRACKBALL = 0x00000004;
    public static final int SOURCE_CLASS_POSITION = 0x00000008;
    public static final int SOURCE_CLASS_JOYSTICK = 0x00000010;
    public static final int SOURCE_UNKNOWN = 0x00000000;
    public static final int SOURCE_KEYBOARD = 0x00000100 | SOURCE_CLASS_BUTTON;
    public static final int SOURCE_DPAD = 0x00000200 | SOURCE_CLASS_BUTTON;
    public static final int SOURCE_TOUCHSCREEN = 0x00001000 | SOURCE_CLASS_POINTER;
    public static final int SOURCE_MOUSE = 0x00002000 | SOURCE_CLASS_POINTER;
    public static final int SOURCE_STYLUS = 0x00004000 | SOURCE_CLASS_POINTER;
    public static final int SOURCE_MOUSE_RELATIVE = 0x00020000 | SOURCE_CLASS_TRACKBALL;
    public static final int SOURCE_TOUCHPAD = 0x00100000 | SOURCE_CLASS_POSITION;
    public static final int SOURCE_ROTARY_ENCODER = 0x00400000;
    public static final int SOURCE_ANY = 0xffffff00;
    public static final int KEYBOARD_TYPE_NONE = 0;
    public static final int KEYBOARD_TYPE_NON_ALPHABETIC = 1;
    public static final int KEYBOARD_TYPE_ALPHABETIC = 2;

    /** The range one axis of a device reports. */
    public static final class MotionRange {
        private final int mAxis;
        private final int mSource;
        private final float mMin;
        private final float mMax;

        MotionRange(int axis, int source, float min, float max) {
            mAxis = axis;
            mSource = source;
            mMin = min;
            mMax = max;
        }

        public int getAxis() { return mAxis; }
        public int getSource() { return mSource; }
        public boolean isFromSource(int source) { return (mSource & source) == source; }
        public float getMin() { return mMin; }
        public float getMax() { return mMax; }
        public float getRange() { return mMax - mMin; }
        public float getFlat() { return 0; }
        public float getFuzz() { return 0; }
        public float getResolution() { return 0; }
    }

    private static final InputDevice POINTER = new InputDevice(0, "Mac pointing device", SOURCE_MOUSE,
            KEYBOARD_TYPE_NONE);
    private static final InputDevice KEYBOARD = new InputDevice(KeyCharacterMap.VIRTUAL_KEYBOARD, "Mac keyboard",
            SOURCE_KEYBOARD, KEYBOARD_TYPE_ALPHABETIC);

    private final int mId;
    private final String mName;
    private final int mSources;
    private final int mKeyboardType;

    private InputDevice(int id, String name, int sources, int keyboardType) {
        mId = id;
        mName = name;
        mSources = sources;
        mKeyboardType = keyboardType;
    }

    public static InputDevice getDevice(int id) {
        if (id == POINTER.mId) return POINTER;
        if (id == KEYBOARD.mId) return KEYBOARD;
        return null;
    }

    public static int[] getDeviceIds() { return new int[] {POINTER.mId, KEYBOARD.mId}; }

    public int getId() { return mId; }
    public String getName() { return mName; }
    public String getDescriptor() { return "denizen-" + mId; }
    public int getSources() { return mSources; }
    public boolean supportsSource(int source) { return (mSources & source) == source; }
    public int getKeyboardType() { return mKeyboardType; }
    public boolean isVirtual() { return mId == KeyCharacterMap.VIRTUAL_KEYBOARD; }
    public boolean isExternal() { return false; }
    public boolean isEnabled() { return true; }
    public int getVendorId() { return 0; }
    public int getProductId() { return 0; }
    public KeyCharacterMap getKeyCharacterMap() { return KeyCharacterMap.load(mId); }

    public boolean[] hasKeys(int... keys) {
        boolean[] out = new boolean[keys.length];
        if (mKeyboardType == KEYBOARD_TYPE_ALPHABETIC) java.util.Arrays.fill(out, true);
        return out;
    }

    /** The pointer reports x and y over the window; the keyboard has no axes. */
    public MotionRange getMotionRange(int axis) {
        if (this != POINTER || (axis != MotionEvent.AXIS_X && axis != MotionEvent.AXIS_Y)) return null;
        android.util.DisplayMetrics m = android.content.res.Resources.getSystem().getDisplayMetrics();
        return new MotionRange(axis, mSources, 0, axis == MotionEvent.AXIS_X ? m.widthPixels : m.heightPixels);
    }

    public MotionRange getMotionRange(int axis, int source) {
        return (mSources & source) == source ? getMotionRange(axis) : null;
    }
}
