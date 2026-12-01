package android.view.animation;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;

/** Scales a view about a pivot (the transformation is computed; motion is not drawn yet). */
public class ScaleAnimation extends Animation {
    private static final int[] ATTRS = View.sorted(Attrs.pivotX, Attrs.pivotY, Attrs.fromXScale,
            Attrs.toXScale, Attrs.fromYScale, Attrs.toYScale);

    private float mFromX, mToX, mFromY, mToY;
    // A scale given as a fraction or dimension in XML: resolved against the size in initialize.
    private int mFromXType = TypedValue.TYPE_NULL, mToXType = TypedValue.TYPE_NULL;
    private int mFromYType = TypedValue.TYPE_NULL, mToYType = TypedValue.TYPE_NULL;
    private int mFromXData, mToXData, mFromYData, mToYData;
    private int mPivotXType = ABSOLUTE, mPivotYType = ABSOLUTE;
    private float mPivotXValue, mPivotYValue;
    private float mPivotX, mPivotY;
    private DisplayMetrics mMetrics;

    public ScaleAnimation(float fromX, float toX, float fromY, float toY) {
        mFromX = fromX;
        mToX = toX;
        mFromY = fromY;
        mToY = toY;
    }

    public ScaleAnimation(float fromX, float toX, float fromY, float toY, float pivotX, float pivotY) {
        this(fromX, toX, fromY, toY);
        mPivotXValue = pivotX;
        mPivotYValue = pivotY;
        mPivotX = pivotX;
        mPivotY = pivotY;
    }

    public ScaleAnimation(float fromX, float toX, float fromY, float toY, int pivotXType, float pivotXValue,
            int pivotYType, float pivotYValue) {
        this(fromX, toX, fromY, toY);
        mPivotXType = pivotXType;
        mPivotXValue = pivotXValue;
        mPivotYType = pivotYType;
        mPivotYValue = pivotYValue;
        if (pivotXType == ABSOLUTE) mPivotX = pivotXValue;
        if (pivotYType == ABSOLUTE) mPivotY = pivotYValue;
    }

    /** From a {@code <scale>} element: from/to X/Y scales and pivotX/pivotY ("50%", "50%p" or a size). */
    public ScaleAnimation(Context context, AttributeSet attrs) {
        super(context, attrs);
        mMetrics = context.getResources().getDisplayMetrics();
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS);
        TypedValue tv = a.peekValue(a.indexOfAttr(Attrs.fromXScale));
        if (tv != null) { if (tv.type == TypedValue.TYPE_FLOAT) mFromX = Float.intBitsToFloat(tv.data); else { mFromXType = tv.type; mFromXData = tv.data; } }
        tv = a.peekValue(a.indexOfAttr(Attrs.toXScale));
        if (tv != null) { if (tv.type == TypedValue.TYPE_FLOAT) mToX = Float.intBitsToFloat(tv.data); else { mToXType = tv.type; mToXData = tv.data; } }
        tv = a.peekValue(a.indexOfAttr(Attrs.fromYScale));
        if (tv != null) { if (tv.type == TypedValue.TYPE_FLOAT) mFromY = Float.intBitsToFloat(tv.data); else { mFromYType = tv.type; mFromYData = tv.data; } }
        tv = a.peekValue(a.indexOfAttr(Attrs.toYScale));
        if (tv != null) { if (tv.type == TypedValue.TYPE_FLOAT) mToY = Float.intBitsToFloat(tv.data); else { mToYType = tv.type; mToYData = tv.data; } }
        Description d = Description.parseValue(a.peekValue(a.indexOfAttr(Attrs.pivotX)), context);
        mPivotXType = d.type;
        mPivotXValue = d.value;
        d = Description.parseValue(a.peekValue(a.indexOfAttr(Attrs.pivotY)), context);
        mPivotYType = d.type;
        mPivotYValue = d.value;
        a.recycle();
        if (mPivotXType == ABSOLUTE) mPivotX = mPivotXValue;
        if (mPivotYType == ABSOLUTE) mPivotY = mPivotYValue;
    }

    @Override
    protected void applyTransformation(float interpolatedTime, Transformation t) {
        float sx = 1.0f, sy = 1.0f, scale = getScaleFactor();
        if (mFromX != 1.0f || mToX != 1.0f) sx = mFromX + ((mToX - mFromX) * interpolatedTime);
        if (mFromY != 1.0f || mToY != 1.0f) sy = mFromY + ((mToY - mFromY) * interpolatedTime);
        if (mPivotX == 0 && mPivotY == 0) {
            t.getMatrix().setScale(sx, sy);
        } else {
            t.getMatrix().setScale(sx, sy, scale * mPivotX, scale * mPivotY);
        }
    }

    private float resolveScale(float scale, int type, int data, int size, int psize) {
        float target;
        if (type == TypedValue.TYPE_FRACTION) {
            target = TypedValue.complexToFraction(data, size, psize);
        } else if (type == TypedValue.TYPE_DIMENSION && mMetrics != null) {
            target = TypedValue.complexToDimension(data, mMetrics);
        } else {
            return scale;
        }
        return size == 0 ? 1.0f : target / (float) size;
    }

    @Override
    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        mFromX = resolveScale(mFromX, mFromXType, mFromXData, width, parentWidth);
        mToX = resolveScale(mToX, mToXType, mToXData, width, parentWidth);
        mFromY = resolveScale(mFromY, mFromYType, mFromYData, height, parentHeight);
        mToY = resolveScale(mToY, mToYType, mToYData, height, parentHeight);
        mPivotX = resolveSize(mPivotXType, mPivotXValue, width, parentWidth);
        mPivotY = resolveSize(mPivotYType, mPivotYValue, height, parentHeight);
    }
}
