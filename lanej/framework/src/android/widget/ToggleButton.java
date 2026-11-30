package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.util.AttributeSet;

/**
 * A button that stays on or off, showing textOn or textOff. Its background (buttonStyleToggle's)
 * usually carries an indicator layer, android.R.id.toggle, whose alpha drops while disabled.
 */
public class ToggleButton extends CompoundButton {
    private static final int[] ATTRS = sorted(Attrs.textOn, Attrs.textOff, Attrs.disabledAlpha);
    private static final int ID_TOGGLE = 0x01020017;  // android.R.id.toggle
    private static final float DEFAULT_DISABLED_ALPHA = 0.5f;

    private CharSequence mTextOn;
    private CharSequence mTextOff;
    private Drawable mIndicatorDrawable;
    private float mDisabledAlpha;

    public ToggleButton(Context context) {
        this(context, null);
    }

    public ToggleButton(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.buttonStyleToggle);
    }

    public ToggleButton(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public ToggleButton(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mTextOn = a.getTextAttr(Attrs.textOn);
        mTextOff = a.getTextAttr(Attrs.textOff);
        mDisabledAlpha = a.getFloatAttr(Attrs.disabledAlpha, DEFAULT_DISABLED_ALPHA);
        a.recycle();
        updateReferenceToIndicatorDrawable(getBackground());
        syncTextState();
    }

    @Override
    public void setChecked(boolean checked) {
        super.setChecked(checked);
        syncTextState();
    }

    private void syncTextState() {
        boolean checked = isChecked();
        if (checked && mTextOn != null) {
            setText(mTextOn);
        } else if (!checked && mTextOff != null) {
            setText(mTextOff);
        }
    }

    public CharSequence getTextOn() {
        return mTextOn;
    }

    public void setTextOn(CharSequence textOn) {
        mTextOn = textOn;
    }

    public CharSequence getTextOff() {
        return mTextOff;
    }

    public void setTextOff(CharSequence textOff) {
        mTextOff = textOff;
    }

    public float getDisabledAlpha() {
        return mDisabledAlpha;
    }

    @Override
    public void setBackgroundDrawable(Drawable d) {
        super.setBackgroundDrawable(d);
        updateReferenceToIndicatorDrawable(d);
    }

    private void updateReferenceToIndicatorDrawable(Drawable background) {
        mIndicatorDrawable = background instanceof LayerDrawable
                ? ((LayerDrawable) background).findDrawableByLayerId(ID_TOGGLE) : null;
        refreshIndicatorAlpha();
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        refreshIndicatorAlpha();
    }

    private void refreshIndicatorAlpha() {
        if (mIndicatorDrawable != null) {
            mIndicatorDrawable.setAlpha(isEnabled() ? 255 : (int) (255 * mDisabledAlpha));
        }
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return ToggleButton.class.getName();
    }
}
