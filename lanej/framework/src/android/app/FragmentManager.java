package android.app;

import java.util.ArrayList;
import java.util.List;

/**
 * An Activity's framework fragments. Transactions commit on the next main-loop
 * turn (or at once with executePendingTransactions); every fragment follows
 * the Activity's lifecycle state.
 */
@Deprecated
public class FragmentManager {
    final List<Fragment> mAdded = new ArrayList<>();
    final List<Runnable> mPending = new ArrayList<>();
    final Activity mActivity;
    int mState = Fragment.INITIALIZING;
    private final List<OnBackStackChangedListener> mBackStackListeners = new ArrayList<>();

    /** Told when the back stack changes. */
    public interface OnBackStackChangedListener {
        void onBackStackChanged();
    }

    FragmentManager(Activity activity) {
        mActivity = activity;
    }

    public FragmentTransaction beginTransaction() { return new FragmentTransaction(this); }

    public Fragment findFragmentByTag(String tag) {
        executePendingTransactions();
        for (Fragment f : mAdded) if (tag != null && tag.equals(f.mTag)) return f;
        return null;
    }

    public Fragment findFragmentById(int id) {
        executePendingTransactions();
        for (Fragment f : mAdded) if (f.mContainerId == id) return f;
        return null;
    }

    public List<Fragment> getFragments() { return new ArrayList<>(mAdded); }

    public boolean executePendingTransactions() {
        boolean any = !mPending.isEmpty();
        while (!mPending.isEmpty()) mPending.remove(0).run();
        return any;
    }

    public int getBackStackEntryCount() { return 0; }
    public boolean popBackStackImmediate() { return false; }
    public boolean popBackStackImmediate(String name, int flags) { return false; }
    public boolean popBackStackImmediate(int id, int flags) { return false; }
    public void popBackStack() {}
    public void popBackStack(String name, int flags) {}
    public void popBackStack(int id, int flags) {}
    public static final int POP_BACK_STACK_INCLUSIVE = 1;
    public boolean isDestroyed() { return mActivity.isDestroyed(); }
    public boolean isStateSaved() { return false; }
    public void addOnBackStackChangedListener(OnBackStackChangedListener l) { mBackStackListeners.add(l); }
    public void removeOnBackStackChangedListener(OnBackStackChangedListener l) { mBackStackListeners.remove(l); }

    void add(Fragment f, int containerId, String tag) {
        f.mActivity = mActivity;
        f.mFragmentManager = this;
        f.mContainerId = containerId;
        f.mTag = tag;
        mAdded.add(f);
        f.moveToState(mState, null);
    }

    /** A fragment inflated from a <fragment> tag, already created: it joins and follows the Activity. */
    void addFromLayout(Fragment f) {
        mAdded.add(f);
        f.moveToState(Math.max(mState, Fragment.CREATED), null);
    }

    void remove(Fragment f) {
        f.mRemoving = true;
        f.moveToState(Fragment.INITIALIZING, null);
        mAdded.remove(f);
        f.mActivity = null;
    }

    // ---- options and context menus: fragments add to the Activity's, in the order they were added

    boolean dispatchCreateOptionsMenu(android.view.Menu menu, android.view.MenuInflater inflater) {
        boolean show = false;
        for (Fragment f : new ArrayList<>(mAdded)) {
            if (f.showsMenu()) {
                f.onCreateOptionsMenu(menu, inflater);
                show = true;
            }
        }
        return show;
    }

    void dispatchPrepareOptionsMenu(android.view.Menu menu) {
        for (Fragment f : new ArrayList<>(mAdded)) if (f.showsMenu()) f.onPrepareOptionsMenu(menu);
    }

    boolean dispatchOptionsItemSelected(android.view.MenuItem item) {
        for (Fragment f : new ArrayList<>(mAdded)) {
            if (f.showsMenu() && f.onOptionsItemSelected(item)) return true;
        }
        return false;
    }

    boolean dispatchContextItemSelected(android.view.MenuItem item) {
        for (Fragment f : new ArrayList<>(mAdded)) {
            if (f.isAdded() && !f.isHidden() && f.onContextItemSelected(item)) return true;
        }
        return false;
    }

    /** Moves every fragment to the Activity's new state. */
    void dispatch(int state) {
        executePendingTransactions();
        mState = state;
        for (Fragment f : new ArrayList<>(mAdded)) f.moveToState(state, null);
    }
}
