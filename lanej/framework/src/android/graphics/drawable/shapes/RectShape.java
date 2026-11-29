package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;

/** A rectangle filling the shape's size. */
public class RectShape extends Shape {
    private final RectF mRect = new RectF();

    public RectShape() {}

    @Override
    public void draw(Canvas canvas, Paint paint) { canvas.drawRect(mRect, paint); }

    @Override
    protected void onResize(float width, float height) { mRect.set(0, 0, width, height); }

    protected final RectF rect() { return mRect; }

    @Override
    public void getOutline(Outline outline) {
        outline.setRect((int) Math.ceil(mRect.left), (int) Math.ceil(mRect.top), (int) Math.floor(mRect.right),
                (int) Math.floor(mRect.bottom));
    }

    @Override
    public RectShape clone() throws CloneNotSupportedException { return (RectShape) super.clone(); }
}
