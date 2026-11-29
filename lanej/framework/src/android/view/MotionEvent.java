package android.view;

/** A pointer event (the mouse acts as one finger). Coordinates are in pixels. */
public final class MotionEvent {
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
    public static final int TOOL_TYPE_UNKNOWN = 0;
    public static final int TOOL_TYPE_FINGER = 1;
    public static final int TOOL_TYPE_STYLUS = 2;
    public static final int TOOL_TYPE_MOUSE = 3;
    public static final int AXIS_X = 0;
    public static final int AXIS_Y = 1;
    public static final int AXIS_VSCROLL = 9;
    public static final int AXIS_HSCROLL = 10;

    private int action;
    private float x;
    private float y;
    private final float rawX;
    private final float rawY;
    private final long downTime;
    private final long eventTime;
    private final int metaState;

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

    public static MotionEvent obtain(MotionEvent other) {
        MotionEvent e = new MotionEvent(other.downTime, other.eventTime, other.action, other.x,
                other.y, other.metaState);
        return e;
    }

    public int getAction() { return action; }
    public int getActionMasked() { return action & ACTION_MASK; }
    public int getActionIndex() { return 0; }
    public void setAction(int action) { this.action = action; }
    public float getX() { return x; }
    public float getY() { return y; }
    public float getX(int pointerIndex) { return x; }
    public float getY(int pointerIndex) { return y; }
    public float getRawX() { return rawX; }
    public float getRawY() { return rawY; }
    public int getPointerCount() { return 1; }
    public int getPointerId(int pointerIndex) { return 0; }
    public final int findPointerIndex(int pointerId) { return pointerId == 0 ? 0 : -1; }
    public long getDownTime() { return downTime; }
    public long getEventTime() { return eventTime; }
    public int getMetaState() { return metaState; }
    public float getPressure() { return 1f; }

    public void offsetLocation(float deltaX, float deltaY) {
        x += deltaX;
        y += deltaY;
    }

    public void setLocation(float x, float y) {
        this.x = x;
        this.y = y;
    }

    private float vscroll;
    private float hscroll;

    /** @hide A wheel or trackpad scroll at (x, y); values in getVerticalScrollFactor units. */
    public static MotionEvent obtainScroll(long time, float x, float y, float hscroll, float vscroll) {
        MotionEvent e = new MotionEvent(time, time, ACTION_SCROLL, x, y, 0);
        e.hscroll = hscroll;
        e.vscroll = vscroll;
        return e;
    }

    public float getAxisValue(int axis) {
        switch (axis) {
            case AXIS_VSCROLL: return vscroll;
            case AXIS_HSCROLL: return hscroll;
            default: return 0;
        }
    }

    public int getSource() { return 0x00002002; }  // SOURCE_MOUSE
    public int getButtonState() { return 0; }
    public int getToolType(int pointerIndex) { return 3; }  // TOOL_TYPE_MOUSE

    public void recycle() {}

    @Override
    public String toString() {
        return "MotionEvent { action=" + action + " x=" + x + " y=" + y + " }";
    }
}
