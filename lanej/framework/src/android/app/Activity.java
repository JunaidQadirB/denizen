package android.app;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewRootImpl;
import android.view.Window;

/**
 * One screen of the app. All Activities share the app's one macOS window:
 * the top of the stack shows its decor there. The lifecycle runs in Android's
 * order (ActivityThread drives it): onCreate, onStart, onResume; another
 * Activity on top gives onPause, onStop; coming back gives onRestart, onStart,
 * onResume; finish() (or Back, or closing the window) gives onPause, onStop,
 * onDestroy.
 */
public class Activity extends ContextThemeWrapper implements KeyEvent.Callback {
    public static final int RESULT_CANCELED = 0;
    public static final int RESULT_OK = -1;
    public static final int RESULT_FIRST_USER = 1;

    private Application mApplication;
    private ActivityThread mThread;
    private Intent mIntent;
    private CharSequence mTitle = "";
    private DecorView mDecor;
    private Window mWindow;
    private ActionBar mActionBar;
    private boolean mNoTitle;
    private boolean mFinishing;
    private boolean mDestroyed;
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
        mTitle = title;
        setTheme(theme);
        mHandler = new Handler(Looper.getMainLooper());
    }

    /** The decor is made on first use, after onCreate had its chance to call setTheme. */
    final DecorView getDecor() {
        if (mDecor == null) {
            mDecor = new DecorView(this, mNoTitle);
            mDecor.setTitle(mTitle);
            mWindow = new Window(mDecor);
            if (mDecor.actionBar() != null) {
                mActionBar = new ActionBar(mDecor.actionBar());
            }
        }
        return mDecor;
    }

    public final Application getApplication() { return mApplication; }
    public Intent getIntent() { return mIntent; }
    public void setIntent(Intent newIntent) { mIntent = newIntent; }

    public Window getWindow() {
        getDecor();
        return mWindow;
    }

    public ActionBar getActionBar() {
        getDecor();
        return mActionBar;
    }

    public final boolean requestWindowFeature(int featureId) {
        if (featureId == Window.FEATURE_NO_TITLE) {
            if (mDecor != null) {
                throw new android.util.AndroidRuntimeException(
                        "requestFeature() must be called before adding content");
            }
            mNoTitle = true;
        }
        return true;
    }

    protected void onCreate(Bundle savedInstanceState) {}
    protected void onPostCreate(Bundle savedInstanceState) {}
    protected void onStart() {}
    protected void onRestart() {}
    protected void onResume() {}
    protected void onPostResume() {}
    protected void onPause() {}
    protected void onStop() {}
    protected void onDestroy() {}
    protected void onSaveInstanceState(Bundle outState) {}
    protected void onRestoreInstanceState(Bundle savedInstanceState) {}
    protected void onNewIntent(Intent intent) {}
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {}
    public void onWindowFocusChanged(boolean hasFocus) {}
    public void onUserInteraction() {}
    public void onContentChanged() {}

    public void setContentView(int layoutResID) {
        ViewGroup content = getDecor().content();
        content.removeAllViews();
        getLayoutInflater().inflate(layoutResID, content, true);
        onContentChanged();
    }

    public void setContentView(View view) {
        setContentView(view, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void setContentView(View view, ViewGroup.LayoutParams params) {
        ViewGroup content = getDecor().content();
        content.removeAllViews();
        content.addView(view, params);
        onContentChanged();
    }

    public void addContentView(View view, ViewGroup.LayoutParams params) {
        getDecor().content().addView(view, params);
    }

    public <T extends View> T findViewById(int id) {
        return getDecor().findViewById(id);
    }

    public LayoutInflater getLayoutInflater() {
        return LayoutInflater.from(this);
    }

    public void setTitle(CharSequence title) {
        mTitle = title;
        if (mDecor != null) mDecor.setTitle(title);
        if (mThread != null) mThread.titleChanged(this);
    }

    public void setTitle(int titleId) {
        setTitle(getText(titleId));
    }

    public final CharSequence getTitle() { return mTitle; }

    public final void runOnUiThread(Runnable action) {
        if (Looper.getMainLooper().isCurrentThread()) {
            action.run();
        } else {
            mHandler.post(action);
        }
    }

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

    public final void setResult(int resultCode) {
        setResult(resultCode, null);
    }

    public final void setResult(int resultCode, Intent data) {
        mResultCode = resultCode;
        mResultData = data;
    }

    public void finish() {
        if (mFinishing) return;
        mFinishing = true;
        mThread.finishActivity(this);
    }

    public boolean isFinishing() { return mFinishing; }
    public boolean isDestroyed() { return mDestroyed; }
    public boolean isTaskRoot() { return mThread.isRoot(this); }
    public boolean moveTaskToBack(boolean nonRoot) { return false; }

    public void onBackPressed() {
        finish();
    }

    public void invalidateOptionsMenu() {}
    public void overridePendingTransition(int enterAnim, int exitAnim) {}

    // ---------------------------------------------------------------- keys

    /** The focused view first, then this Activity's onKeyDown/onKeyUp (Back finishes it). */
    public boolean dispatchKeyEvent(KeyEvent event) {
        onUserInteraction();
        ViewRootImpl root = mThread.viewRoot();
        View focused = root == null ? null : root.getFocusedView();
        if (focused != null && focused.dispatchKeyEvent(event)) {
            return true;
        }
        return event.dispatch(this);
    }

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
        return false;
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) { return false; }

    @Override
    public boolean onKeyMultiple(int keyCode, int count, KeyEvent event) { return false; }

    // Lifecycle entry points for ActivityThread.
    final void performCreate(Bundle state) {
        onCreate(state);
        onPostCreate(state);
    }

    final void performStart() { onStart(); }
    final void performRestart() { onRestart(); }

    final void performResume() {
        onResume();
        onPostResume();
    }

    final void performPause() { onPause(); }
    final void performStop() { onStop(); }

    final void performDestroy() {
        mDestroyed = true;
        onDestroy();
    }
}
