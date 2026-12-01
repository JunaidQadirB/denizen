package android.view.animation;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;

/** Moves a view (the transformation is computed; motion is not drawn yet). */
public class TranslateAnimation extends Animation {
    private static final int[] ATTRS = View.sorted(Attrs.fromXDelta, Attrs.toXDelta, Attrs.fromYDelta,
            Attrs.toYDelta);

    private int mFromXType = ABSOLUTE, mToXType = ABSOLUTE, mFromYType = ABSOLUTE, mToYType = ABSOLUTE;
    private float mFromXValue, mToXValue, mFromYValue, mToYValue;
    private float mFromXDelta, mToXDelta, mFromYDelta, mToYDelta;

    public TranslateAnimation(float fromXDelta, float toXDelta, float fromYDelta, float toYDelta) {
        mFromXValue = mFromXDelta = fromXDelta;
        mToXValue = mToXDelta = toXDelta;
        mFromYValue = mFromYDelta = fromYDelta;
        mToYValue = mToYDelta = toYDelta;
    }

    public TranslateAnimation(int fromXType, float fromXValue, int toXType, float toXValue, int fromYType,
            float fromYValue, int toYType, float toYValue) {
        mFromXType = fromXType;
        mFromXValue = fromXValue;
        mToXType = toXType;
        mToXValue = toXValue;
        mFromYType = fromYType;
        mFromYValue = fromYValue;
        mToYType = toYType;
        mToYValue = toYValue;
    }

    /** From a {@code <translate>} element: from/to X/Y deltas, each a size, "50%" or "50%p". */
    public TranslateAnimation(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS);
        Description d = Description.parseValue(a.peekValue(a.indexOfAttr(Attrs.fromXDelta)), context);
        mFromXType = d.type;
        mFromXValue = d.value;
        d = Description.parseValue(a.peekValue(a.indexOfAttr(Attrs.toXDelta)), context);
        mToXType = d.type;
        mToXValue = d.value;
        d = Description.parseValue(a.peekValue(a.indexOfAttr(Attrs.fromYDelta)), context);
        mFromYType = d.type;
        mFromYValue = d.value;
        d = Description.parseValue(a.peekValue(a.indexOfAttr(Attrs.toYDelta)), context);
        mToYType = d.type;
        mToYValue = d.value;
        a.recycle();
        mFromXDelta = mFromXType == ABSOLUTE ? mFromXValue : 0;
        mToXDelta = mToXType == ABSOLUTE ? mToXValue : 0;
        mFromYDelta = mFromYType == ABSOLUTE ? mFromYValue : 0;
        mToYDelta = mToYType == ABSOLUTE ? mToYValue : 0;
    }

    @Override
    protected void applyTransformation(float interpolatedTime, Transformation t) {
        float dx = mFromXDelta, dy = mFromYDelta;
        if (mFromXDelta != mToXDelta) dx = mFromXDelta + ((mToXDelta - mFromXDelta) * interpolatedTime);
        if (mFromYDelta != mToYDelta) dy = mFromYDelta + ((mToYDelta - mFromYDelta) * interpolatedTime);
        t.getMatrix().setTranslate(dx, dy);
    }

    @Override
    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        mFromXDelta = resolveSize(mFromXType, mFromXValue, width, parentWidth);
        mToXDelta = resolveSize(mToXType, mToXValue, width, parentWidth);
        mFromYDelta = resolveSize(mFromYType, mFromYValue, height, parentHeight);
        mToYDelta = resolveSize(mToYType, mToYValue, height, parentHeight);
    }

    @Override public boolean willChangeBounds() { return false; }
}
