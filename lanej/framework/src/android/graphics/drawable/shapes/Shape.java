package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;

/** A shape a ShapeDrawable draws, sized by resize(). */
public abstract class Shape implements Cloneable {
    private float mWidth;
    private float mHeight;

    public Shape() {}

    public final float getWidth() { return mWidth; }
    public final float getHeight() { return mHeight; }

    public abstract void draw(Canvas canvas, Paint paint);

    public final void resize(float width, float height) {
        mWidth = Math.max(0, width);
        mHeight = Math.max(0, height);
        onResize(mWidth, mHeight);
    }

    public boolean hasAlpha() { return true; }
    protected void onResize(float width, float height) {}
    public void getOutline(Outline outline) {}

    @Override
    public Shape clone() throws CloneNotSupportedException { return (Shape) super.clone(); }
}
