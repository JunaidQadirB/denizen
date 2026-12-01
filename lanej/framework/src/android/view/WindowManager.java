package android.view;

/** Windows of this app. Only the default display exists; extra windows are not supported. */
public interface WindowManager extends ViewManager {
    Display getDefaultDisplay();
    void removeViewImmediate(View view);

    /** The app's window: the Mac window's size, no insets. */
    default WindowMetrics getCurrentWindowMetrics() {
        android.util.DisplayMetrics m = new android.util.DisplayMetrics();
        getDefaultDisplay().getMetrics(m);
        return new WindowMetrics(new android.graphics.Rect(0, 0, m.widthPixels, m.heightPixels),
                WindowInsets.CONSUMED, m.density);
    }

    /** The largest the window can be: the window itself, as the display is that window here. */
    default WindowMetrics getMaximumWindowMetrics() { return getCurrentWindowMetrics(); }

    /** A window's attributes. */
    class LayoutParams extends ViewGroup.LayoutParams {
        public static final int TYPE_BASE_APPLICATION = 1;
        public static final int TYPE_APPLICATION = 2;
        public static final int TYPE_APPLICATION_PANEL = 1000;
        public static final int TYPE_APPLICATION_SUB_PANEL = 1002;
        public static final int TYPE_APPLICATION_ATTACHED_DIALOG = 1003;
        public static final int FLAG_DIM_BEHIND = 0x00000002;
        public static final int FLAG_NOT_FOCUSABLE = 0x00000008;
        public static final int FLAG_NOT_TOUCHABLE = 0x00000010;
        public static final int FLAG_NOT_TOUCH_MODAL = 0x00000020;
        public static final int FLAG_KEEP_SCREEN_ON = 0x00000080;
        public static final int FLAG_LAYOUT_IN_SCREEN = 0x00000100;
        public static final int FLAG_LAYOUT_NO_LIMITS = 0x00000200;
        public static final int FLAG_FULLSCREEN = 0x00000400;
        public static final int FLAG_SECURE = 0x00002000;
        public static final int FLAG_ALT_FOCUSABLE_IM = 0x00020000;
        public static final int FLAG_WATCH_OUTSIDE_TOUCH = 0x00040000;
        public static final int FLAG_SHOW_WHEN_LOCKED = 0x00080000;
        public static final int FLAG_TRANSLUCENT_STATUS = 0x04000000;
        public static final int FLAG_TRANSLUCENT_NAVIGATION = 0x08000000;
        public static final int FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS = 0x80000000;
        public static final int SOFT_INPUT_STATE_UNSPECIFIED = 0;
        public static final int SOFT_INPUT_STATE_HIDDEN = 2;
        public static final int SOFT_INPUT_STATE_ALWAYS_HIDDEN = 3;
        public static final int SOFT_INPUT_ADJUST_UNSPECIFIED = 0x00;
        public static final int SOFT_INPUT_ADJUST_RESIZE = 0x10;
        public static final int SOFT_INPUT_ADJUST_PAN = 0x20;
        public static final int SOFT_INPUT_ADJUST_NOTHING = 0x30;
        public static final int LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT = 0;
        public static final int LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES = 1;

        public int x;
        public int y;
        public int type = TYPE_APPLICATION;
        public int flags;
        public int softInputMode;
        public int gravity;
        public float horizontalMargin;
        public float verticalMargin;
        public int format;
        public int windowAnimations;
        public float alpha = 1f;
        public float dimAmount = 1f;
        public float screenBrightness = -1f;
        public int screenOrientation = -1;
        public int systemUiVisibility;
        public int layoutInDisplayCutoutMode;
        public android.os.IBinder token;
        public String packageName;
        private CharSequence mTitle = "";

        public LayoutParams() {
            super(MATCH_PARENT, MATCH_PARENT);
        }

        public LayoutParams(int type, int flags) {
            this(type);
            this.flags = flags;
        }

        public LayoutParams(int type, int flags, int format) {
            this(type, flags);
            this.format = format;
        }

        public LayoutParams(int w, int h, int x, int y, int type, int flags, int format) {
            this(w, h, type, flags, format);
            this.x = x;
            this.y = y;
        }

        public LayoutParams(int type) {
            this();
            this.type = type;
        }

        public LayoutParams(int w, int h, int type, int flags, int format) {
            super(w, h);
            this.type = type;
            this.flags = flags;
            this.format = format;
        }

        public final void setTitle(CharSequence title) { mTitle = title == null ? "" : title; }
        public final CharSequence getTitle() { return mTitle; }

        public final int copyFrom(LayoutParams o) {
            width = o.width;
            height = o.height;
            x = o.x;
            y = o.y;
            type = o.type;
            flags = o.flags;
            softInputMode = o.softInputMode;
            gravity = o.gravity;
            format = o.format;
            windowAnimations = o.windowAnimations;
            alpha = o.alpha;
            dimAmount = o.dimAmount;
            screenOrientation = o.screenOrientation;
            mTitle = o.mTitle;
            return 0;
        }
    }
}
