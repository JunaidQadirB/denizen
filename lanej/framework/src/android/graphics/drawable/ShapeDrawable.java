package android.graphics.drawable;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.shapes.Shape;

/** Draws a Shape (a rectangle when none is set) with its own Paint, scaled to its bounds. */
public class ShapeDrawable extends Drawable {
    private Shape mShape;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int mIntrinsicWidth;
    private int mIntrinsicHeight;
    private int mAlpha = 255;

    public ShapeDrawable() { this(null); }

    public ShapeDrawable(Shape s) {
        mShape = s;
        mPaint.setColor(0xFF000000);
    }

    public Shape getShape() { return mShape; }

    public void setShape(Shape s) {
        mShape = s;
        updateShape();
    }

    public Paint getPaint() { return mPaint; }

    public void setIntrinsicWidth(int width) { mIntrinsicWidth = width; invalidateSelf(); }
    public void setIntrinsicHeight(int height) { mIntrinsicHeight = height; invalidateSelf(); }

    @Override
    public int getIntrinsicWidth() { return mIntrinsicWidth; }

    @Override
    public int getIntrinsicHeight() { return mIntrinsicHeight; }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        updateShape();
    }

    private void updateShape() {
        if (mShape != null) {
            Rect r = getBounds();
            mShape.resize(r.width(), r.height());
        }
        invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
        Rect r = getBounds();
        int oldAlpha = mPaint.getAlpha();
        mPaint.setAlpha(oldAlpha * (mAlpha + (mAlpha >> 7)) >> 8);
        if (mPaint.getAlpha() != 0) {
            if (mShape != null) {
                int count = canvas.save();
                canvas.translate(r.left, r.top);
                mShape.draw(canvas, mPaint);
                canvas.restoreToCount(count);
            } else {
                canvas.drawRect(r, mPaint);
            }
        }
        mPaint.setAlpha(oldAlpha);
    }

    @Override
    public void setAlpha(int alpha) {
        mAlpha = alpha;
        invalidateSelf();
    }

    @Override
    public int getAlpha() { return mAlpha; }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        mPaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
