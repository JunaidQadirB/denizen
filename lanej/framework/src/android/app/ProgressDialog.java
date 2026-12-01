package android.app;

import android.content.Context;
import android.content.res.Attrs;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.text.NumberFormat;

/**
 * An AlertDialog with a progress indicator: a spinner beside the message (STYLE_SPINNER), or the
 * message over a horizontal bar with "progress/max" and a percentage under it
 * (STYLE_HORIZONTAL), laid out as Android's progress_dialog and alert_dialog_progress layouts.
 */
@Deprecated
public class ProgressDialog extends AlertDialog {
    public static final int STYLE_SPINNER = 0;
    public static final int STYLE_HORIZONTAL = 1;

    private ProgressBar mProgress;
    private TextView mMessageView;
    private TextView mProgressNumber;
    private TextView mProgressPercent;
    private int mProgressStyle = STYLE_SPINNER;
    private String mProgressNumberFormat = "%1d/%2d";
    private NumberFormat mProgressPercentFormat = initPercentFormat();
    private int mMax;
    private int mProgressVal;
    private int mSecondaryProgressVal;
    private int mIncrementBy;
    private int mIncrementSecondaryBy;
    private Drawable mProgressDrawable;
    private Drawable mIndeterminateDrawable;
    private CharSequence mMessage;
    private boolean mIndeterminate;

    public ProgressDialog(Context context) {
        super(context);
    }

    public ProgressDialog(Context context, int theme) {
        super(context, theme);
    }

    private static NumberFormat initPercentFormat() {
        NumberFormat f = NumberFormat.getPercentInstance();
        f.setMaximumFractionDigits(0);
        return f;
    }

    public static ProgressDialog show(Context context, CharSequence title, CharSequence message) {
        return show(context, title, message, false);
    }

    public static ProgressDialog show(Context context, CharSequence title, CharSequence message, boolean indeterminate) {
        return show(context, title, message, indeterminate, false, null);
    }

    public static ProgressDialog show(Context context, CharSequence title, CharSequence message,
            boolean indeterminate, boolean cancelable) {
        return show(context, title, message, indeterminate, cancelable, null);
    }

    public static ProgressDialog show(Context context, CharSequence title, CharSequence message,
            boolean indeterminate, boolean cancelable, OnCancelListener cancelListener) {
        ProgressDialog dialog = new ProgressDialog(context);
        dialog.setTitle(title);
        dialog.setMessage(message);
        dialog.setIndeterminate(indeterminate);
        dialog.setCancelable(cancelable);
        dialog.setOnCancelListener(cancelListener);
        dialog.show();
        return dialog;
    }

    private int dp(int value) {
        return Math.round(value * getContext().getResources().getDisplayMetrics().density);
    }

    private int padding() {
        TypedValue v = new TypedValue();
        if (getContext().getTheme().resolveAttribute(Attrs.dialogPreferredPadding, v, true)
                && v.type == TypedValue.TYPE_DIMENSION) {
            return TypedValue.complexToDimensionPixelSize(v.data, getContext().getResources().getDisplayMetrics());
        }
        return dp(24);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Context c = getContext();
        int pad = padding();
        if (mProgressStyle == STYLE_HORIZONTAL) {
            LinearLayout body = new LinearLayout(c);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(pad, dp(12), pad, dp(12));
            mMessageView = new TextView(c);
            mMessageView.setId(0x0102000b);  // android.R.id.message
            body.addView(mMessageView, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            mProgress = new ProgressBar(c, null, Attrs.progressBarStyleHorizontal);
            mProgress.setId(0x0102000d);  // android.R.id.progress
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            barLp.topMargin = dp(12);
            barLp.bottomMargin = dp(1);
            body.addView(mProgress, barLp);
            LinearLayout numbers = new LinearLayout(c);
            mProgressPercent = new TextView(c);
            mProgressNumber = new TextView(c);
            mProgressNumber.setGravity(Gravity.END);
            numbers.addView(mProgressPercent, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            numbers.addView(mProgressNumber, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            body.addView(numbers, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            setView(body);
        } else {
            LinearLayout body = new LinearLayout(c);
            body.setOrientation(LinearLayout.HORIZONTAL);
            body.setGravity(Gravity.CENTER_VERTICAL);
            body.setPadding(pad, dp(18), pad, dp(18));
            mProgress = new ProgressBar(c);
            mProgress.setId(0x0102000d);  // android.R.id.progress
            mProgress.setMax(10000);
            LinearLayout.LayoutParams spinnerLp = new LinearLayout.LayoutParams(dp(48), dp(48));
            spinnerLp.rightMargin = dp(16);
            body.addView(mProgress, spinnerLp);
            mMessageView = new TextView(c);
            mMessageView.setId(0x0102000b);  // android.R.id.message
            body.addView(mMessageView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            setView(body);
        }
        int subhead = c.getResources().getIdentifier("TextAppearance.Material.Subhead", "style", "android");
        if (subhead != 0) mMessageView.setTextAppearance(subhead);
        if (mMax > 0) setMax(mMax);
        if (mProgressVal > 0) setProgress(mProgressVal);
        if (mSecondaryProgressVal > 0) setSecondaryProgress(mSecondaryProgressVal);
        if (mIncrementBy > 0) incrementProgressBy(mIncrementBy);
        if (mIncrementSecondaryBy > 0) incrementSecondaryProgressBy(mIncrementSecondaryBy);
        if (mProgressDrawable != null) setProgressDrawable(mProgressDrawable);
        if (mIndeterminateDrawable != null) setIndeterminateDrawable(mIndeterminateDrawable);
        if (mMessage != null) setMessage(mMessage);
        setIndeterminate(mIndeterminate);
        onProgressChanged();
        super.onCreate(savedInstanceState);
    }

    public void setProgress(int value) {
        if (mProgress != null) {
            mProgress.setProgress(value);
            onProgressChanged();
        } else {
            mProgressVal = value;
        }
    }

    public void setSecondaryProgress(int secondaryProgress) {
        if (mProgress != null) {
            mProgress.setSecondaryProgress(secondaryProgress);
            onProgressChanged();
        } else {
            mSecondaryProgressVal = secondaryProgress;
        }
    }

    public int getProgress() { return mProgress != null ? mProgress.getProgress() : mProgressVal; }
    public int getSecondaryProgress() { return mProgress != null ? mProgress.getSecondaryProgress() : mSecondaryProgressVal; }
    public int getMax() { return mProgress != null ? mProgress.getMax() : mMax; }

    public void setMax(int max) {
        if (mProgress != null) {
            mProgress.setMax(max);
            onProgressChanged();
        } else {
            mMax = max;
        }
    }

    public void incrementProgressBy(int diff) {
        if (mProgress != null) {
            mProgress.incrementProgressBy(diff);
            onProgressChanged();
        } else {
            mIncrementBy += diff;
        }
    }

    public void incrementSecondaryProgressBy(int diff) {
        if (mProgress != null) {
            mProgress.incrementSecondaryProgressBy(diff);
            onProgressChanged();
        } else {
            mIncrementSecondaryBy += diff;
        }
    }

    public void setProgressDrawable(Drawable d) {
        if (mProgress != null) mProgress.setProgressDrawable(d);
        else mProgressDrawable = d;
    }

    public void setIndeterminateDrawable(Drawable d) {
        if (mProgress != null) mProgress.setIndeterminateDrawable(d);
        else mIndeterminateDrawable = d;
    }

    public void setIndeterminate(boolean indeterminate) {
        if (mProgress != null) mProgress.setIndeterminate(indeterminate);
        else mIndeterminate = indeterminate;
    }

    public boolean isIndeterminate() { return mProgress != null ? mProgress.isIndeterminate() : mIndeterminate; }

    @Override
    public void setMessage(CharSequence message) {
        if (mMessageView != null) mMessageView.setText(message);
        else mMessage = message;
    }

    public void setProgressStyle(int style) { mProgressStyle = style; }

    public void setProgressNumberFormat(String format) {
        mProgressNumberFormat = format;
        onProgressChanged();
    }

    public void setProgressPercentFormat(NumberFormat format) {
        mProgressPercentFormat = format;
        onProgressChanged();
    }

    /** Updates the horizontal style's "progress/max" and percentage, as Android's view-update handler does. */
    private void onProgressChanged() {
        if (mProgressStyle != STYLE_HORIZONTAL || mProgress == null) return;
        int progress = mProgress.getProgress();
        int max = mProgress.getMax();
        if (mProgressNumberFormat != null) {
            mProgressNumber.setText(String.format(mProgressNumberFormat, progress, max));
        } else {
            mProgressNumber.setText("");
        }
        if (mProgressPercentFormat != null && max > 0) {
            double percent = (double) progress / (double) max;
            mProgressPercent.setText(mProgressPercentFormat.format(percent));
        } else {
            mProgressPercent.setText("");
        }
        boolean show = !mProgress.isIndeterminate();
        mProgressNumber.setVisibility(show ? View.VISIBLE : View.INVISIBLE);
        mProgressPercent.setVisibility(show ? View.VISIBLE : View.INVISIBLE);
    }
}
