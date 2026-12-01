package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;

/**
 * A fragment that shows a Dialog, as Android's platform DialogFragment: show() adds it with a
 * tag and no container, onCreateDialog makes the dialog (a plain Dialog unless overridden), the
 * fragment's own view (onCreateView), if any, becomes the dialog's content, and the dialog shows
 * while the fragment is started. Dismissing the dialog removes the fragment, and removing the
 * fragment dismisses the dialog. Added to a container instead, it is an ordinary fragment.
 */
@Deprecated
public class DialogFragment extends Fragment implements DialogInterface.OnCancelListener,
        DialogInterface.OnDismissListener {
    public static final int STYLE_NORMAL = 0;
    public static final int STYLE_NO_TITLE = 1;
    public static final int STYLE_NO_FRAME = 2;
    public static final int STYLE_NO_INPUT = 3;

    private int mStyle = STYLE_NORMAL;
    private int mTheme = 0;
    private boolean mCancelable = true;
    private boolean mShowsDialog = true;
    private Dialog mDialog;
    private boolean mViewDestroyed;
    private boolean mDismissed;
    private boolean mShownByMe;

    public DialogFragment() {}

    /**
     * STYLE_NO_TITLE (and NO_FRAME, NO_INPUT) drop the title; a non-zero theme styles the
     * dialog. Android gives NO_FRAME and NO_INPUT its frameless Theme.Panel; here they keep the
     * dialog theme.
     */
    public void setStyle(int style, int theme) {
        mStyle = style;
        if (theme != 0) {
            mTheme = theme;
        }
    }

    /** Adds this fragment to manager under tag and commits; the dialog shows once it starts. */
    public void show(FragmentManager manager, String tag) {
        mDismissed = false;
        mShownByMe = true;
        FragmentTransaction ft = manager.beginTransaction();
        ft.add(this, tag);
        ft.commit();
    }

    public int show(FragmentTransaction transaction, String tag) {
        mDismissed = false;
        mShownByMe = true;
        transaction.add(this, tag);
        mViewDestroyed = false;
        return transaction.commit();
    }

    public void showNow(FragmentManager manager, String tag) {
        mDismissed = false;
        mShownByMe = true;
        FragmentTransaction ft = manager.beginTransaction();
        ft.add(this, tag);
        ft.commitNow();
    }

    public void dismiss() { dismissInternal(false); }
    public void dismissAllowingStateLoss() { dismissInternal(true); }

    private void dismissInternal(boolean allowStateLoss) {
        if (mDismissed) return;
        mDismissed = true;
        mShownByMe = false;
        if (mDialog != null) mDialog.dismiss();
        mViewDestroyed = true;
        FragmentManager fm = getFragmentManager();
        if (fm != null && isAdded()) {
            FragmentTransaction ft = fm.beginTransaction();
            ft.remove(this);
            if (allowStateLoss) {
                ft.commitAllowingStateLoss();
            } else {
                ft.commit();
            }
        }
    }

    public Dialog getDialog() { return mDialog; }
    public int getTheme() { return mTheme; }
    public boolean isCancelable() { return mCancelable; }
    public boolean getShowsDialog() { return mShowsDialog; }
    public void setShowsDialog(boolean showsDialog) { mShowsDialog = showsDialog; }

    public void setCancelable(boolean cancelable) {
        mCancelable = cancelable;
        if (mDialog != null) mDialog.setCancelable(cancelable);
    }

    /** The dialog to show; a plain Dialog themed by getTheme() unless overridden (AlertDialog, usually). */
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        return new Dialog(getActivity(), getTheme());
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        if (!mShownByMe) mDismissed = false;  // added by a transaction rather than show()
    }

    @Override
    public void onDetach() {
        super.onDetach();
        if (!mShownByMe && !mDismissed) mDismissed = true;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mShowsDialog = getId() == 0;  // as Android: in a container it is a plain fragment
    }

    /**
     * The fragment's view goes into the dialog, not a container. Fragment does not ask a
     * fragment without a container for its view, so the dialog is made and the view asked for
     * here, when the Activity is created, before the dialog shows in onStart.
     */
    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        if (!mShowsDialog) return;
        if (mDialog == null) {
            mDialog = onCreateDialog(savedInstanceState);
            if (mDialog == null) return;
            setupDialog(mDialog, mStyle);
        }
        if (mView == null) {
            View view = onCreateView(LayoutInflater.from(mDialog.getContext()), null, savedInstanceState);
            if (view != null) {
                mView = view;
                onViewCreated(view, savedInstanceState);
            }
        }
        View view = getView();
        if (view != null) {
            if (view.getParent() != null) {
                throw new IllegalStateException("DialogFragment can not be attached to a container view");
            }
            mDialog.setContentView(view);
        }
        Activity activity = getActivity();
        if (activity != null) mDialog.setOwnerActivity(activity);
        mDialog.setCancelable(mCancelable);
        mDialog.setOnCancelListener(this);
        mDialog.setOnDismissListener(this);
    }

    /** @hide Applies the style to a new dialog: no title for every style but STYLE_NORMAL. */
    public void setupDialog(Dialog dialog, int style) {
        switch (style) {
            case STYLE_NO_INPUT:
            case STYLE_NO_FRAME:
            case STYLE_NO_TITLE:
                dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
                break;
            default:
                break;
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        if (mDialog != null) {
            mViewDestroyed = false;
            mDialog.show();
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        if (mDialog != null) mDialog.hide();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        dismissDialogForTeardown();
    }

    /** A fragment with no view of its own gets no onDestroyView: its dialog goes here instead. */
    @Override
    public void onDestroy() {
        super.onDestroy();
        dismissDialogForTeardown();
    }

    private void dismissDialogForTeardown() {
        if (mDialog != null) {
            mViewDestroyed = true;  // the dialog's dismissal must not remove the fragment again
            mDialog.dismiss();
            mDialog = null;
        }
    }

    @Override
    public void onCancel(DialogInterface dialog) {}

    @Override
    public void onDismiss(DialogInterface dialog) {
        if (!mViewDestroyed) {
            dismissInternal(true);
        }
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mStyle != STYLE_NORMAL) outState.putInt("android:style", mStyle);
        if (mTheme != 0) outState.putInt("android:theme", mTheme);
        if (!mCancelable) outState.putBoolean("android:cancelable", mCancelable);
        if (!mShowsDialog) outState.putBoolean("android:showsDialog", mShowsDialog);
    }

    @Override
    public LayoutInflater onGetLayoutInflater(Bundle savedInstanceState) {
        if (!mShowsDialog || mDialog == null) return super.onGetLayoutInflater(savedInstanceState);
        return LayoutInflater.from(mDialog.getContext());
    }
}
