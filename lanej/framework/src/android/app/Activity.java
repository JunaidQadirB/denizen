package android.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ActionMode;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewRootImpl;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * One screen of the app. All Activities share the app's one macOS window:
 * the top of the stack shows its decor there. The lifecycle runs in Android's
 * order (ActivityThread drives it): onCreate, onStart, onResume; another
 * Activity on top gives onPause, onStop; coming back gives onRestart, onStart,
 * onResume; finish() (or Back, or closing the window) gives onPause, onStop,
 * onDestroy. Keys reach the Window's Callback first (the Activity, or the
 * wrapper AppCompat installs), as on Android.
 */
public class Activity extends ContextThemeWrapper
        implements KeyEvent.Callback, Window.Callback, LayoutInflater.Factory2, View.OnCreateContextMenuListener {
    private final java.util.List<Object[]> mBackCallbacks = new java.util.ArrayList<>();  // {priority, callback}
    public static final int RESULT_CANCELED = 0;
    public static final int RESULT_OK = -1;
    public static final int RESULT_FIRST_USER = 1;
    public static final int DEFAULT_KEYS_DISABLE = 0;

    private Application mApplication;
    private ActivityThread mThread;
    private Intent mIntent;
    private ComponentName mComponent;
    private CharSequence mTitle = "";
    private DecorView mDecor;
    private Window mWindow;
    private ActionBar mActionBar;
    private boolean mNoTitle;
    private boolean mFinishing;
    private boolean mDestroyed;
    private boolean mResumed;
    private boolean mStarted;
    private Handler mHandler;
    int mResultCode = RESULT_CANCELED;
    Intent mResultData;
    int mRequestCode = -1;
    Activity mCaller;

    public Activity() {}

    final void attach(Context base, ActivityThread thread, Application application, Intent intent,
            CharSequence title, int theme) {
        attachBaseContext(base);
        mThread = thread;
        mApplication = application;
        mIntent = intent;
        mComponent = intent.getComponent();
        mTitle = title;
        setTheme(theme);
        mHandler = new Handler(Looper.getMainLooper());
        LayoutInflater.from(this).setPrivateFactory(this);
        mWindow = new Window(this, () -> {
            mDecor = new DecorView(this, mNoTitle || mWindow.hasFeature(Window.FEATURE_NO_TITLE));
            mDecor.setTitle(mTitle);
            if (mDecor.actionBar() != null) {
                mActionBar = new ActionBar(mDecor.actionBar(), this);
            }
            return new ViewGroup[] {mDecor, mDecor.content()};
        });
        mWindow.setCallback(this);
        mWindow.setWindowManager(thread.windowManager(), null, null);
    }

    /** The decor view, made on first use (after onCreate had its chance to call setTheme). */
    final View getDecor() {
        return mWindow.getDecorView();
    }

    public final Application getApplication() { return mApplication; }
    public Intent getIntent() { return mIntent; }
    public void setIntent(Intent newIntent) { mIntent = newIntent; }
    public ComponentName getComponentName() { return mComponent; }
    /** The class name without the package prefix, as Android computes it. */
    public String getLocalClassName() {
        String pkg = getPackageName();
        String cls = mComponent != null ? mComponent.getClassName() : getClass().getName();
        int n = pkg.length();
        return cls.startsWith(pkg) && cls.length() > n && cls.charAt(n) == '.' ? cls.substring(n + 1) : cls;
    }

    /** Preferences private to this Activity (a file named after its class). */
    public android.content.SharedPreferences getPreferences(int mode) {
        return getSharedPreferences(getLocalClassName(), mode);
    }
    public String getCallingPackage() { return mCaller != null ? getPackageName() : null; }
    public ComponentName getCallingActivity() { return mCaller != null ? mCaller.getComponentName() : null; }
    public Window getWindow() { return mWindow; }
    public WindowManager getWindowManager() { return mWindow.getWindowManager(); }
    public View getCurrentFocus() { return mWindow.getCurrentFocus(); }

    public ActionBar getActionBar() {
        getDecor();
        return mActionBar;
    }

    /**
     * Makes a Toolbar in the layout the action bar: it shows the title and the options menu,
     * and its navigation button sends android.R.id.home. As on Android, a theme that already
     * gives the window an action bar is an error; null drops the Toolbar.
     */
    public void setActionBar(android.widget.Toolbar toolbar) {
        getDecor();
        if (mDecor != null && mDecor.actionBar() != null) {
            throw new IllegalStateException("This Activity already has an action bar supplied by the window decor. "
                    + "Do not request Window.FEATURE_ACTION_BAR and set android:windowActionBar to false in your "
                    + "theme to use a Toolbar instead.");
        }
        if (mActionBar instanceof ToolbarActionBar) ((ToolbarActionBar) mActionBar).toolbar().setMenu(null);
        mActionBar = toolbar == null ? null : new ToolbarActionBar(toolbar, mTitle, this);
        invalidateOptionsMenu();
    }

    public final boolean requestWindowFeature(int featureId) {
        if (featureId == Window.FEATURE_NO_TITLE) {
            if (mWindow.peekDecorView() != null) {
                throw new android.util.AndroidRuntimeException(
                        "requestFeature() must be called before adding content");
            }
            mNoTitle = true;
        }
        return mWindow.requestFeature(featureId);
    }

    @Override
    public Object getSystemService(String name) {
        if (WINDOW_SERVICE.equals(name)) return mWindow.getWindowManager();
        return super.getSystemService(name);
    }

    // ---------------------------------------------------------------- lifecycle

    protected void onCreate(Bundle savedInstanceState) {
        if (mApplication != null) mApplication.dispatchActivityCreated(this, savedInstanceState);
    }
    public void onCreate(Bundle savedInstanceState, android.os.PersistableBundle persistentState) { onCreate(savedInstanceState); }
    protected void onPostCreate(Bundle savedInstanceState) {}
    protected void onStart() {
        if (mApplication != null) mApplication.dispatchActivityStarted(this);
    }
    protected void onRestart() {}
    protected void onResume() {
        if (mApplication != null) mApplication.dispatchActivityResumed(this);
    }
    protected void onPostResume() {}
    protected void onPause() {
        if (mApplication != null) mApplication.dispatchActivityPaused(this);
    }
    protected void onStop() {
        if (mApplication != null) mApplication.dispatchActivityStopped(this);
    }
    protected void onDestroy() {
        if (mApplication != null) mApplication.dispatchActivityDestroyed(this);
    }
    protected void onSaveInstanceState(Bundle outState) {}
    protected void onRestoreInstanceState(Bundle savedInstanceState) {}
    protected void onNewIntent(Intent intent) {}
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {}
    protected void onUserLeaveHint() {}
    protected void onTitleChanged(CharSequence title, int color) {}
    public void onUserInteraction() {}
    public void onConfigurationChanged(Configuration newConfig) {}
    public void onLowMemory() {}
    public void onTrimMemory(int level) {}
    public void onMultiWindowModeChanged(boolean isInMultiWindowMode) {}
    public void onMultiWindowModeChanged(boolean isInMultiWindowMode, Configuration newConfig) {}
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode) {}
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {}
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {}
    /** Back first collapses an expanded action view (a SearchView) in a Toolbar action bar, as on Android. */
    public void onBackPressed() {
        if (mActionBar instanceof ToolbarActionBar && ((ToolbarActionBar) mActionBar).toolbar().hasExpandedActionView()) {
            ((ToolbarActionBar) mActionBar).toolbar().collapseActionView();
            return;
        }
        finish();
    }
    public Object onRetainNonConfigurationInstance() { return null; }
    public Object getLastNonConfigurationInstance() { return null; }
    public void reportFullyDrawn() {}
    public boolean isInMultiWindowMode() { return false; }
    public boolean isInPictureInPictureMode() { return false; }
    public boolean isChangingConfigurations() { return false; }
    public boolean hasWindowFocus() { return mResumed; }
    public void setVolumeControlStream(int streamType) {}
    public void setRequestedOrientation(int requestedOrientation) {}
    public int getRequestedOrientation() { return -1; }
    public void setDefaultKeyMode(int mode) {}
    public int getTaskId() { return 1; }
    public final boolean isChild() { return false; }
    public final Activity getParent() { return null; }
    public void dump(String prefix, java.io.FileDescriptor fd, java.io.PrintWriter writer, String[] args) {}

    /** Permissions are granted to Mac apps at install; every request succeeds at once. */
    public final void requestPermissions(String[] permissions, int requestCode) {
        final int[] results = new int[permissions.length];
        mHandler.post(() -> onRequestPermissionsResult(requestCode, permissions, results));
    }

    public boolean shouldShowRequestPermissionRationale(String permission) { return false; }

    // ---------------------------------------------------------------- content

    public void setContentView(int layoutResID) {
        mWindow.setContentView(layoutResID);
    }

    public void setContentView(View view) {
        mWindow.setContentView(view);
    }

    public void setContentView(View view, ViewGroup.LayoutParams params) {
        mWindow.setContentView(view, params);
    }

    public void addContentView(View view, ViewGroup.LayoutParams params) {
        mWindow.addContentView(view, params);
    }

    public <T extends View> T findViewById(int id) {
        return mWindow.findViewById(id);
    }

    public final <T extends View> T requireViewById(int id) {
        return mWindow.requireViewById(id);
    }

    public LayoutInflater getLayoutInflater() {
        return LayoutInflater.from(this);
    }

    public MenuInflater getMenuInflater() {
        return new MenuInflater(this);
    }

    public void setTitle(CharSequence title) {
        mTitle = title;
        if (mDecor != null) mDecor.setTitle(title);
        if (mActionBar instanceof ToolbarActionBar) ((ToolbarActionBar) mActionBar).setWindowTitle(title);
        onTitleChanged(title, 0);
        if (mThread != null) mThread.titleChanged(this);
    }

    public void setTitle(int titleId) {
        setTitle(getText(titleId));
    }

    public final CharSequence getTitle() { return mTitle; }
    public void setTitleColor(int textColor) {}
    public final void runOnUiThread(Runnable action) {
        if (Looper.getMainLooper().isCurrentThread()) {
            action.run();
        } else {
            mHandler.post(action);
        }
    }

    // ---------------------------------------------------------------- activities

    @Override
    public void startActivity(Intent intent) {
        startActivityForResult(intent, -1);
    }

    public void startActivity(Intent intent, Bundle options) {
        startActivity(intent);
    }

    public void startActivityForResult(Intent intent, int requestCode) {
        mThread.startActivity(this, intent, requestCode);
    }

    public void startActivityForResult(Intent intent, int requestCode, Bundle options) {
        startActivityForResult(intent, requestCode);
    }

    public void startActivities(Intent[] intents) {
        for (Intent i : intents) startActivity(i);
    }

    public void startIntentSenderForResult(IntentSender intent, int requestCode, Intent fillInIntent,
            int flagsMask, int flagsValues, int extraFlags) throws IntentSender.SendIntentException {
        throw new IntentSender.SendIntentException("IntentSenders are not supported yet");
    }

    public void startIntentSenderForResult(IntentSender intent, int requestCode, Intent fillInIntent,
            int flagsMask, int flagsValues, int extraFlags, Bundle options) throws IntentSender.SendIntentException {
        startIntentSenderForResult(intent, requestCode, fillInIntent, flagsMask, flagsValues, extraFlags);
    }

    public final void setResult(int resultCode) {
        setResult(resultCode, null);
    }

    public final void setResult(int resultCode, Intent data) {
        mResultCode = resultCode;
        mResultData = data;
    }

    @Override
    public boolean isUiContext() { return true; }

    /** The app that started this one; apps start each other only from the Mac here, so none is known. */
    public android.net.Uri getReferrer() { return null; }

    public android.view.DragAndDropPermissions requestDragAndDropPermissions(android.view.DragEvent event) {
        return android.view.DragAndDropPermissions.empty();
    }

    /** API 33 Back callbacks: kept in priority order (the framework's Back still goes to onBackPressed). */
    public android.window.OnBackInvokedDispatcher getOnBackInvokedDispatcher() {
        return new android.window.OnBackInvokedDispatcher() {
            @Override
            public void registerOnBackInvokedCallback(int priority, android.window.OnBackInvokedCallback callback) {
                int i = 0;
                while (i < mBackCallbacks.size() && (Integer) mBackCallbacks.get(i)[0] >= priority) i++;
                mBackCallbacks.add(i, new Object[] {priority, callback});
            }

            @Override
            public void unregisterOnBackInvokedCallback(android.window.OnBackInvokedCallback callback) {
                mBackCallbacks.removeIf(e -> e[1] == callback);
            }
        };
    }

    /** Window translucency cannot change after creation here. */
    public boolean setTranslucent(boolean translucent) { return false; }

    /** Shared-element transitions do not run here: this finishes at once. */
    public void finishAfterTransition() { finish(); }

    public void postponeEnterTransition() {}
    public void startPostponedEnterTransition() {}
    public void overrideActivityTransition(int overrideType, int enterAnim, int exitAnim) {}
    public void overrideActivityTransition(int overrideType, int enterAnim, int exitAnim, int backgroundColor) {}
    public void clearOverrideActivityTransition(int overrideType) {}
    public void onPictureInPictureUiStateChanged(android.app.PictureInPictureUiState pipState) {}

    @Override
    public void onCreateContextMenu(android.view.ContextMenu menu, android.view.View v,
            android.view.ContextMenu.ContextMenuInfo menuInfo) {}


    public void finish() {
        if (mFinishing) return;
        mFinishing = true;
        mThread.finishActivity(this);
    }

    public void finishAffinity() { mThread.finishAll(); }
    public void finishAndRemoveTask() { finishAffinity(); }
    public void recreate() {}
    public boolean isFinishing() { return mFinishing; }
    public boolean isDestroyed() { return mDestroyed; }
    public boolean isTaskRoot() { return mThread.isRoot(this); }
    public boolean moveTaskToBack(boolean nonRoot) { return false; }
    public void overridePendingTransition(int enterAnim, int exitAnim) {}

    // ---------------------------------------------------------------- menus

    private com.android.internal.view.menu.MenuBuilder mOptionsMenu;
    private boolean mMenuInvalidated;
    private com.android.internal.view.menu.MenuPopupHelper mMenuPopup;

    /** Rebuilds the options menu on the next pass of the main loop (once, however often it is asked). */
    public void invalidateOptionsMenu() {
        if (mMenuInvalidated || mHandler == null) return;
        mMenuInvalidated = true;
        mHandler.post(() -> {
            mMenuInvalidated = false;
            if (!mDestroyed) rebuildOptionsMenu();
        });
    }

    private void rebuildOptionsMenu() {
        com.android.internal.view.menu.MenuBuilder menu = new com.android.internal.view.menu.MenuBuilder(
                mActionBar != null ? mActionBar.getThemedContext() : this);
        menu.setCallback((m, item) -> onMenuItemSelected(Window.FEATURE_OPTIONS_PANEL, item));
        boolean show = onCreatePanelMenu(Window.FEATURE_OPTIONS_PANEL, menu)
                && onPreparePanel(Window.FEATURE_OPTIONS_PANEL, null, menu);
        mOptionsMenu = show ? menu : null;
        if (mDecor != null && mDecor.actionBar() != null) {
            final DecorView.ActionBarView bar = mDecor.actionBar();
            bar.setMenu(mOptionsMenu);
            // Items changed later (setVisible, setTitle, ...) show at once, as on Android.
            if (mOptionsMenu != null) mOptionsMenu.setOnChangedListener(() -> bar.setMenu(menu));
        } else if (mActionBar instanceof ToolbarActionBar) {
            ((ToolbarActionBar) mActionBar).toolbar().setMenu(mOptionsMenu);
        }
    }

    /** The menu key or openOptionsMenu: the overflow list (anchored to the bar, else the window's top end). */
    public void openOptionsMenu() {
        if (mOptionsMenu == null || mMenuInvalidated) rebuildOptionsMenu();
        if (mOptionsMenu == null) return;
        onPreparePanel(Window.FEATURE_OPTIONS_PANEL, null, mOptionsMenu);
        if (mDecor != null && mDecor.actionBar() != null && mDecor.actionBar().getVisibility() == View.VISIBLE) {
            mDecor.actionBar().showOverflow();
            return;
        }
        if (mActionBar instanceof ToolbarActionBar && mActionBar.isShowing()) {
            ((ToolbarActionBar) mActionBar).toolbar().showOverflowMenu();
            return;
        }
        View anchor = getWindow().peekDecorView();
        if (anchor == null) return;
        mMenuPopup = new com.android.internal.view.menu.MenuPopupHelper(this, mOptionsMenu, anchor);
        mMenuPopup.setGravity(android.view.Gravity.END);
        final Menu shown = mOptionsMenu;
        mMenuPopup.setOnDismissListener(() -> onPanelClosed(Window.FEATURE_OPTIONS_PANEL, shown));
        mMenuPopup.show();
    }

    public void closeOptionsMenu() {
        if (mMenuPopup != null) mMenuPopup.dismiss();
        if (mDecor != null && mDecor.actionBar() != null) mDecor.actionBar().closeOverflow();
        if (mActionBar instanceof ToolbarActionBar) ((ToolbarActionBar) mActionBar).toolbar().hideOverflowMenu();
    }

    /** The bar's Up arrow: an android.R.id.home item, as Android sends it. */
    void navigateHome() {
        com.android.internal.view.menu.MenuBuilder m = new com.android.internal.view.menu.MenuBuilder(this);
        onMenuItemSelected(Window.FEATURE_OPTIONS_PANEL, m.add(0, DecorView.ActionBarView.HOME_ID, 0, ""));
    }

    // ---------------------------------------------------------------- managed dialogs and cursors (deprecated, still used)

    private final android.util.SparseArray<Dialog> mManagedDialogs = new android.util.SparseArray<>();
    private final java.util.List<android.database.Cursor> mManagedCursors = new java.util.ArrayList<>();

    @Deprecated protected Dialog onCreateDialog(int id) { return null; }
    @Deprecated protected Dialog onCreateDialog(int id, Bundle args) { return onCreateDialog(id); }
    @Deprecated protected void onPrepareDialog(int id, Dialog dialog) {}
    @Deprecated protected void onPrepareDialog(int id, Dialog dialog, Bundle args) { onPrepareDialog(id, dialog); }

    @Deprecated public final void showDialog(int id) { showDialog(id, null); }

    /** Creates the dialog once (onCreateDialog), prepares it each time (onPrepareDialog) and shows it. */
    @Deprecated
    public final boolean showDialog(int id, Bundle args) {
        Dialog d = mManagedDialogs.get(id);
        if (d == null) {
            d = onCreateDialog(id, args);
            if (d == null) return false;
            d.setOwnerActivity(this);
            mManagedDialogs.put(id, d);
        }
        onPrepareDialog(id, d, args);
        d.show();
        return true;
    }

    @Deprecated
    public final void dismissDialog(int id) {
        Dialog d = mManagedDialogs.get(id);
        if (d == null) throw new IllegalArgumentException("no dialog with id " + id + " was ever shown via Activity#showDialog");
        d.dismiss();
    }

    @Deprecated
    public final void removeDialog(int id) {
        Dialog d = mManagedDialogs.get(id);
        if (d != null) {
            d.dismiss();
            mManagedDialogs.remove(id);
        }
    }

    @Deprecated
    public final android.database.Cursor managedQuery(android.net.Uri uri, String[] projection, String selection,
            String[] selectionArgs, String sortOrder) {
        android.database.Cursor c = getContentResolver().query(uri, projection, selection, selectionArgs, sortOrder);
        if (c != null) startManagingCursor(c);
        return c;
    }

    @Deprecated public void startManagingCursor(android.database.Cursor c) { mManagedCursors.add(c); }
    @Deprecated public void stopManagingCursor(android.database.Cursor c) { mManagedCursors.remove(c); }

    // ---------------------------------------------------------------- window and task calls with no Mac effect

    public void setTaskDescription(ActivityManager.TaskDescription taskDescription) {
        if (taskDescription != null && taskDescription.getLabel() != null) setTitle(taskDescription.getLabel());
    }
    public void setShowWhenLocked(boolean showWhenLocked) {}
    public void setInheritShowWhenLocked(boolean inheritShowWhenLocked) {}
    public void setTurnScreenOn(boolean turnScreenOn) {}
    public void setRecentsScreenshotEnabled(boolean enabled) {}
    public boolean enterPictureInPictureMode(PictureInPictureParams params) { return false; }
    @Deprecated public void enterPictureInPictureMode() {}
    public void setPictureInPictureParams(PictureInPictureParams params) {}
    public void setFinishOnTouchOutside(boolean finish) {}
    public void startLockTask() {}
    public void stopLockTask() {}
    @Deprecated public final void setProgressBarIndeterminateVisibility(boolean visible) {}
    @Deprecated public final void setProgressBarVisibility(boolean visible) {}
    @Deprecated public final void setProgressBarIndeterminate(boolean indeterminate) {}
    @Deprecated public final void setProgress(int progress) {}
    public final void setFeatureDrawableResource(int featureId, int resId) {}
    public void takeKeyEvents(boolean get) {}
    public final SearchEvent getSearchEvent() { return null; }
    public boolean isVoiceInteraction() { return false; }
    public void setImmersive(boolean i) {}
    public boolean isImmersive() { return false; }
    public final android.media.session.MediaController getMediaController() { return mMediaController; }
    public final void setMediaController(android.media.session.MediaController controller) { mMediaController = controller; }
    private android.media.session.MediaController mMediaController;
    public void startSearch(String initialQuery, boolean selectInitialQuery, Bundle appSearchData, boolean globalSearch) {}
    public void triggerSearch(String query, Bundle appSearchData) {}
    public boolean requestVisibleBehind(boolean visible) { return false; }

    public PendingIntent createPendingResult(int requestCode, Intent data, int flags) {
        return PendingIntent.getActivity(this, requestCode, data, flags);
    }

    public void registerForContextMenu(View view) { view.setOnCreateContextMenuListener(this); }
    public void unregisterForContextMenu(View view) { view.setOnCreateContextMenuListener(null); }
    public void openContextMenu(View view) { view.showContextMenu(); }
    public void closeContextMenu() {}
    public boolean onContextItemSelected(MenuItem item) { return false; }
    public void onContextMenuClosed(Menu menu) {}

    public boolean onCreateOptionsMenu(Menu menu) { return true; }
    public boolean onPrepareOptionsMenu(Menu menu) { return true; }
    public boolean onOptionsItemSelected(MenuItem item) { return false; }
    public void onOptionsMenuClosed(Menu menu) {}
    /** Up: to the manifest's parent activity when there is one, else finish (Android's onNavigateUp). */
    public boolean onNavigateUp() {
        Intent upIntent = getParentActivityIntent();
        if (upIntent == null) return false;
        navigateUpTo(upIntent);
        return true;
    }

    public boolean onNavigateUpFromChild(Activity child) { return onNavigateUp(); }

    /** An Intent for android:parentActivityName (or the PARENT_ACTIVITY meta-data), or null. */
    public Intent getParentActivityIntent() {
        String parent = mThread == null ? null : mThread.parentActivityOf(getComponentName());
        return parent == null ? null : new Intent().setClassName(this, parent);
    }

    /** Everything runs in one task, so up never needs a new one. */
    public boolean shouldUpRecreateTask(Intent targetIntent) { return false; }

    /**
     * Finishes this activity and everything above the nearest instance of
     * upIntent's activity, which is kept (as with singleTop); with no such
     * instance, starts it and finishes this one.
     */
    public boolean navigateUpTo(Intent upIntent) {
        if (mThread != null && mThread.navigateUpTo(this, upIntent)) return true;
        startActivity(upIntent);
        finish();
        return true;
    }

    public boolean navigateUpToFromChild(Activity child, Intent upIntent) { return navigateUpTo(upIntent); }

    // ---------------------------------------------------------------- Window.Callback

    /** The focused view first, then this Activity's onKeyDown/onKeyUp (Back finishes it). */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        onUserInteraction();
        if (mWindow.superDispatchKeyEvent(event)) {
            return true;
        }
        return event.dispatch(this);
    }

    @Override public boolean dispatchKeyShortcutEvent(KeyEvent event) { return false; }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) onUserInteraction();
        return mWindow.superDispatchTouchEvent(ev) || onTouchEvent(ev);
    }

    public boolean onTouchEvent(MotionEvent event) { return false; }
    @Override public boolean dispatchTrackballEvent(MotionEvent ev) { return false; }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        return mWindow.superDispatchGenericMotionEvent(ev);
    }

    @Override public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) { return false; }
    @Override public View onCreatePanelView(int featureId) { return null; }

    @Override
    public boolean onCreatePanelMenu(int featureId, Menu menu) {
        if (featureId != Window.FEATURE_OPTIONS_PANEL) return false;
        boolean show = onCreateOptionsMenu(menu);
        return mFragments.dispatchCreateOptionsMenu(menu, getMenuInflater()) | show;
    }

    @Override
    public boolean onPreparePanel(int featureId, View view, Menu menu) {
        if (featureId != Window.FEATURE_OPTIONS_PANEL) return true;
        boolean show = onPrepareOptionsMenu(menu);
        mFragments.dispatchPrepareOptionsMenu(menu);
        return show;
    }

    @Override public boolean onMenuOpened(int featureId, Menu menu) { return true; }

    @Override
    public boolean onMenuItemSelected(int featureId, MenuItem item) {
        if (featureId == Window.FEATURE_CONTEXT_MENU) {
            return onContextItemSelected(item) || mFragments.dispatchContextItemSelected(item);
        }
        if (onOptionsItemSelected(item)) return true;
        if (mFragments.dispatchOptionsItemSelected(item)) return true;
        if (item.getItemId() == 0x0102002c && mActionBar != null) {  // android.R.id.home
            return onNavigateUp();
        }
        return false;
    }

    @Override public void onWindowAttributesChanged(WindowManager.LayoutParams params) {}
    @Override public void onContentChanged() {}
    @Override public void onWindowFocusChanged(boolean hasFocus) {}
    @Override public void onAttachedToWindow() {}
    @Override public void onDetachedFromWindow() {}

    @Override
    public void onPanelClosed(int featureId, Menu menu) {
        if (featureId == Window.FEATURE_OPTIONS_PANEL) onOptionsMenuClosed(menu);
    }

    @Override public boolean onSearchRequested() { return false; }
    @Override public boolean onSearchRequested(SearchEvent searchEvent) { return onSearchRequested(); }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) { return null; }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type) { return null; }
    @Override public void onActionModeStarted(ActionMode mode) {}
    @Override public void onActionModeFinished(ActionMode mode) {}

    // ---------------------------------------------------------------- LayoutInflater.Factory2

    @Override
    public View onCreateView(String name, Context context, android.util.AttributeSet attrs) { return null; }

    /** Inflates nothing itself; AndroidX FragmentActivity overrides this to inflate <fragment> tags. */
    @Override
    public View onCreateView(View parent, String name, Context context, android.util.AttributeSet attrs) {
        if (!"fragment".equals(name)) return onCreateView(name, context, attrs);
        // A platform <fragment>: android:name (or class=) is the Fragment, android:id its id.
        String cls = null, tag = null;
        int id = 0;
        for (int i = 0; i < attrs.getAttributeCount(); i++) {
            String attr = attrs.getAttributeName(i);
            if ("name".equals(attr) || ("class".equals(attr) && cls == null)) cls = attrs.getAttributeValue(i);
            else if ("id".equals(attr)) id = attrs.getAttributeResourceValue(i, 0);
            else if ("tag".equals(attr)) tag = attrs.getAttributeValue(i);
        }
        if (cls == null) throw new android.view.InflateException("<fragment> without android:name");
        if (id == 0 && parent != null) id = parent.getId();
        Fragment f = Fragment.instantiate(this, cls, null);
        View v = f.createFromLayout(this, mFragments,
                parent instanceof android.view.ViewGroup ? (android.view.ViewGroup) parent : null, id, tag);
        if (v == null) throw new android.view.InflateException("Fragment " + cls + " did not create a view.");
        if (id != 0 && v.getId() == View.NO_ID) v.setId(id);
        mFragments.addFromLayout(f);
        return v;
    }

    // ---------------------------------------------------------------- KeyEvent.Callback

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        return keyCode == KeyEvent.KEYCODE_BACK;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            onBackPressed();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            openOptionsMenu();
            return true;
        }
        return false;
    }

    @Override public boolean onKeyLongPress(int keyCode, KeyEvent event) { return false; }
    @Override public boolean onKeyMultiple(int keyCode, int count, KeyEvent event) { return false; }
    public boolean onKeyShortcut(int keyCode, KeyEvent event) { return false; }

    // Lifecycle entry points for ActivityThread; framework fragments follow the Activity.
    private final FragmentManager mFragments = new FragmentManager(this);

    @Deprecated
    public FragmentManager getFragmentManager() { return mFragments; }

    public void registerActivityLifecycleCallbacks(Application.ActivityLifecycleCallbacks callback) {
        mApplication.registerActivityLifecycleCallbacks(callback);
    }

    public void unregisterActivityLifecycleCallbacks(Application.ActivityLifecycleCallbacks callback) {
        mApplication.unregisterActivityLifecycleCallbacks(callback);
    }

    final void performCreate(Bundle state) {
        mFragments.mState = Fragment.CREATED;
        onCreate(state);
        mFragments.dispatch(Fragment.ACTIVITY_CREATED);
        onPostCreate(state);
    }

    private LoaderManager.Impl mLoaderManager;

    public LoaderManager getLoaderManager() {
        if (mLoaderManager == null) mLoaderManager = new LoaderManager.Impl(mStarted);
        return mLoaderManager;
    }

    final void performStart() {
        mStarted = true;
        onStart();
        if (mLoaderManager != null) mLoaderManager.start();
        mFragments.dispatch(Fragment.STARTED);
    }

    final void performRestart() { onRestart(); }

    final void performResume() {
        onResume();
        mResumed = true;
        mFragments.dispatch(Fragment.RESUMED);
        onPostResume();
        // The platform action bar shows the options menu. Without one (AppCompat draws its own
        // bar) the menu is built only when asked for, so the app's own item references stay valid.
        if (mOptionsMenu == null && mDecor != null && mDecor.actionBar() != null) invalidateOptionsMenu();
    }

    /** Only a resumed activity pauses (finish() in onCreate goes straight to onDestroy, as on Android). */
    final void performPause() {
        if (!mResumed) return;
        mResumed = false;
        mFragments.dispatch(Fragment.STARTED);
        onPause();
    }

    /** Only a started activity stops. */
    final void performStop() {
        if (!mStarted) return;
        mStarted = false;
        mFragments.dispatch(Fragment.ACTIVITY_CREATED);
        if (mLoaderManager != null) mLoaderManager.stop();
        onStop();
    }

    final void performDestroy() {
        mDestroyed = true;
        if (mLoaderManager != null) mLoaderManager.destroyAll();
        mFragments.dispatch(Fragment.INITIALIZING);
        onDestroy();
    }
}
