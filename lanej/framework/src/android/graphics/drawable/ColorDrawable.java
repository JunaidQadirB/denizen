package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Fills its bounds with one color. */
public class ColorDrawable extends Drawable {
    private int color;
    private final Paint paint = new Paint();

    public ColorDrawable() {}

    public ColorDrawable(int color) {
        this.color = color;
    }

    public int getColor() { return color; }

    public void setColor(int color) {
        if (this.color != color) {
            this.color = color;
            invalidateSelf();
        }
    }

    @Override
    public void draw(Canvas canvas) {
        int c = modulateAlpha(color, getAlpha());
        if ((c >>> 24) != 0) {
            paint.setColor(c);
            canvas.drawRect(getBounds(), paint);
        }
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, new int[] {Attrs.color});
        color = a.getColor(0, color);
        skipChildren(parser);
    }

    @Override
    public ConstantState getConstantState() {
        final int c = color;
        return new ConstantState() {
            @Override
            public Drawable newDrawable() {
                return new ColorDrawable(c);
            }
        };
    }

    @Override
    public void getOutline(android.graphics.Outline outline) {
        outline.setRect(getBounds());
        outline.setAlpha(((color >>> 24) * getAlpha()) / (255f * 255f));
    }
}
