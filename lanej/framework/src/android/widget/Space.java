package android.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;

/** An empty view that only takes up space in a layout. */
public final class Space extends View {
    public Space(Context context) {
        this(context, null);
    }

    public Space(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public Space(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public Space(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        if (getVisibility() == VISIBLE) setVisibility(INVISIBLE);
    }

    @Override
    public void draw(Canvas canvas) {}

    /** Android's Space.getDefaultSize2: the minimum, capped by an AT_MOST spec. */
    private static int defaultSize(int size, int measureSpec) {
        int mode = MeasureSpec.getMode(measureSpec);
        int specSize = MeasureSpec.getSize(measureSpec);
        switch (mode) {
            case MeasureSpec.AT_MOST: return Math.min(size, specSize);
            case MeasureSpec.EXACTLY: return specSize;
            default: return size;
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(defaultSize(getSuggestedMinimumWidth(), widthMeasureSpec),
                defaultSize(getSuggestedMinimumHeight(), heightMeasureSpec));
    }
}
