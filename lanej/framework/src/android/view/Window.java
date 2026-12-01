package android.view;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.accessibility.AccessibilityEvent;

/**
 * An Activity's window: its decor view, the content parent (android.R.id.content)
 * that setContentView fills, its attributes and its Callback (the Activity, or
 * a wrapper AppCompat installs). On macOS the NSWindow is shared by every
 * Activity; flags, soft-input modes and system-bar colors are kept and have
 * no visual effect.
 */
public class Window {
    public static final int FEATURE_OPTIONS_PANEL = 0;
    public static final int FEATURE_NO_TITLE = 1;
    public static final int FEATURE_PROGRESS = 2;
    public static final int FEATURE_LEFT_ICON = 3;
    public static final int FEATURE_RIGHT_ICON = 4;
    public static final int FEATURE_INDETERMINATE_PROGRESS = 5;
    public static final int FEATURE_CONTEXT_MENU = 6;
    public static final int FEATURE_CUSTOM_TITLE = 7;
    public static final int FEATURE_ACTION_BAR = 8;
    public static final int FEATURE_ACTION_BAR_OVERLAY = 9;
    public static final int FEATURE_ACTION_MODE_OVERLAY = 10;
    public static final int FEATURE_CONTENT_TRANSITIONS = 12;
    public static final int FEATURE_ACTIVITY_TRANSITIONS = 13;
    public static final int ID_ANDROID_CONTENT = 0x01020002;
    public static final int DECOR_CAPTION_SHADE_AUTO = 0;

    /** What a window tells its owner: input, menus, focus and content changes. */
    public interface Callback {
        boolean dispatchKeyEvent(KeyEvent event);
        boolean dispatchKeyShortcutEvent(KeyEvent event);
        boolean dispatchTouchEvent(MotionEvent event);
        boolean dispatchTrackballEvent(MotionEvent event);
        boolean dispatchGenericMotionEvent(MotionEvent event);
        boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event);
        View onCreatePanelView(int featureId);
        boolean onCreatePanelMenu(int featureId, Menu menu);
        boolean onPreparePanel(int featureId, View view, Menu menu);
        boolean onMenuOpened(int featureId, Menu menu);
        boolean onMenuItemSelected(int featureId, MenuItem item);
        void onWindowAttributesChanged(WindowManager.LayoutParams attrs);
        void onContentChanged();
        void onWindowFocusChanged(boolean hasFocus);
        void onAttachedToWindow();
        void onDetachedFromWindow();
        void onPanelClosed(int featureId, Menu menu);
        boolean onSearchRequested();
        boolean onSearchRequested(SearchEvent searchEvent);
        ActionMode onWindowStartingActionMode(ActionMode.Callback callback);
        ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type);
        void onActionModeStarted(ActionMode mode);
        void onActionModeFinished(ActionMode mode);
        default void onProvideKeyboardShortcuts(java.util.List<KeyboardShortcutGroup> data, Menu menu, int deviceId) {}
        default void onPointerCaptureChanged(boolean hasCapture) {}
    }

    private final Context mContext;
    private ViewGroup mDecor;
    private ViewGroup mContentParent;
    private final DecorInstaller mInstaller;
    private final WindowManager.LayoutParams mAttrs = new WindowManager.LayoutParams();
    private Callback mCallback;
    private WindowManager mWindowManager;
    private int mFeatures;
    private int mStatusBarColor;
    private int mNavigationBarColor;
    private float mElevation;

    /** @hide Makes the decor (after the theme is final) and returns {decor, content parent}. */
    public interface DecorInstaller {
        ViewGroup[] installDecor();
    }

    /** @hide */
    public Window(Context context, DecorInstaller installer) {
        mContext = context;
        mInstaller = installer;
    }

    private void ensureDecor() {
        if (mDecor == null) {
            ViewGroup[] views = mInstaller.installDecor();
            mDecor = views[0];
            mContentParent = views[1];
        }
    }

    public final Context getContext() { return mContext; }
    public void setCallback(Callback callback) { mCallback = callback; }
    public final Callback getCallback() { return mCallback; }
    public final WindowManager.LayoutParams getAttributes() { return mAttrs; }

    public void setAttributes(WindowManager.LayoutParams a) {
        mAttrs.copyFrom(a);
        dispatchAttributesChanged();
    }

    private void dispatchAttributesChanged() {
        if (mCallback != null) mCallback.onWindowAttributesChanged(mAttrs);
    }

    public void addFlags(int flags) { setFlags(flags, flags); }
    public void clearFlags(int flags) { setFlags(0, flags); }

    public void setFlags(int flags, int mask) {
        mAttrs.flags = (mAttrs.flags & ~mask) | (flags & mask);
        dispatchAttributesChanged();
    }

    public void setSoftInputMode(int mode) { mAttrs.softInputMode = mode; }
    public void setLayout(int width, int height) { mAttrs.width = width; mAttrs.height = height; }
    public void setGravity(int gravity) { mAttrs.gravity = gravity; }
    public void setType(int type) { mAttrs.type = type; }
    public void setFormat(int format) { mAttrs.format = format; }
    public void setWindowAnimations(int resId) { mAttrs.windowAnimations = resId; }
    public void setDimAmount(float amount) { mAttrs.dimAmount = amount; }
    public void setTitle(CharSequence title) { mAttrs.setTitle(title); }
    public void setTitleColor(int textColor) {}
    public void setStatusBarColor(int color) { mStatusBarColor = color; }
    public int getStatusBarColor() { return mStatusBarColor; }
    public void setNavigationBarColor(int color) { mNavigationBarColor = color; }
    public int getNavigationBarColor() { return mNavigationBarColor; }
    public void setNavigationBarDividerColor(int color) {}
    public void setElevation(float elevation) { mElevation = elevation; }
    public float getElevation() { return mElevation; }
    public void setClipToOutline(boolean clipToOutline) {}
    public void setUiOptions(int uiOptions) {}
    public void setDecorCaptionShade(int shade) {}
    public boolean isFloating() { return false; }
    public boolean isActive() { return true; }
    public Window getContainer() { return null; }
    public void setLocalFocus(boolean hasFocus, boolean inTouchMode) {}
    public void takeKeyEvents(boolean get) {}
    public void setAllowEnterTransitionOverlap(boolean allow) {}
    public void setAllowReturnTransitionOverlap(boolean allow) {}

    /** Activity transitions are kept for the getters; they do not run (changes show at once). */
    private final android.transition.Transition[] mTransitions = new android.transition.Transition[8];
    public void setEnterTransition(android.transition.Transition t) { mTransitions[0] = t; }
    public void setExitTransition(android.transition.Transition t) { mTransitions[1] = t; }
    public void setReturnTransition(android.transition.Transition t) { mTransitions[2] = t; }
    public void setReenterTransition(android.transition.Transition t) { mTransitions[3] = t; }
    public void setSharedElementEnterTransition(android.transition.Transition t) { mTransitions[4] = t; }
    public void setSharedElementExitTransition(android.transition.Transition t) { mTransitions[5] = t; }
    public void setSharedElementReturnTransition(android.transition.Transition t) { mTransitions[6] = t; }
    public void setSharedElementReenterTransition(android.transition.Transition t) { mTransitions[7] = t; }
    public android.transition.Transition getEnterTransition() { return mTransitions[0]; }
    public android.transition.Transition getExitTransition() { return mTransitions[1]; }
    public android.transition.Transition getReturnTransition() { return mTransitions[2]; }
    public android.transition.Transition getReenterTransition() { return mTransitions[3]; }
    public android.transition.Transition getSharedElementEnterTransition() { return mTransitions[4]; }
    public android.transition.Transition getSharedElementExitTransition() { return mTransitions[5]; }
    public android.transition.Transition getSharedElementReturnTransition() { return mTransitions[6]; }
    public android.transition.Transition getSharedElementReenterTransition() { return mTransitions[7]; }
    public void setTransitionBackgroundFadeDuration(long fadeDurationMillis) {}
    public void setSharedElementsUseOverlay(boolean sharedElementsUseOverlay) {}
    public void setColorMode(int colorMode) {}
    public void setDecorFitsSystemWindows(boolean decorFitsSystemWindows) {}

    private WindowInsetsController mInsetsController;

    /** System bars: a Mac window has none, so showing and hiding them change nothing. */
    public WindowInsetsController getInsetsController() {
        if (mInsetsController == null) {
            mInsetsController = new WindowInsetsController() {
                private int mAppearance;
                private int mBehavior = BEHAVIOR_DEFAULT;
                @Override public void show(int types) {}
                @Override public void hide(int types) {}
                @Override public void setSystemBarsAppearance(int appearance, int mask) {
                    mAppearance = (mAppearance & ~mask) | (appearance & mask);
                }
                @Override public int getSystemBarsAppearance() { return mAppearance; }
                @Override public void setSystemBarsBehavior(int behavior) { mBehavior = behavior; }
                @Override public int getSystemBarsBehavior() { return mBehavior; }
            };
        }
        return mInsetsController;
    }
    /** System-bar scrims (API 29): a Mac window has no system bars to tint. */
    public void setStatusBarContrastEnforced(boolean ensureContrast) {}
    public void setNavigationBarContrastEnforced(boolean enforceContrast) {}
    public boolean isStatusBarContrastEnforced() { return false; }
    public boolean isNavigationBarContrastEnforced() { return false; }

    public boolean requestFeature(int featureId) {
        mFeatures |= 1 << featureId;
        return true;
    }

    public boolean hasFeature(int feature) { return (mFeatures & (1 << feature)) != 0; }

    public WindowManager getWindowManager() { return mWindowManager; }

    public void setWindowManager(WindowManager wm, Object appToken, String appName) {
        mWindowManager = wm;
    }

    public void setWindowManager(WindowManager wm, Object appToken, String appName, boolean hardwareAccelerated) {
        mWindowManager = wm;
    }

    public View getDecorView() { ensureDecor(); return mDecor; }
    public View peekDecorView() { return mDecor; }
    public View getCurrentFocus() {
        ViewRootImpl root = mDecor == null ? null : mDecor.getViewRootImpl();
        return root == null ? null : root.getFocusedView();
    }

    public LayoutInflater getLayoutInflater() { return LayoutInflater.from(mContext); }

    public <T extends View> T findViewById(int id) {
        ensureDecor();
        return mDecor.findViewById(id);
    }

    public final <T extends View> T requireViewById(int id) {
        T v = findViewById(id);
        if (v == null) throw new IllegalArgumentException("ID does not reference a View inside this Window");
        return v;
    }

    public void setContentView(int layoutResID) {
        ensureDecor();
        mContentParent.removeAllViews();
        getLayoutInflater().inflate(layoutResID, mContentParent, true);
        contentChanged();
    }

    public void setContentView(View view) {
        setContentView(view, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void setContentView(View view, ViewGroup.LayoutParams params) {
        ensureDecor();
        mContentParent.removeAllViews();
        mContentParent.addView(view, params);
        contentChanged();
    }

    public void addContentView(View view, ViewGroup.LayoutParams params) {
        ensureDecor();
        mContentParent.addView(view, params);
        contentChanged();
    }

    private void contentChanged() {
        if (mCallback != null) mCallback.onContentChanged();
    }

    public void setBackgroundDrawable(Drawable drawable) { ensureDecor(); mDecor.setBackground(drawable); }
    public void setBackgroundDrawableResource(int resId) { ensureDecor(); mDecor.setBackgroundResource(resId); }
    public void setBackgroundColor(int color) { setBackgroundDrawable(new ColorDrawable(color)); }

    public boolean superDispatchKeyEvent(KeyEvent event) {
        View focused = getCurrentFocus();
        return focused != null && focused.dispatchKeyEvent(event);
    }

    public boolean superDispatchKeyShortcutEvent(KeyEvent event) { return false; }
    public boolean superDispatchTouchEvent(MotionEvent event) { ensureDecor(); return mDecor.dispatchTouchEvent(event); }
    public boolean superDispatchGenericMotionEvent(MotionEvent event) { ensureDecor(); return mDecor.dispatchGenericMotionEvent(event); }

    public void invalidatePanelMenu(int featureId) {}
    public void openPanel(int featureId, KeyEvent event) {}
    public void closePanel(int featureId) {}
    public void closeAllPanels() {}
    public boolean isShortcutKey(int keyCode, KeyEvent event) { return false; }
    public void onConfigurationChanged(Configuration newConfig) {}
}
