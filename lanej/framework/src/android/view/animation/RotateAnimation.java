package android.view.animation;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;

/** Rotates a view about a pivot (the transformation is computed; motion is not drawn yet). */
public class RotateAnimation extends Animation {
    private static final int[] ATTRS = View.sorted(Attrs.pivotX, Attrs.pivotY, Attrs.fromDegrees, Attrs.toDegrees);

    private float mFromDegrees;
    private float mToDegrees;
    private int mPivotXType = ABSOLUTE, mPivotYType = ABSOLUTE;
    private float mPivotXValue, mPivotYValue;
    private float mPivotX, mPivotY;

    public RotateAnimation(float fromDegrees, float toDegrees) {
        mFromDegrees = fromDegrees;
        mToDegrees = toDegrees;
    }

    public RotateAnimation(float fromDegrees, float toDegrees, float pivotX, float pivotY) {
        this(fromDegrees, toDegrees);
        mPivotXValue = mPivotX = pivotX;
        mPivotYValue = mPivotY = pivotY;
    }

    public RotateAnimation(float fromDegrees, float toDegrees, int pivotXType, float pivotXValue,
            int pivotYType, float pivotYValue) {
        this(fromDegrees, toDegrees);
        mPivotXType = pivotXType;
        mPivotXValue = pivotXValue;
        mPivotYType = pivotYType;
        mPivotYValue = pivotYValue;
        if (pivotXType == ABSOLUTE) mPivotX = pivotXValue;
        if (pivotYType == ABSOLUTE) mPivotY = pivotYValue;
    }

    /** From a {@code <rotate>} element: fromDegrees, toDegrees, pivotX and pivotY. */
    public RotateAnimation(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS);
        mFromDegrees = a.getFloatAttr(Attrs.fromDegrees, 0.0f);
        mToDegrees = a.getFloatAttr(Attrs.toDegrees, 0.0f);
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
        float degrees = mFromDegrees + ((mToDegrees - mFromDegrees) * interpolatedTime);
        float scale = getScaleFactor();
        if (mPivotX == 0.0f && mPivotY == 0.0f) {
            t.getMatrix().setRotate(degrees);
        } else {
            t.getMatrix().setRotate(degrees, mPivotX * scale, mPivotY * scale);
        }
    }

    @Override
    public void initialize(int width, int height, int parentWidth, int parentHeight) {
        super.initialize(width, height, parentWidth, parentHeight);
        mPivotX = resolveSize(mPivotXType, mPivotXValue, width, parentWidth);
        mPivotY = resolveSize(mPivotYType, mPivotYValue, height, parentHeight);
    }
}
