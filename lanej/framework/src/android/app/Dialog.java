package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ActionMode;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;

/**
 * A floating window over the Activity: its own decor (the dialog theme's
 * windowBackground around the content), shown as a panel in the app's window,
 * centered, with the screen dimmed behind it. Back and a touch outside cancel
 * it when cancelable.
 */
public class Dialog implements DialogInterface, Window.Callback, KeyEvent.Callback {
    private static final int[] THEME_ATTRS = android.view.View.sorted(Attrs.windowBackground,
            Attrs.windowMinWidthMajor, Attrs.windowMinWidthMinor, Attrs.backgroundDimAmount,
            Attrs.windowCloseOnTouchOutside, Attrs.backgroundDimEnabled);

    private final Context mContext;
    private final Window mWindow;
    private final WindowManager mWindowManager;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private FrameLayout mDecor;
    private FrameLayout mContent;
    private boolean mCreated;
    private boolean mShowing;
    private boolean mCancelable = true;
    private boolean mCanceledOnTouchOutside;
    private OnCancelListener mOnCancel;
    private OnDismissListener mOnDismiss;
    private OnShowListener mOnShow;
    private OnKeyListener mOnKey;
    private Activity mOwnerActivity;
    private CharSequence mTitle;

    public Dialog(Context context) {
        this(context, 0);
    }

    public Dialog(Context context, int themeResId) {
        if (themeResId == 0) {
            android.util.TypedValue v = new android.util.TypedValue();
            if (context.getTheme().resolveAttribute(Attrs.dialogTheme, v, true)) themeResId = v.resourceId;
        }
        mContext = themeResId == 0 ? context : new ContextThemeWrapper(context, themeResId);
        mWindowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        mWindow = new Window(mContext, this::installDecor);
        mWindow.setCallback(this);
        mWindow.setWindowManager(mWindowManager, null, null);
        WindowManager.LayoutParams lp = mWindow.getAttributes();
        lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        lp.gravity = Gravity.CENTER;
        lp.type = WindowManager.LayoutParams.TYPE_APPLICATION;
        lp.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        if (context instanceof Activity) mOwnerActivity = (Activity) context;
    }

    protected Dialog(Context context, boolean cancelable, OnCancelListener cancelListener) {
        this(context);
        mCancelable = cancelable;
        mOnCancel = cancelListener;
    }

    private ViewGroup[] installDecor() {
        TypedArray a = mContext.getTheme().obtainStyledAttributes(THEME_ATTRS);
        Drawable bg = a.getDrawableAttr(Attrs.windowBackground);
        float minMinor = a.getFloatAttr(Attrs.windowMinWidthMinor, 0);
        android.util.TypedValue minValue = a.peekValue(a.indexOfAttr(Attrs.windowMinWidthMinor));
        mCanceledOnTouchOutside = a.getBooleanAttr(Attrs.windowCloseOnTouchOutside, true);
        mWindow.getAttributes().dimAmount = a.getFloatAttr(Attrs.backgroundDimAmount, 0.6f);
        a.recycle();
        mDecor = new FrameLayout(mContext) {
            @Override
            public boolean dispatchKeyEvent(KeyEvent event) {
                return Dialog.this.dispatchKeyEvent(event);
            }

            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                return Dialog.this.dispatchTouchEvent(ev);
            }

        };
        mDecor.setBackground(bg != null ? bg : new ColorDrawable(0xFFFAFAFA));
        int windowWidth = mContext.getResources().getDisplayMetrics().widthPixels;
        if (minValue != null && minValue.type == android.util.TypedValue.TYPE_FRACTION) {
            mDecor.setMinimumWidth((int) android.util.TypedValue.complexToFraction(minValue.data, windowWidth, windowWidth));
        } else if (minMinor > 0) {
            mDecor.setMinimumWidth((int) minMinor);
        }
        mContent = new FrameLayout(mContext);
        mContent.setId(Window.ID_ANDROID_CONTENT);
        mDecor.addView(mContent, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return new ViewGroup[] {mDecor, mContent};
    }

    public final Context getContext() { return mContext; }
    public Window getWindow() { return mWindow; }
    public LayoutInflater getLayoutInflater() { return mWindow.getLayoutInflater(); }
    public final void setOwnerActivity(Activity activity) { mOwnerActivity = activity; }
    public final Activity getOwnerActivity() { return mOwnerActivity; }
    public boolean isShowing() { return mShowing; }
    public View getCurrentFocus() { return mWindow.getCurrentFocus(); }
    public <T extends View> T findViewById(int id) { return mWindow.findViewById(id); }
    public final <T extends View> T requireViewById(int id) { return mWindow.requireViewById(id); }
    public void setContentView(int layoutResID) { mWindow.setContentView(layoutResID); }
    public void setContentView(View view) { mWindow.setContentView(view); }
    public void setContentView(View view, ViewGroup.LayoutParams params) { mWindow.setContentView(view, params); }
    public void addContentView(View view, ViewGroup.LayoutParams params) { mWindow.addContentView(view, params); }
    public void setTitle(CharSequence title) { mTitle = title; mWindow.setTitle(title); }
    public void setTitle(int titleId) { setTitle(mContext.getText(titleId)); }
    public void setCancelable(boolean flag) { mCancelable = flag; }

    public void setCanceledOnTouchOutside(boolean cancel) {
        if (cancel) mCancelable = true;
        mCanceledOnTouchOutside = cancel;
    }

    public void setOnCancelListener(OnCancelListener listener) { mOnCancel = listener; }
    public void setOnDismissListener(OnDismissListener listener) { mOnDismiss = listener; }
    public void setOnShowListener(OnShowListener listener) { mOnShow = listener; }
    public void setOnKeyListener(OnKeyListener onKeyListener) { mOnKey = onKeyListener; }
    public void setCancelMessage(android.os.Message msg) {}
    public void setDismissMessage(android.os.Message msg) {}
    public final boolean requestWindowFeature(int featureId) { return mWindow.requestFeature(featureId); }
    public void setFeatureDrawableResource(int featureId, int resId) {}
    public void takeKeyEvents(boolean get) {}
    public void setVolumeControlStream(int streamType) {}

    protected void onCreate(Bundle savedInstanceState) {}
    protected void onStart() {}
    protected void onStop() {}
    public Bundle onSaveInstanceState() { return new Bundle(); }
    public void onRestoreInstanceState(Bundle savedInstanceState) {}

    public void create() {
        if (!mCreated) {
            mCreated = true;
            onCreate(null);
        }
    }

    public void show() {
        if (mShowing) return;
        create();
        onStart();
        View decor = mWindow.getDecorView();
        mWindowManager.addView(decor, mWindow.getAttributes());
        mShowing = true;
        if (mOnShow != null) mOnShow.onShow(this);
    }

    public void hide() {
        if (mDecor != null) mDecor.setVisibility(View.GONE);
    }

    @Override
    public void dismiss() {
        if (Looper.myLooper() == Looper.getMainLooper()) dismissDialog();
        else mHandler.post(this::dismissDialog);
    }

    private void dismissDialog() {
        if (!mShowing) return;
        mWindowManager.removeView(mWindow.getDecorView());
        mShowing = false;
        onStop();
        if (mOnDismiss != null) mOnDismiss.onDismiss(this);
    }

    @Override
    public void cancel() {
        if (mOnCancel != null && mShowing) mOnCancel.onCancel(this);
        dismiss();
    }

    public void onBackPressed() {
        if (mCancelable) cancel();
    }

    public boolean onTouchEvent(MotionEvent event) {
        if (mCancelable && mCanceledOnTouchOutside && event.getActionMasked() == MotionEvent.ACTION_DOWN
                && isOutOfBounds(event)) {
            cancel();
            return true;
        }
        return false;
    }

    private boolean isOutOfBounds(MotionEvent event) {
        View decor = mWindow.getDecorView();
        return event.getX() < 0 || event.getY() < 0 || event.getX() > decor.getWidth() || event.getY() > decor.getHeight();
    }

    // ---------------------------------------------------------------- Window.Callback

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (mOnKey != null && mOnKey.onKey(this, event.getKeyCode(), event)) return true;
        if (mWindow.superDispatchKeyEvent(event)) return true;
        return event.dispatch(this);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        boolean inside = !isOutOfBounds(ev);
        if (inside && mDecor != null) {
            for (int i = mDecor.getChildCount() - 1; i >= 0; i--) {
                View child = mDecor.getChildAt(i);
                ev.offsetLocation(-child.getLeft(), -child.getTop());
                boolean handled = child.dispatchTouchEvent(ev);
                ev.offsetLocation(child.getLeft(), child.getTop());
                if (handled) return true;
            }
        }
        return onTouchEvent(ev);
    }

    @Override public boolean dispatchKeyShortcutEvent(KeyEvent event) { return false; }
    @Override public boolean dispatchTrackballEvent(MotionEvent ev) { return false; }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent ev) { return false; }
    @Override public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) { return false; }
    @Override public View onCreatePanelView(int featureId) { return null; }
    @Override public boolean onCreatePanelMenu(int featureId, Menu menu) { return false; }
    @Override public boolean onPreparePanel(int featureId, View view, Menu menu) { return true; }
    @Override public boolean onMenuOpened(int featureId, Menu menu) { return true; }
    @Override public boolean onMenuItemSelected(int featureId, MenuItem item) { return false; }
    @Override public void onWindowAttributesChanged(WindowManager.LayoutParams params) {}
    @Override public void onContentChanged() {}
    @Override public void onWindowFocusChanged(boolean hasFocus) {}
    @Override public void onAttachedToWindow() {}
    @Override public void onDetachedFromWindow() {}
    @Override public void onPanelClosed(int featureId, Menu menu) {}
    @Override public boolean onSearchRequested() { return false; }
    @Override public boolean onSearchRequested(SearchEvent searchEvent) { return false; }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) { return null; }
    @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type) { return null; }
    @Override public void onActionModeStarted(ActionMode mode) {}
    @Override public void onActionModeFinished(ActionMode mode) {}

    // ---------------------------------------------------------------- KeyEvent.Callback

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        return keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            onBackPressed();
            return true;
        }
        return false;
    }

    @Override public boolean onKeyLongPress(int keyCode, KeyEvent event) { return false; }
    @Override public boolean onKeyMultiple(int keyCode, int count, KeyEvent event) { return false; }
}
