package android.view;

/**
 * A pointer event. The Mac's mouse or trackpad acts as one pointer (index 0, id 0); there is
 * no batched history, so getHistorySize is 0 and addBatch moves the event to the new sample.
 * Coordinates are in pixels.
 */
public final class MotionEvent extends InputEvent {
    public static final int ACTION_MASK = 0xff;
    public static final int ACTION_DOWN = 0;
    public static final int ACTION_UP = 1;
    public static final int ACTION_MOVE = 2;
    public static final int ACTION_CANCEL = 3;
    public static final int ACTION_OUTSIDE = 4;
    public static final int ACTION_POINTER_DOWN = 5;
    public static final int ACTION_POINTER_UP = 6;
    public static final int ACTION_POINTER_INDEX_MASK = 0xff00;
    public static final int ACTION_POINTER_INDEX_SHIFT = 8;
    public static final int ACTION_HOVER_MOVE = 7;
    public static final int ACTION_SCROLL = 8;
    public static final int ACTION_HOVER_ENTER = 9;
    public static final int ACTION_HOVER_EXIT = 10;
    public static final int ACTION_BUTTON_PRESS = 11;
    public static final int ACTION_BUTTON_RELEASE = 12;
    public static final int BUTTON_PRIMARY = 1;
    public static final int BUTTON_SECONDARY = 2;
    public static final int BUTTON_TERTIARY = 4;
    public static final int BUTTON_BACK = 8;
    public static final int BUTTON_FORWARD = 16;
    public static final int BUTTON_STYLUS_PRIMARY = 32;
    public static final int BUTTON_STYLUS_SECONDARY = 64;
    public static final int TOOL_TYPE_UNKNOWN = 0;
    public static final int TOOL_TYPE_FINGER = 1;
    public static final int TOOL_TYPE_STYLUS = 2;
    public static final int TOOL_TYPE_MOUSE = 3;
    public static final int TOOL_TYPE_ERASER = 4;
    public static final int AXIS_X = 0;
    public static final int AXIS_Y = 1;
    public static final int AXIS_PRESSURE = 2;
    public static final int AXIS_SIZE = 3;
    public static final int AXIS_TOUCH_MAJOR = 4;
    public static final int AXIS_TOUCH_MINOR = 5;
    public static final int AXIS_TOOL_MAJOR = 6;
    public static final int AXIS_TOOL_MINOR = 7;
    public static final int AXIS_ORIENTATION = 8;
    public static final int AXIS_VSCROLL = 9;
    public static final int AXIS_HSCROLL = 10;
    public static final int AXIS_RELATIVE_X = 27;
    public static final int AXIS_RELATIVE_Y = 28;
    public static final int AXIS_SCROLL = 26;
    public static final int AXIS_Z = 11;
    public static final int AXIS_RX = 12;
    public static final int AXIS_RY = 13;
    public static final int AXIS_RZ = 14;
    public static final int AXIS_HAT_X = 15;
    public static final int AXIS_HAT_Y = 16;
    public static final int AXIS_LTRIGGER = 17;
    public static final int AXIS_RTRIGGER = 18;
    public static final int AXIS_THROTTLE = 19;
    public static final int AXIS_RUDDER = 20;
    public static final int AXIS_WHEEL = 21;
    public static final int AXIS_GAS = 22;
    public static final int AXIS_BRAKE = 23;
    public static final int AXIS_DISTANCE = 24;
    public static final int AXIS_TILT = 25;
    public static final int AXIS_GENERIC_1 = 32;
    public static final int AXIS_GENERIC_16 = 47;

    /** Android's axis labels, by axis number (AXIS_GENERIC_n are 32..47). */
    private static final String[] AXIS_NAMES = {
        "AXIS_X", "AXIS_Y", "AXIS_PRESSURE", "AXIS_SIZE", "AXIS_TOUCH_MAJOR", "AXIS_TOUCH_MINOR",
        "AXIS_TOOL_MAJOR", "AXIS_TOOL_MINOR", "AXIS_ORIENTATION", "AXIS_VSCROLL", "AXIS_HSCROLL",
        "AXIS_Z", "AXIS_RX", "AXIS_RY", "AXIS_RZ", "AXIS_HAT_X", "AXIS_HAT_Y", "AXIS_LTRIGGER",
        "AXIS_RTRIGGER", "AXIS_THROTTLE", "AXIS_RUDDER", "AXIS_WHEEL", "AXIS_GAS", "AXIS_BRAKE",
        "AXIS_DISTANCE", "AXIS_TILT", "AXIS_SCROLL", "AXIS_RELATIVE_X", "AXIS_RELATIVE_Y",
        null, null, null,
        "AXIS_GENERIC_1", "AXIS_GENERIC_2", "AXIS_GENERIC_3", "AXIS_GENERIC_4", "AXIS_GENERIC_5",
        "AXIS_GENERIC_6", "AXIS_GENERIC_7", "AXIS_GENERIC_8", "AXIS_GENERIC_9", "AXIS_GENERIC_10",
        "AXIS_GENERIC_11", "AXIS_GENERIC_12", "AXIS_GENERIC_13", "AXIS_GENERIC_14",
        "AXIS_GENERIC_15", "AXIS_GENERIC_16",
    };

    /** "AXIS_X" style label of axis, or its number as a string when it has no label. */
    public static String axisToString(int axis) {
        String name = axis >= 0 && axis < AXIS_NAMES.length ? AXIS_NAMES[axis] : null;
        return name != null ? name : Integer.toString(axis);
    }

    /** The axis for a label from axisToString (or a plain number); -1 if there is none. */
    public static int axisFromString(String symbolicName) {
        if (symbolicName.startsWith("AXIS_")) {
            for (int i = 0; i < AXIS_NAMES.length; i++) {
                if (symbolicName.equals(AXIS_NAMES[i])) return i;
            }
        }
        try {
            return Integer.parseInt(symbolicName, 10);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }
    public static final int EDGE_TOP = 0x00000001;
    public static final int EDGE_BOTTOM = 0x00000002;
    public static final int EDGE_LEFT = 0x00000004;
    public static final int EDGE_RIGHT = 0x00000008;
    public static final int FLAG_WINDOW_IS_OBSCURED = 0x1;
    public static final int FLAG_WINDOW_IS_PARTIALLY_OBSCURED = 0x2;
    public static final int FLAG_CANCELED = 0x20;
    public static final int CLASSIFICATION_NONE = 0;
    public static final int INVALID_POINTER_ID = -1;

    /** One pointer's position and contact shape. */
    public static final class PointerCoords {
        public float x;
        public float y;
        public float pressure;
        public float size;
        public float touchMajor;
        public float touchMinor;
        public float toolMajor;
        public float toolMinor;
        public float orientation;
        private float mVscroll;
        private float mHscroll;

        public PointerCoords() {}

        public PointerCoords(PointerCoords other) {
            copyFrom(other);
        }

        public void clear() {
            x = y = pressure = size = touchMajor = touchMinor = toolMajor = toolMinor = orientation = 0;
            mVscroll = mHscroll = 0;
        }

        public void copyFrom(PointerCoords o) {
            x = o.x;
            y = o.y;
            pressure = o.pressure;
            size = o.size;
            touchMajor = o.touchMajor;
            touchMinor = o.touchMinor;
            toolMajor = o.toolMajor;
            toolMinor = o.toolMinor;
            orientation = o.orientation;
            mVscroll = o.mVscroll;
            mHscroll = o.mHscroll;
        }

        public float getAxisValue(int axis) {
            switch (axis) {
                case AXIS_X: return x;
                case AXIS_Y: return y;
                case AXIS_PRESSURE: return pressure;
                case AXIS_SIZE: return size;
                case AXIS_TOUCH_MAJOR: return touchMajor;
                case AXIS_TOUCH_MINOR: return touchMinor;
                case AXIS_TOOL_MAJOR: return toolMajor;
                case AXIS_TOOL_MINOR: return toolMinor;
                case AXIS_ORIENTATION: return orientation;
                case AXIS_VSCROLL: return mVscroll;
                case AXIS_HSCROLL: return mHscroll;
                default: return 0;
            }
        }

        public void setAxisValue(int axis, float value) {
            switch (axis) {
                case AXIS_X: x = value; break;
                case AXIS_Y: y = value; break;
                case AXIS_PRESSURE: pressure = value; break;
                case AXIS_SIZE: size = value; break;
                case AXIS_TOUCH_MAJOR: touchMajor = value; break;
                case AXIS_TOUCH_MINOR: touchMinor = value; break;
                case AXIS_TOOL_MAJOR: toolMajor = value; break;
                case AXIS_TOOL_MINOR: toolMinor = value; break;
                case AXIS_ORIENTATION: orientation = value; break;
                case AXIS_VSCROLL: mVscroll = value; break;
                case AXIS_HSCROLL: mHscroll = value; break;
                default: break;  // axes a mouse has no value for
            }
        }
    }

    /** One pointer's identity and tool. */
    public static final class PointerProperties {
        public int id;
        public int toolType;

        public PointerProperties() {
            clear();
        }

        public PointerProperties(PointerProperties other) {
            copyFrom(other);
        }

        public void clear() {
            id = INVALID_POINTER_ID;
            toolType = TOOL_TYPE_UNKNOWN;
        }

        public void copyFrom(PointerProperties o) {
            id = o.id;
            toolType = o.toolType;
        }
    }

    private int action;
    private float x;
    private float y;
    private float rawX;
    private float rawY;
    private final long downTime;
    private long eventTime;
    private final int metaState;
    private int buttonState;
    private int source = InputDevice.SOURCE_MOUSE;
    private int flags;
    private int edgeFlags;
    private int pointerId;
    private int toolType = TOOL_TYPE_MOUSE;
    private float pressure = 1f;
    private float size;
    private float vscroll;
    private float hscroll;

    private MotionEvent(long downTime, long eventTime, int action, float x, float y, int metaState) {
        this.downTime = downTime;
        this.eventTime = eventTime;
        this.action = action;
        this.x = x;
        this.y = y;
        this.rawX = x;
        this.rawY = y;
        this.metaState = metaState;
    }

    public static MotionEvent obtain(long downTime, long eventTime, int action, float x, float y,
            int metaState) {
        return new MotionEvent(downTime, eventTime, action, x, y, metaState);
    }

    public static MotionEvent obtain(long downTime, long eventTime, int action, float x, float y,
            float pressure, float size, int metaState, float xPrecision, float yPrecision, int deviceId,
            int edgeFlags) {
        MotionEvent e = new MotionEvent(downTime, eventTime, action, x, y, metaState);
        e.pressure = pressure;
        e.size = size;
        e.edgeFlags = edgeFlags;
        return e;
    }

    /** The multi-pointer form; this platform has one pointer, so only the first is kept. */
    public static MotionEvent obtain(long downTime, long eventTime, int action, int pointerCount,
            PointerProperties[] pointerProperties, PointerCoords[] pointerCoords, int metaState, int buttonState,
            float xPrecision, float yPrecision, int deviceId, int edgeFlags, int source, int flags) {
        PointerCoords c = pointerCoords[0];
        MotionEvent e = new MotionEvent(downTime, eventTime, action, c.x, c.y, metaState);
        e.pressure = c.pressure;
        e.size = c.size;
        e.vscroll = c.mVscroll;
        e.hscroll = c.mHscroll;
        e.pointerId = pointerProperties[0].id;
        e.toolType = pointerProperties[0].toolType;
        e.buttonState = buttonState;
        e.edgeFlags = edgeFlags;
        e.source = source;
        e.flags = flags;
        return e;
    }

    public static MotionEvent obtain(MotionEvent other) {
        MotionEvent e = new MotionEvent(other.downTime, other.eventTime, other.action, other.x, other.y,
                other.metaState);
        e.rawX = other.rawX;
        e.rawY = other.rawY;
        e.buttonState = other.buttonState;
        e.source = other.source;
        e.flags = other.flags;
        e.edgeFlags = other.edgeFlags;
        e.pointerId = other.pointerId;
        e.toolType = other.toolType;
        e.pressure = other.pressure;
        e.size = other.size;
        e.vscroll = other.vscroll;
        e.hscroll = other.hscroll;
        return e;
    }

    public static MotionEvent obtainNoHistory(MotionEvent other) {
        return obtain(other);
    }

    /** @hide A wheel or trackpad scroll at (x, y); values in getVerticalScrollFactor units. */
    public static MotionEvent obtainScroll(long time, float x, float y, float hscroll, float vscroll) {
        MotionEvent e = new MotionEvent(time, time, ACTION_SCROLL, x, y, 0);
        e.hscroll = hscroll;
        e.vscroll = vscroll;
        return e;
    }

    public int getAction() { return action; }
    public int getActionMasked() { return action & ACTION_MASK; }
    public int getActionIndex() { return (action & ACTION_POINTER_INDEX_MASK) >> ACTION_POINTER_INDEX_SHIFT; }
    public void setAction(int action) { this.action = action; }
    public float getX() { return x; }
    public float getY() { return y; }
    public float getX(int pointerIndex) { return x; }
    public float getY(int pointerIndex) { return y; }
    public float getRawX() { return rawX; }
    public float getRawY() { return rawY; }
    public float getRawX(int pointerIndex) { return rawX; }
    public float getRawY(int pointerIndex) { return rawY; }
    public int getPointerCount() { return 1; }
    public int getPointerId(int pointerIndex) { return pointerId; }
    public final int findPointerIndex(int id) { return id == pointerId ? 0 : -1; }
    public long getDownTime() { return downTime; }
    @Override public long getEventTime() { return eventTime; }
    /** The Mac's pointing device, as one virtual device. */
    @Override public int getDeviceId() { return 0; }
    @Override public int getSource() { return source; }
    public void setSource(int source) { this.source = source; }
    public int getMetaState() { return metaState; }
    public int getButtonState() { return buttonState; }
    public boolean isButtonPressed(int button) { return button != 0 && (buttonState & button) == button; }
    public int getActionButton() { return 0; }
    public int getFlags() { return flags; }
    public int getEdgeFlags() { return edgeFlags; }
    public void setEdgeFlags(int flags) { edgeFlags = flags; }
    public int getClassification() { return CLASSIFICATION_NONE; }
    public float getPressure() { return pressure; }
    public float getPressure(int pointerIndex) { return pressure; }
    public float getSize() { return size; }
    public float getSize(int pointerIndex) { return size; }
    public float getTouchMajor() { return 0; }
    public float getTouchMinor() { return 0; }
    public float getOrientation() { return 0; }
    public float getXPrecision() { return 1f; }
    public float getYPrecision() { return 1f; }
    public int getToolType(int pointerIndex) { return toolType; }
    public int getHistorySize() { return 0; }
    public long getHistoricalEventTime(int pos) { return eventTime; }
    public float getHistoricalX(int pos) { return x; }
    public float getHistoricalY(int pos) { return y; }
    public float getHistoricalX(int pointerIndex, int pos) { return x; }
    public float getHistoricalY(int pointerIndex, int pos) { return y; }
    public float getHistoricalAxisValue(int axis, int pos) { return getAxisValue(axis); }
    public float getHistoricalAxisValue(int axis, int pointerIndex, int pos) { return getAxisValue(axis); }

    public float getAxisValue(int axis) {
        switch (axis) {
            case AXIS_X: return x;
            case AXIS_Y: return y;
            case AXIS_PRESSURE: return pressure;
            case AXIS_SIZE: return size;
            case AXIS_VSCROLL: return vscroll;
            case AXIS_HSCROLL: return hscroll;
            default: return 0;
        }
    }

    public float getAxisValue(int axis, int pointerIndex) { return getAxisValue(axis); }

    public void getPointerCoords(int pointerIndex, PointerCoords out) {
        out.clear();
        out.x = x;
        out.y = y;
        out.pressure = pressure;
        out.size = size;
        out.mVscroll = vscroll;
        out.mHscroll = hscroll;
    }

    public void getPointerProperties(int pointerIndex, PointerProperties out) {
        out.id = pointerId;
        out.toolType = toolType;
    }

    /** No history is kept: the event becomes the new sample. */
    public void addBatch(long eventTime, float x, float y, float pressure, float size, int metaState) {
        offsetLocation(x - this.x, y - this.y);
        this.eventTime = eventTime;
        this.pressure = pressure;
        this.size = size;
    }

    public void addBatch(long eventTime, PointerCoords[] pointerCoords, int metaState) {
        addBatch(eventTime, pointerCoords[0].x, pointerCoords[0].y, pointerCoords[0].pressure,
                pointerCoords[0].size, metaState);
    }

    public void offsetLocation(float deltaX, float deltaY) {
        x += deltaX;
        y += deltaY;
    }

    public void setLocation(float x, float y) {
        this.x = x;
        this.y = y;
    }

    /** Applies matrix to the position (raw coordinates are screen-relative and stay). */
    public void transform(android.graphics.Matrix matrix) {
        float[] p = {x, y};
        matrix.mapPoints(p);
        x = p[0];
        y = p[1];
    }

    public void recycle() {}

    @Override
    public String toString() {
        return "MotionEvent { action=" + action + " x=" + x + " y=" + y + " }";
    }
}
