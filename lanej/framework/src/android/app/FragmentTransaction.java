package android.app;

import java.util.ArrayList;
import java.util.List;

/** A batch of fragment additions and removals. */
@Deprecated
public class FragmentTransaction {
    private final FragmentManager mManager;
    private final List<Runnable> mOps = new ArrayList<>();
    private boolean mCommitted;

    FragmentTransaction(FragmentManager manager) {
        mManager = manager;
    }

    public FragmentTransaction add(Fragment fragment, String tag) { return add(0, fragment, tag); }
    public FragmentTransaction add(int containerViewId, Fragment fragment) { return add(containerViewId, fragment, null); }

    public FragmentTransaction add(int containerViewId, Fragment fragment, String tag) {
        mOps.add(() -> mManager.add(fragment, containerViewId, tag));
        return this;
    }

    public FragmentTransaction replace(int containerViewId, Fragment fragment) { return replace(containerViewId, fragment, null); }

    public FragmentTransaction replace(int containerViewId, Fragment fragment, String tag) {
        mOps.add(() -> {
            for (Fragment f : new ArrayList<>(mManager.mAdded)) if (f.mContainerId == containerViewId) mManager.remove(f);
            mManager.add(fragment, containerViewId, tag);
        });
        return this;
    }

    public FragmentTransaction remove(Fragment fragment) {
        mOps.add(() -> mManager.remove(fragment));
        return this;
    }

    public FragmentTransaction hide(Fragment fragment) {
        mOps.add(() -> {
            fragment.mHidden = true;
            if (fragment.mView != null) fragment.mView.setVisibility(android.view.View.GONE);
            fragment.onHiddenChanged(true);
        });
        return this;
    }

    public FragmentTransaction show(Fragment fragment) {
        mOps.add(() -> {
            fragment.mHidden = false;
            if (fragment.mView != null) fragment.mView.setVisibility(android.view.View.VISIBLE);
            fragment.onHiddenChanged(false);
        });
        return this;
    }

    /** Takes the fragment's view down, keeping its container and tag for attach. */
    public FragmentTransaction detach(Fragment fragment) {
        mOps.add(() -> {
            if (mManager.mAdded.contains(fragment)) {
                int container = fragment.mContainerId;
                String tag = fragment.mTag;
                mManager.remove(fragment);
                fragment.mContainerId = container;
                fragment.mTag = tag;
                fragment.mDetached = true;
            }
        });
        return this;
    }

    /** Brings a detached fragment back into its container. */
    public FragmentTransaction attach(Fragment fragment) {
        mOps.add(() -> {
            if (fragment.mDetached && !mManager.mAdded.contains(fragment)) {
                fragment.mDetached = false;
                fragment.mRemoving = false;
                mManager.add(fragment, fragment.mContainerId, fragment.mTag);
            }
        });
        return this;
    }
    public FragmentTransaction addToBackStack(String name) { return this; }
    public FragmentTransaction setTransition(int transit) { return this; }
    public FragmentTransaction setCustomAnimations(int enter, int exit) { return this; }
    public FragmentTransaction setReorderingAllowed(boolean reorderingAllowed) { return this; }
    public boolean isEmpty() { return mOps.isEmpty(); }

    public int commit() {
        if (mCommitted) throw new IllegalStateException("commit already called");
        mCommitted = true;
        final List<Runnable> ops = new ArrayList<>(mOps);
        Runnable all = () -> { for (Runnable r : ops) r.run(); };
        mManager.mPending.add(all);
        new android.os.Handler(android.os.Looper.getMainLooper()).post(mManager::executePendingTransactions);
        return 0;
    }

    public int commitAllowingStateLoss() { return commit(); }

    public void commitNow() {
        commit();
        mManager.executePendingTransactions();
    }

    public void commitNowAllowingStateLoss() { commitNow(); }
}
