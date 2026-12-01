package android.view.animation;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;

/** Fades a view between two alphas. */
public class AlphaAnimation extends Animation {
    private static final int[] ATTRS = View.sorted(Attrs.fromAlpha, Attrs.toAlpha);

    private float mFrom;
    private float mTo;

    public AlphaAnimation(float fromAlpha, float toAlpha) {
        mFrom = fromAlpha;
        mTo = toAlpha;
    }

    /** From an {@code <alpha>} element: android:fromAlpha and android:toAlpha (default 1). */
    public AlphaAnimation(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS);
        mFrom = a.getFloatAttr(Attrs.fromAlpha, 1.0f);
        mTo = a.getFloatAttr(Attrs.toAlpha, 1.0f);
        a.recycle();
    }

    @Override
    protected void applyTransformation(float interpolatedTime, Transformation t) {
        t.setAlpha(mFrom + ((mTo - mFrom) * interpolatedTime));
    }

    @Override public boolean willChangeTransformationMatrix() { return false; }
    @Override public boolean willChangeBounds() { return false; }
    /** @hide */
    @Override public boolean hasAlpha() { return true; }

    @Override
    void applyEndState(View view) {
        view.setAlpha(mTo);
    }
}
