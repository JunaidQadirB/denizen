package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/** A LinearLayout of RadioButtons in which checking one unchecks the rest. */
public class RadioGroup extends LinearLayout {
    private static final int[] ATTRS = {Attrs.checkedButton};

    /** Told when the checked button changes (-1 when cleared). */
    public interface OnCheckedChangeListener {
        void onCheckedChanged(RadioGroup group, int checkedId);
    }

    /** RadioGroup's own LayoutParams (LinearLayout's, with a WRAP_CONTENT default). */
    public static class LayoutParams extends LinearLayout.LayoutParams {
        public LayoutParams(Context c, AttributeSet attrs) { super(c, attrs); }
        public LayoutParams(int w, int h) { super(w, h); }
        public LayoutParams(int w, int h, float initWeight) { super(w, h, initWeight); }
        public LayoutParams(ViewGroup.LayoutParams p) { super(p); }
    }

    private int mCheckedId = View.NO_ID;
    private boolean mProtectFromCheckedChange;
    private OnCheckedChangeListener mOnCheckedChangeListener;
    private final CompoundButton.OnCheckedChangeListener mChildListener = (button, isChecked) -> {
        if (mProtectFromCheckedChange) return;
        mProtectFromCheckedChange = true;
        if (mCheckedId != View.NO_ID) setCheckedStateForView(mCheckedId, false);
        mProtectFromCheckedChange = false;
        setCheckedId(button.getId());
    };

    public RadioGroup(Context context) {
        this(context, null);
    }

    public RadioGroup(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, 0, 0);
        int checked = a.getResourceId(0, View.NO_ID);
        a.recycle();
        if (checked != View.NO_ID) mCheckedId = checked;
        if (attrs == null || attrs.getAttributeValue("http://schemas.android.com/apk/res/android", "orientation") == null) {
            setOrientation(VERTICAL);
        }
    }

    @Override
    public void addView(View child, int index, ViewGroup.LayoutParams params) {
        if (child instanceof RadioButton) {
            RadioButton button = (RadioButton) child;
            if (button.getId() == View.NO_ID) button.setId(View.generateViewId());
            if (button.isChecked()) {
                mProtectFromCheckedChange = true;
                if (mCheckedId != View.NO_ID) setCheckedStateForView(mCheckedId, false);
                mProtectFromCheckedChange = false;
                setCheckedId(button.getId());
            }
            button.mOnCheckedChangeWidgetListener = mChildListener;
        }
        super.addView(child, index, params);
        if (child instanceof RadioButton && child.getId() == mCheckedId) {
            mProtectFromCheckedChange = true;
            ((RadioButton) child).setChecked(true);
            mProtectFromCheckedChange = false;
        }
    }

    @Override
    public void removeView(View child) {
        if (child instanceof RadioButton) ((RadioButton) child).mOnCheckedChangeWidgetListener = null;
        super.removeView(child);
    }

    public void check(int id) {
        if (id != View.NO_ID && id == mCheckedId) return;
        if (mCheckedId != View.NO_ID) setCheckedStateForView(mCheckedId, false);
        if (id != View.NO_ID) setCheckedStateForView(id, true);
        setCheckedId(id);
    }

    private void setCheckedId(int id) {
        boolean changed = id != mCheckedId;
        mCheckedId = id;
        if (changed && mOnCheckedChangeListener != null) mOnCheckedChangeListener.onCheckedChanged(this, mCheckedId);
    }

    private void setCheckedStateForView(int viewId, boolean checked) {
        View v = findViewById(viewId);
        if (v instanceof RadioButton) {
            boolean protect = mProtectFromCheckedChange;
            mProtectFromCheckedChange = true;
            ((RadioButton) v).setChecked(checked);
            mProtectFromCheckedChange = protect;
        }
    }

    public int getCheckedRadioButtonId() { return mCheckedId; }
    public void clearCheck() { check(View.NO_ID); }
    public void setOnCheckedChangeListener(OnCheckedChangeListener listener) { mOnCheckedChangeListener = listener; }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    @Override
    protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
        return new LayoutParams(p);
    }

    @Override
    protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof RadioGroup.LayoutParams;
    }

    @Override
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return RadioGroup.class.getName();
    }
}
