package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * A <shape>: rectangle (optionally rounded), oval or line, with a solid fill
 * (a color or color state list), a stroke, padding and a size. Gradients are
 * drawn with their start color (a solid approximation for now).
 */
public class GradientDrawable extends Drawable {
    public static final int RECTANGLE = 0;
    public static final int OVAL = 1;
    public static final int LINE = 2;
    public static final int RING = 3;

    private int shape = RECTANGLE;
    private ColorStateList solid;
    private ColorStateList stroke;
    private int strokeWidth;
    private float radius;
    private Rect padding;
    private int width = -1;
    private int height = -1;
    private final Paint paint = new Paint();
    private final RectF rect = new RectF();

    public GradientDrawable() {}

    public void setShape(int shape) { this.shape = shape; invalidateSelf(); }
    public void setColor(int argb) { solid = ColorStateList.valueOf(argb); invalidateSelf(); }
    public void setColor(ColorStateList colors) { solid = colors; invalidateSelf(); }
    public void setCornerRadius(float r) { radius = r; invalidateSelf(); }
    public float getCornerRadius() { return radius; }

    public void setStroke(int width, int color) {
        strokeWidth = width;
        stroke = ColorStateList.valueOf(color);
        invalidateSelf();
    }

    public void setSize(int width, int height) {
        this.width = width;
        this.height = height;
    }

    @Override public int getIntrinsicWidth() { return width; }
    @Override public int getIntrinsicHeight() { return height; }

    @Override
    public boolean getPadding(Rect out) {
        if (padding == null) {
            return super.getPadding(out);
        }
        out.set(padding.left, padding.top, padding.right, padding.bottom);
        return true;
    }

    @Override
    public boolean isStateful() {
        return (solid != null && solid.isStateful()) || (stroke != null && stroke.isStateful());
    }

    @Override
    protected boolean onStateChange(int[] state) {
        return isStateful();
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float inset = strokeWidth / 2f;
        rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
        int[] state = getState();
        if (solid != null && shape != LINE) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(modulateAlpha(solid.getColorForState(state, solid.getDefaultColor()), getAlpha()));
            drawShape(canvas);
        }
        if (stroke != null && strokeWidth > 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokeWidth);
            paint.setColor(modulateAlpha(stroke.getColorForState(state, stroke.getDefaultColor()), getAlpha()));
            if (shape == LINE) {
                float y = b.exactCenterY();
                canvas.drawLine(b.left, y, b.right, y, paint);
            } else {
                drawShape(canvas);
            }
        }
    }

    private void drawShape(Canvas canvas) {
        if (shape == OVAL) {
            canvas.drawOval(rect, paint);
        } else {
            float r = Math.min(radius, Math.min(rect.width(), rect.height()) / 2);
            canvas.drawRoundRect(rect, r, r, paint);
        }
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, new int[] {Attrs.shape});
        shape = a.getInt(0, RECTANGLE);
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type != XmlPullParser.START_TAG) {
                continue;
            }
            switch (parser.getName()) {
                case "solid": {
                    TypedArray s = obtain(r, theme, attrs, new int[] {Attrs.color});
                    solid = s.getColorStateList(0);
                    break;
                }
                case "gradient": {
                    // Sorted: startColor, endColor, centerColor.
                    TypedArray g = obtain(r, theme, attrs,
                            new int[] {Attrs.startColor, Attrs.endColor, Attrs.centerColor});
                    solid = ColorStateList.valueOf(g.getColor(0, g.getColor(1, 0)));
                    break;
                }
                case "stroke": {
                    TypedArray s = obtain(r, theme, attrs, new int[] {Attrs.width, Attrs.color});  // sorted
                    strokeWidth = s.getDimensionPixelSize(0, 0);
                    stroke = s.getColorStateList(1);
                    break;
                }
                case "corners": {
                    TypedArray c = obtain(r, theme, attrs, new int[] {Attrs.radius,
                            Attrs.topLeftRadius, Attrs.topRightRadius, Attrs.bottomLeftRadius,
                            Attrs.bottomRightRadius});
                    float rad = c.getDimension(0, 0);
                    for (int i = 1; i <= 4; i++) {
                        rad = Math.max(rad, c.getDimension(i, 0));
                    }
                    radius = rad;
                    break;
                }
                case "padding": {
                    TypedArray p = obtain(r, theme, attrs,
                            new int[] {Attrs.left, Attrs.top, Attrs.right, Attrs.bottom});
                    padding = new Rect(p.getDimensionPixelOffset(0, 0), p.getDimensionPixelOffset(1, 0),
                            p.getDimensionPixelOffset(2, 0), p.getDimensionPixelOffset(3, 0));
                    break;
                }
                case "size": {
                    TypedArray s = obtain(r, theme, attrs, new int[] {Attrs.height, Attrs.width});
                    height = s.getDimensionPixelSize(0, -1);
                    width = s.getDimensionPixelSize(1, -1);
                    break;
                }
                default:
                    break;
            }
        }
    }
}
