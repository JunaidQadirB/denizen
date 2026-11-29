package android.app;

import android.content.Context;
import android.content.ContextWrapper;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewRootImpl;
import android.widget.FrameLayout;

/**
 * One screen of the app, in one macOS window. The lifecycle runs in Android's
 * order: onCreate, onStart, onResume; closing the window gives onPause,
 * onStop, onDestroy.
 */
public class Activity extends ContextWrapper {
    private Application mApplication;
    private CharSequence mTitle = "";
    private FrameLayout mDecor;
    private ViewRootImpl mRoot;
    private boolean mFinishing;
    private Handler mHandler;

    public Activity() {
        super(null);
    }

    final void attach(Context base, Application application, CharSequence title) {
        attachBaseContext(base);
        mApplication = application;
        mTitle = title;
        mDecor = new FrameLayout(this);
        mRoot = new ViewRootImpl(mDecor);
        mHandler = new Handler(Looper.getMainLooper());
    }

    final ViewRootImpl getViewRoot() { return mRoot; }

    public final Application getApplication() { return mApplication; }

    protected void onCreate(Bundle savedInstanceState) {}
    protected void onStart() {}
    protected void onResume() {}
    protected void onPause() {}
    protected void onStop() {}
    protected void onDestroy() {}

    public void setContentView(int layoutResID) {
        mDecor.removeAllViews();
        getLayoutInflater().inflate(layoutResID, mDecor, true);
    }

    public void setContentView(View view) {
        setContentView(view, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void setContentView(View view, ViewGroup.LayoutParams params) {
        mDecor.removeAllViews();
        mDecor.addView(view, params);
    }

    @SuppressWarnings("unchecked")
    public <T extends View> T findViewById(int id) {
        return (T) mDecor.findViewById(id);
    }

    public LayoutInflater getLayoutInflater() {
        return LayoutInflater.from(this);
    }

    public void setTitle(CharSequence title) {
        mTitle = title;
        mRoot.setTitle(title);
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

    public void finish() {
        mFinishing = true;
        mRoot.close();
    }

    public boolean isFinishing() { return mFinishing; }

    // Lifecycle entry points for ActivityThread.
    final void performCreate(Bundle state) { onCreate(state); }
    final void performStart() { onStart(); }
    final void performResume() { onResume(); }
    final void performPause() { onPause(); }
    final void performStop() { onStop(); }
    final void performDestroy() { onDestroy(); }
}
