package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import java.util.Arrays;

/** A TextView with a check mark drawable at its end (list rows in choice mode). */
public class CheckedTextView extends TextView implements Checkable {
    private static final int[] CHECKED_STATE_SET = {Attrs.state_checked};
    private static final int[] ATTRS = AbsListView.sortedAttrs(Attrs.checked, Attrs.checkMark, Attrs.checkMarkTint);

    private boolean mChecked;
    private Drawable mCheckMark;
    private ColorStateList mCheckMarkTint;

    public CheckedTextView(Context context) {
        this(context, null);
    }

    public CheckedTextView(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.checkedTextViewStyle);
    }

    public CheckedTextView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public CheckedTextView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        Drawable d = a.getDrawable(at(Attrs.checkMark));
        ColorStateList tint = a.getColorStateList(at(Attrs.checkMarkTint));
        if (tint != null) mCheckMarkTint = tint;
        if (d != null) setCheckMarkDrawable(d);
        setChecked(a.getBoolean(at(Attrs.checked), false));
        a.recycle();
    }

    private static int at(int attr) {
        return Arrays.binarySearch(ATTRS, attr);
    }

    @Override public void toggle() { setChecked(!mChecked); }
    @Override public boolean isChecked() { return mChecked; }

    @Override
    public void setChecked(boolean checked) {
        if (mChecked != checked) {
            mChecked = checked;
            refreshDrawableState();
        }
    }

    public void setCheckMarkDrawable(int resId) {
        setCheckMarkDrawable(resId == 0 ? null : getContext().getDrawable(resId));
    }

    public void setCheckMarkDrawable(Drawable d) {
        if (mCheckMark != null) mCheckMark.setCallback(null);
        mCheckMark = d;
        if (d != null) {
            d.setCallback(this);
            if (mCheckMarkTint != null) d.setTintList(mCheckMarkTint);
            if (d.isStateful()) d.setState(getDrawableState());
            setMinimumHeight(d.getIntrinsicHeight());
        }
        requestLayout();
        invalidate();
    }

    public Drawable getCheckMarkDrawable() { return mCheckMark; }

    public void setCheckMarkTintList(ColorStateList tint) {
        mCheckMarkTint = tint;
        if (mCheckMark != null) mCheckMark.setTintList(tint);
    }

    public ColorStateList getCheckMarkTintList() { return mCheckMarkTint; }
    public void setCheckMarkTintMode(PorterDuff.Mode tintMode) {}

    @Override
    int extraRightPadding() {
        return mCheckMark == null ? 0 : Math.max(0, mCheckMark.getIntrinsicWidth());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Drawable d = mCheckMark;
        if (d == null) return;
        int w = Math.max(0, d.getIntrinsicWidth());
        int h = Math.max(0, d.getIntrinsicHeight());
        int top;
        switch (getGravity() & Gravity.VERTICAL_GRAVITY_MASK) {
            case Gravity.BOTTOM: top = getHeight() - h; break;
            case Gravity.CENTER_VERTICAL: top = (getHeight() - h) / 2; break;
            default: top = 0; break;
        }
        int right = getWidth() - getPaddingRight();
        d.setBounds(right - w, top, right, top + h);
        d.draw(canvas);
    }

    @Override
    protected int[] onCreateDrawableState(int extraSpace) {
        int[] state = super.onCreateDrawableState(extraSpace + 1);
        if (mChecked) mergeDrawableStates(state, CHECKED_STATE_SET);
        return state;
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (mCheckMark != null && mCheckMark.isStateful() && mCheckMark.setState(getDrawableState())) invalidate();
    }

    @Override
    protected boolean verifyDrawable(Drawable who) {
        return who == mCheckMark || super.verifyDrawable(who);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return CheckedTextView.class.getName();
    }
}
