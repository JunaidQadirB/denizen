package android.widget;

import android.app.ActivityThread;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewRootImpl;

/**
 * A short message drawn over the app's window for 2 s (LENGTH_SHORT) or
 * 3.5 s (LENGTH_LONG), as a dark pill near the bottom like Android's text
 * toasts. One toast shows at a time; a new one replaces the old.
 */
public class Toast {
    public static final int LENGTH_SHORT = 0;
    public static final int LENGTH_LONG = 1;

    private final Context mContext;
    private View mView;
    private int mDuration;
    private int mGravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
    private int mXOffset;
    private int mYOffset;

    public Toast(Context context) {
        mContext = context;
        mYOffset = Math.round(64 * context.getResources().getDisplayMetrics().density);
    }

    public static Toast makeText(Context context, CharSequence text, int duration) {
        Toast t = new Toast(context);
        t.mView = textView(context, text);
        t.mDuration = duration;
        return t;
    }

    public static Toast makeText(Context context, int resId, int duration) {
        return makeText(context, context.getResources().getText(resId), duration);
    }

    private static TextView textView(Context context, CharSequence text) {
        Resources res = context.getResources();
        float dp = res.getDisplayMetrics().density;
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(14);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE6323232);
        bg.setCornerRadius(20 * dp);
        tv.setBackground(bg);
        tv.setPadding(Math.round(16 * dp), Math.round(10 * dp), Math.round(16 * dp), Math.round(10 * dp));
        return tv;
    }

    public void show() {
        if (mView == null) {
            throw new RuntimeException("setView must have been called");
        }
        ViewRootImpl root = ActivityThread.currentViewRoot();
        if (root != null) {
            root.showToast(this, mView, mGravity, mXOffset, mYOffset,
                    mDuration == LENGTH_LONG ? 3500 : 2000);
        }
    }

    public void cancel() {
        ViewRootImpl root = ActivityThread.currentViewRoot();
        if (root != null) root.cancelToast(this);
    }

    public void setText(CharSequence s) {
        if (mView instanceof TextView) {
            ((TextView) mView).setText(s);
        } else {
            mView = textView(mContext, s);
        }
    }

    public void setText(int resId) {
        setText(mContext.getResources().getText(resId));
    }

    public void setView(View view) { mView = view; }
    public View getView() { return mView; }
    public void setDuration(int duration) { mDuration = duration; }
    public int getDuration() { return mDuration; }

    public void setGravity(int gravity, int xOffset, int yOffset) {
        mGravity = gravity;
        mXOffset = xOffset;
        mYOffset = yOffset;
    }

    public int getGravity() { return mGravity; }
    public int getXOffset() { return mXOffset; }
    public int getYOffset() { return mYOffset; }
}
