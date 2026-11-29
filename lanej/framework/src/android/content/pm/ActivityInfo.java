package android.content.pm;

/** An &lt;activity&gt; of the running APK. */
public class ActivityInfo extends ComponentInfo {
    public static final int LAUNCH_MULTIPLE = 0;
    public static final int LAUNCH_SINGLE_TOP = 1;
    public static final int LAUNCH_SINGLE_TASK = 2;
    public static final int LAUNCH_SINGLE_INSTANCE = 3;
    public static final int SCREEN_ORIENTATION_UNSPECIFIED = -1;
    public static final int SCREEN_ORIENTATION_LANDSCAPE = 0;
    public static final int SCREEN_ORIENTATION_PORTRAIT = 1;
    public static final int CONFIG_LOCALE = 0x0004;
    public static final int CONFIG_ORIENTATION = 0x0080;
    public static final int CONFIG_SCREEN_LAYOUT = 0x0100;
    public static final int CONFIG_UI_MODE = 0x0200;
    public static final int CONFIG_SCREEN_SIZE = 0x0400;
    public static final int CONFIG_DENSITY = 0x1000;

    public int theme;
    public int launchMode;
    public int screenOrientation = SCREEN_ORIENTATION_UNSPECIFIED;
    public int configChanges;
    public int softInputMode;
    public int uiOptions;
    public int flags;
    public String parentActivityName;
    public String taskAffinity;
    public String targetActivity;
    public String permission;

    public ActivityInfo() {}

    public ActivityInfo(ActivityInfo orig) {
        super(orig);
        theme = orig.theme;
        launchMode = orig.launchMode;
        screenOrientation = orig.screenOrientation;
        configChanges = orig.configChanges;
        parentActivityName = orig.parentActivityName;
        flags = orig.flags;
    }

    public final int getThemeResource() {
        return theme != 0 ? theme : applicationInfo != null ? applicationInfo.theme : 0;
    }
}
