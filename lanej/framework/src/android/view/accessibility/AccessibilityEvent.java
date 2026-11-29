package android.view.accessibility;

/** An accessibility event. No accessibility service runs here, so events are built and dropped. */
public final class AccessibilityEvent extends AccessibilityRecord {
    public static final int TYPE_VIEW_CLICKED = 0x00000001;
    public static final int TYPE_VIEW_LONG_CLICKED = 0x00000002;
    public static final int TYPE_VIEW_SELECTED = 0x00000004;
    public static final int TYPE_VIEW_FOCUSED = 0x00000008;
    public static final int TYPE_VIEW_TEXT_CHANGED = 0x00000010;
    public static final int TYPE_WINDOW_STATE_CHANGED = 0x00000020;
    public static final int TYPE_NOTIFICATION_STATE_CHANGED = 0x00000040;
    public static final int TYPE_VIEW_HOVER_ENTER = 0x00000080;
    public static final int TYPE_VIEW_HOVER_EXIT = 0x00000100;
    public static final int TYPE_VIEW_SCROLLED = 0x00001000;
    public static final int TYPE_WINDOW_CONTENT_CHANGED = 0x00000800;
    public static final int TYPE_ANNOUNCEMENT = 0x00004000;
    public static final int TYPE_VIEW_ACCESSIBILITY_FOCUSED = 0x00008000;
    public static final int CONTENT_CHANGE_TYPE_UNDEFINED = 0;
    public static final int CONTENT_CHANGE_TYPE_SUBTREE = 1;
    public static final int CONTENT_CHANGE_TYPE_TEXT = 2;
    public static final int CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION = 4;
    public static final int CONTENT_CHANGE_TYPE_PANE_TITLE = 8;
    public static final int CONTENT_CHANGE_TYPE_PANE_APPEARED = 16;
    public static final int CONTENT_CHANGE_TYPE_PANE_DISAPPEARED = 32;

    private int mEventType;
    private int mContentChangeTypes;
    private CharSequence mPackageName;
    private long mEventTime;
    private int mAction;
    private int mMovementGranularity;

    private AccessibilityEvent() {}

    public static AccessibilityEvent obtain() { return new AccessibilityEvent(); }

    public static AccessibilityEvent obtain(int eventType) {
        AccessibilityEvent e = new AccessibilityEvent();
        e.mEventType = eventType;
        return e;
    }

    public static AccessibilityEvent obtain(AccessibilityEvent event) { return obtain(event.mEventType); }

    public int getEventType() { return mEventType; }
    public void setEventType(int eventType) { mEventType = eventType; }
    public int getContentChangeTypes() { return mContentChangeTypes; }
    public void setContentChangeTypes(int changeTypes) { mContentChangeTypes = changeTypes; }
    public CharSequence getPackageName() { return mPackageName; }
    public void setPackageName(CharSequence packageName) { mPackageName = packageName; }
    public long getEventTime() { return mEventTime; }
    public void setEventTime(long eventTime) { mEventTime = eventTime; }
    public int getAction() { return mAction; }
    public void setAction(int action) { mAction = action; }
    public int getMovementGranularity() { return mMovementGranularity; }
    public void setMovementGranularity(int granularity) { mMovementGranularity = granularity; }
    public int getRecordCount() { return 0; }
    public void appendRecord(AccessibilityRecord record) {}
    public AccessibilityRecord getRecord(int index) { return null; }
    public static String eventTypeToString(int eventType) { return Integer.toHexString(eventType); }
}
