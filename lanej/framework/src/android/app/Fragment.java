package android.app;

import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

/**
 * The framework's (deprecated) Fragment: a piece of an Activity with the
 * Activity's lifecycle. Headless fragments (AndroidX's ReportFragment) and
 * fragments added into a container view both work.
 */
@Deprecated
public class Fragment implements View.OnCreateContextMenuListener {
    static final int INITIALIZING = 0;
    static final int CREATED = 1;
    static final int ACTIVITY_CREATED = 2;
    static final int STARTED = 3;
    static final int RESUMED = 4;

    int mState = INITIALIZING;
    Activity mActivity;
    FragmentManager mFragmentManager;
    String mTag;
    int mContainerId;
    View mView;
    boolean mRemoving;
    boolean mHidden;
    private Bundle mArguments;
    private boolean mCalled;

    public Fragment() {}

    public static Fragment instantiate(Context context, String fname, Bundle args) {
        try {
            Fragment f = (Fragment) context.getClassLoader().loadClass(fname).newInstance();
            if (args != null) f.setArguments(args);
            return f;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Unable to instantiate fragment " + fname, e);
        }
    }

    public final Activity getActivity() { return mActivity; }
    public Context getContext() { return mActivity; }
    public final Resources getResources() { return mActivity.getResources(); }
    public final String getString(int resId) { return mActivity.getString(resId); }
    public final String getString(int resId, Object... formatArgs) { return mActivity.getString(resId, formatArgs); }
    public final CharSequence getText(int resId) { return mActivity.getText(resId); }
    public final FragmentManager getFragmentManager() { return mFragmentManager; }
    public final String getTag() { return mTag; }
    public final int getId() { return mContainerId; }
    public View getView() { return mView; }
    public final boolean isAdded() { return mActivity != null && !mRemoving; }
    public final boolean isRemoving() { return mRemoving; }
    public final boolean isResumed() { return mState >= RESUMED; }
    public final boolean isVisible() { return isAdded() && !mHidden && mView != null && mView.getVisibility() == View.VISIBLE; }
    public final boolean isHidden() { return mHidden; }
    public final boolean isDetached() { return mActivity == null; }
    public final boolean isInLayout() { return mFromLayout; }
    public void setArguments(Bundle args) { mArguments = args; }
    public final Bundle getArguments() { return mArguments; }
    public void setRetainInstance(boolean retain) {}
    private LoaderManager.Impl mLoaderManager;

    public LoaderManager getLoaderManager() {
        if (mLoaderManager == null) mLoaderManager = new LoaderManager.Impl(mState >= STARTED);
        return mLoaderManager;
    }

    boolean mHasMenu;
    boolean mMenuVisible = true;

    public void setHasOptionsMenu(boolean hasMenu) {
        if (mHasMenu != hasMenu) {
            mHasMenu = hasMenu;
            if (mActivity != null && !mHidden) mActivity.invalidateOptionsMenu();
        }
    }

    public void setMenuVisibility(boolean menuVisible) {
        if (mMenuVisible != menuVisible) {
            mMenuVisible = menuVisible;
            if (mHasMenu && mActivity != null && !mHidden) mActivity.invalidateOptionsMenu();
        }
    }

    boolean showsMenu() { return mHasMenu && mMenuVisible && !mHidden && isAdded(); }

    public void onCreateOptionsMenu(android.view.Menu menu, android.view.MenuInflater inflater) {}
    public void onPrepareOptionsMenu(android.view.Menu menu) {}
    public boolean onOptionsItemSelected(android.view.MenuItem item) { return false; }
    public void onOptionsMenuClosed(android.view.Menu menu) {}
    public void onDestroyOptionsMenu() {}
    public boolean onContextItemSelected(android.view.MenuItem item) { return false; }

    public void onCreateContextMenu(android.view.ContextMenu menu, View v, android.view.ContextMenu.ContextMenuInfo menuInfo) {
        if (mActivity != null) mActivity.onCreateContextMenu(menu, v, menuInfo);
    }

    public void registerForContextMenu(View view) {
        view.setOnCreateContextMenuListener((menu, v, info) -> onCreateContextMenu(menu, v, info));
    }

    public void unregisterForContextMenu(View view) { view.setOnCreateContextMenuListener(null); }
    public void setUserVisibleHint(boolean isVisibleToUser) {}
    public void startActivity(Intent intent) { mActivity.startActivity(intent); }
    public void startActivityForResult(Intent intent, int requestCode) { mActivity.startActivityForResult(intent, requestCode); }
    public void onActivityResult(int requestCode, int resultCode, Intent data) {}
    public LayoutInflater onGetLayoutInflater(Bundle savedInstanceState) { return mActivity.getLayoutInflater(); }

    public void onAttach(Context context) { mCalled = true; onAttach(mActivity); }
    @Deprecated public void onAttach(Activity activity) { mCalled = true; }
    public void onCreate(Bundle savedInstanceState) { mCalled = true; }
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) { return null; }
    public void onViewCreated(View view, Bundle savedInstanceState) {}
    public void onActivityCreated(Bundle savedInstanceState) { mCalled = true; }
    public void onViewStateRestored(Bundle savedInstanceState) { mCalled = true; }
    public void onStart() { mCalled = true; }
    public void onResume() { mCalled = true; }
    public void onSaveInstanceState(Bundle outState) {}
    public void onPause() { mCalled = true; }
    public void onStop() { mCalled = true; }
    public void onDestroyView() { mCalled = true; }
    public void onDestroy() { mCalled = true; }
    public void onDetach() { mCalled = true; }
    public void onHiddenChanged(boolean hidden) {}
    public void onLowMemory() {}
    public void onTrimMemory(int level) {}
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {}

    boolean mFromLayout;
    boolean mDetached;

    /**
     * A <fragment> tag being inflated: attach and create the fragment, and return its view for
     * the inflater to place (the parent adds it, not the fragment).
     */
    View createFromLayout(Activity activity, FragmentManager fm, ViewGroup parent, int id, String tag) {
        mActivity = activity;
        mFragmentManager = fm;
        mContainerId = id;
        mTag = tag;
        mFromLayout = true;
        onAttach((Context) mActivity);
        onCreate(null);
        mView = onCreateView(onGetLayoutInflater(null), parent, null);
        if (mView != null) {
            if (mHidden) mView.setVisibility(View.GONE);
            onViewCreated(mView, null);
        }
        mState = CREATED;
        return mView;
    }

    /** Moves this fragment up or down to the target state, calling each callback on the way. */
    void moveToState(int target, ViewGroup container) {
        while (mState < target) {
            switch (mState) {
                case INITIALIZING:
                    onAttach((Context) mActivity);
                    onCreate(null);
                    if (container != null || mContainerId != 0) {
                        ViewGroup parent = container != null ? container : mActivity.findViewById(mContainerId);
                        mView = onCreateView(onGetLayoutInflater(null), parent, null);
                        if (mView != null) {
                            if (parent != null) parent.addView(mView);
                            if (mHidden) mView.setVisibility(View.GONE);
                            onViewCreated(mView, null);
                        }
                    }
                    mState = CREATED;
                    break;
                case CREATED:
                    onActivityCreated(null);
                    onViewStateRestored(null);
                    mState = ACTIVITY_CREATED;
                    break;
                case ACTIVITY_CREATED:
                    onStart();
                    mState = STARTED;
                    if (mLoaderManager != null) mLoaderManager.start();
                    break;
                default:
                    onResume();
                    mState = RESUMED;
                    break;
            }
        }
        while (mState > target) {
            switch (mState) {
                case RESUMED:
                    onPause();
                    mState = STARTED;
                    break;
                case STARTED:
                    if (mLoaderManager != null) mLoaderManager.stop();
                    onStop();
                    mState = ACTIVITY_CREATED;
                    break;
                case ACTIVITY_CREATED:
                    if (mView != null) {
                        onDestroyView();
                        if (mView.getParent() instanceof ViewGroup) ((ViewGroup) mView.getParent()).removeView(mView);
                        mView = null;
                    }
                    mState = CREATED;
                    break;
                default:
                    if (mLoaderManager != null) mLoaderManager.destroyAll();
                    onDestroy();
                    onDetach();
                    mState = INITIALIZING;
                    break;
            }
        }
    }
}
