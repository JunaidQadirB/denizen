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

/**
 * A Button with a checked state and a button drawable (the check box or radio
 * circle) drawn at its start, centered vertically; the text starts after it.
 */
public abstract class CompoundButton extends Button implements Checkable {
    private static final int[] CHECKED_STATE_SET = {Attrs.state_checked};
    private static final int[] ATTRS = sorted(Attrs.checked, Attrs.button, Attrs.buttonTint);

    /** Told when the checked state changes. */
    public interface OnCheckedChangeListener {
        void onCheckedChanged(CompoundButton buttonView, boolean isChecked);
    }

    private boolean mChecked;
    private boolean mBroadcasting;
    private Drawable mButtonDrawable;
    private ColorStateList mButtonTint;
    private PorterDuff.Mode mButtonTintMode;
    private OnCheckedChangeListener mOnCheckedChangeListener;
    OnCheckedChangeListener mOnCheckedChangeWidgetListener;  // RadioGroup's

    public CompoundButton(Context context) {
        this(context, null);
    }

    public CompoundButton(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CompoundButton(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public CompoundButton(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        if (a.hasValue(index(Attrs.button))) setButtonDrawable(a.getDrawable(index(Attrs.button)));
        ColorStateList tint = a.getColorStateList(index(Attrs.buttonTint));
        if (tint != null) setButtonTintList(tint);
        setChecked(a.getBoolean(index(Attrs.checked), false));
        a.recycle();
        setClickable(true);
    }


    private static int index(int attr) {
        return java.util.Arrays.binarySearch(ATTRS, attr);
    }

    @Override
    public void toggle() {
        setChecked(!mChecked);
    }

    @Override
    public boolean performClick() {
        toggle();
        boolean handled = super.performClick();
        if (!handled) playSoundEffect(0);
        return handled;
    }

    @Override
    public boolean isChecked() {
        return mChecked;
    }

    @Override
    public void setChecked(boolean checked) {
        if (mChecked == checked) return;
        mChecked = checked;
        refreshDrawableState();
        if (mBroadcasting) return;  // a listener changed the state again; the outer call finishes notifying
        mBroadcasting = true;
        if (mOnCheckedChangeListener != null) mOnCheckedChangeListener.onCheckedChanged(this, mChecked);
        if (mOnCheckedChangeWidgetListener != null) mOnCheckedChangeWidgetListener.onCheckedChanged(this, mChecked);
        mBroadcasting = false;
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener listener) {
        mOnCheckedChangeListener = listener;
    }

    public void setButtonDrawable(int resId) {
        setButtonDrawable(resId == 0 ? null : getContext().getDrawable(resId));
    }

    public void setButtonDrawable(Drawable drawable) {
        if (mButtonDrawable == drawable) return;
        if (mButtonDrawable != null) mButtonDrawable.setCallback(null);
        mButtonDrawable = drawable;
        if (drawable != null) {
            drawable.setCallback(this);
            if (mButtonTint != null) drawable.setTintList(mButtonTint);
            if (drawable.isStateful()) drawable.setState(getDrawableState());
            drawable.setVisible(getVisibility() == VISIBLE, false);
            setMinimumHeight(drawable.getIntrinsicHeight());
        }
        requestLayout();
        invalidate();
    }

    public Drawable getButtonDrawable() {
        return mButtonDrawable;
    }

    public void setButtonTintList(ColorStateList tint) {
        mButtonTint = tint;
        if (mButtonDrawable != null) mButtonDrawable.setTintList(tint);
        invalidate();
    }

    public ColorStateList getButtonTintList() { return mButtonTint; }
    public void setButtonTintMode(PorterDuff.Mode tintMode) { mButtonTintMode = tintMode; }
    public PorterDuff.Mode getButtonTintMode() { return mButtonTintMode; }

    private int buttonWidth() {
        return mButtonDrawable == null ? 0 : Math.max(0, mButtonDrawable.getIntrinsicWidth());
    }


    @Override
    int extraLeftPadding() {
        return buttonWidth();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Drawable d = mButtonDrawable;
        if (d != null) {
            int h = Math.max(0, d.getIntrinsicHeight());
            int w = buttonWidth();
            int top;
            switch (getGravity() & Gravity.VERTICAL_GRAVITY_MASK) {
                case Gravity.BOTTOM: top = getHeight() - h; break;
                case Gravity.CENTER_VERTICAL: top = (getHeight() - h) / 2; break;
                default: top = 0; break;
            }
            d.setBounds(0, top, w, top + h);
            d.draw(canvas);
        }
        super.onDraw(canvas);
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
        if (mButtonDrawable != null && mButtonDrawable.isStateful() && mButtonDrawable.setState(getDrawableState())) {
            invalidate();
        }
    }

    @Override
    protected boolean verifyDrawable(Drawable who) {
        return who == mButtonDrawable || super.verifyDrawable(who);
    }

    @Override
    public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (mButtonDrawable != null) mButtonDrawable.jumpToCurrentState();
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return CompoundButton.class.getName();
    }
}
