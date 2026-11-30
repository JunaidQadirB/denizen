package android.accessibilityservice;

/** An accessibility service's configuration. */
public class AccessibilityServiceInfo {
    public static final int FEEDBACK_SPOKEN = 0x1;
    public static final int FEEDBACK_HAPTIC = 0x2;
    public static final int FEEDBACK_AUDIBLE = 0x4;
    public static final int FEEDBACK_VISUAL = 0x8;
    public static final int FEEDBACK_GENERIC = 0x10;
    public static final int FEEDBACK_ALL_MASK = 0xFFFFFFFF;
    public static final int DEFAULT = 0x1;
    public static final int FLAG_INCLUDE_NOT_IMPORTANT_VIEWS = 0x2;
    public static final int FLAG_REQUEST_TOUCH_EXPLORATION_MODE = 0x4;
    public static final int FLAG_REPORT_VIEW_IDS = 0x10;
    public static final int FLAG_REQUEST_FILTER_KEY_EVENTS = 0x20;
    public static final int FLAG_RETRIEVE_INTERACTIVE_WINDOWS = 0x40;
    public int eventTypes;
    public String[] packageNames;
    public int feedbackType;
    public long notificationTimeout;
    public int flags;

    public AccessibilityServiceInfo() {}
    public String getId() { return ""; }
    public android.content.pm.ResolveInfo getResolveInfo() { return null; }
    public String loadDescription(android.content.pm.PackageManager pm) { return null; }
}
