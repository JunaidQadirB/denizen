package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * A <shape>: rectangle (optionally rounded), oval or line, with a solid fill
 * (a color or color state list) or a linear or radial gradient, a stroke,
 * padding and a size. Sweep gradients draw as linear ones.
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
    // A ring's inner radius and thickness: pixels, or (when -1) the width divided by the ratio.
    private int ringInnerRadius = -1;
    private int ringThickness = -1;
    private float ringInnerRadiusRatio = 3f;
    private float ringThicknessRatio = 9f;
    private final Paint paint = new Paint();
    private final RectF rect = new RectF();

    public static final int LINEAR_GRADIENT = 0;
    public static final int RADIAL_GRADIENT = 1;
    public static final int SWEEP_GRADIENT = 2;

    /** The direction of a linear gradient. */
    public enum Orientation { TOP_BOTTOM, TR_BL, RIGHT_LEFT, BR_TL, BOTTOM_TOP, BL_TR, LEFT_RIGHT, TL_BR }

    private int[] gradientColors;  // null: no gradient
    private static final int[] GRADIENT_ATTRS = gradientAttrs();

    private static int[] gradientAttrs() {
        int[] a = {Attrs.startColor, Attrs.endColor, Attrs.centerColor, Attrs.type, Attrs.angle, Attrs.centerX,
                Attrs.centerY, Attrs.gradientRadius};
        java.util.Arrays.sort(a);
        return a;
    }

    private static int gat(int attr) { return java.util.Arrays.binarySearch(GRADIENT_ATTRS, attr); }

    private static float fraction(TypedArray a, int index, float def) {
        TypedValue tv = a.peekValue(index);
        if (tv == null) return def;
        return tv.type == TypedValue.TYPE_FRACTION ? tv.getFraction(1f, 1f) : tv.getFloat();
    }
    private int gradientType = LINEAR_GRADIENT;
    private Orientation orientation = Orientation.TOP_BOTTOM;
    private float gradientCenterX = 0.5f;
    private float gradientCenterY = 0.5f;
    private float gradientRadius = 0.5f;
    private boolean gradientRadiusFraction = true;

    public GradientDrawable(Orientation orientation, int[] colors) {
        this.orientation = orientation;
        setColors(colors);
    }

    public void setColors(int[] colors) { gradientColors = colors == null ? null : colors.clone(); invalidateSelf(); }
    public int[] getColors() { return gradientColors == null ? null : gradientColors.clone(); }
    public void setGradientType(int type) { gradientType = type; invalidateSelf(); }
    public int getGradientType() { return gradientType; }
    public void setOrientation(Orientation o) { orientation = o; invalidateSelf(); }
    public Orientation getOrientation() { return orientation; }
    public void setGradientCenter(float x, float y) { gradientCenterX = x; gradientCenterY = y; invalidateSelf(); }
    public void setGradientRadius(float r) { gradientRadius = r; gradientRadiusFraction = false; invalidateSelf(); }
    public int getShape() { return shape; }
    public ColorStateList getColor() { return solid; }

    /** Android's angle-to-orientation: 0 is left to right, counting counter-clockwise in 45 degree steps. */
    private static Orientation orientationFor(int angle) {
        switch (((angle % 360) + 360) % 360) {
            case 0: return Orientation.LEFT_RIGHT;
            case 45: return Orientation.BL_TR;
            case 90: return Orientation.BOTTOM_TOP;
            case 135: return Orientation.BR_TL;
            case 180: return Orientation.RIGHT_LEFT;
            case 225: return Orientation.TR_BL;
            case 270: return Orientation.TOP_BOTTOM;
            default: return Orientation.TL_BR;
        }
    }

    private void drawGradient(Canvas canvas) {
        Path clip = new Path();
        if (shape == OVAL) {
            clip.addOval(rect, Path.Direction.CW);
        } else {
            float r = Math.min(radius, Math.min(rect.width(), rect.height()) / 2);
            clip.addRoundRect(rect, r, r, Path.Direction.CW);
        }
        int[] colors = gradientColors.clone();
        for (int i = 0; i < colors.length; i++) colors[i] = modulateAlpha(colors[i], getAlpha());
        canvas.save();
        canvas.clipPath(clip);
        RectF b = rect;
        if (gradientType == RADIAL_GRADIENT) {
            float rad = gradientRadiusFraction ? gradientRadius * Math.min(b.width(), b.height()) : gradientRadius;
            canvas.drawGradient(1, b.left + b.width() * gradientCenterX, b.top + b.height() * gradientCenterY, 0, 0, rad,
                    colors, null);
        } else {
            float x0, y0, x1, y1;
            switch (orientation) {
                case TOP_BOTTOM: x0 = b.left; y0 = b.top; x1 = x0; y1 = b.bottom; break;
                case TR_BL: x0 = b.right; y0 = b.top; x1 = b.left; y1 = b.bottom; break;
                case RIGHT_LEFT: x0 = b.right; y0 = b.top; x1 = b.left; y1 = y0; break;
                case BR_TL: x0 = b.right; y0 = b.bottom; x1 = b.left; y1 = b.top; break;
                case BOTTOM_TOP: x0 = b.left; y0 = b.bottom; x1 = x0; y1 = b.top; break;
                case BL_TR: x0 = b.left; y0 = b.bottom; x1 = b.right; y1 = b.top; break;
                case LEFT_RIGHT: x0 = b.left; y0 = b.top; x1 = b.right; y1 = y0; break;
                default: x0 = b.left; y0 = b.top; x1 = b.right; y1 = b.bottom; break;
            }
            canvas.drawGradient(0, x0, y0, x1, y1, 0, colors, null);
        }
        canvas.restore();
    }

    public GradientDrawable() {}

    private ColorStateList tint;

    @Override
    public void setTintList(ColorStateList tint) {
        if (sameTint(this.tint, tint)) return;
        this.tint = tint;
        invalidateSelf();
    }

    /** SRC_IN tint: the tint color with the source alpha (Android's default tint mode). */
    private int tinted(int color, int[] state) {
        if (tint == null) return color;
        int t = tint.getColorForState(state, tint.getDefaultColor());
        int alpha = ((t >>> 24) * (color >>> 24)) / 255;
        return (alpha << 24) | (t & 0xffffff);
    }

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
        return (solid != null && solid.isStateful()) || (stroke != null && stroke.isStateful())
                || (tint != null && tint.isStateful());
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
        if (gradientColors != null && gradientColors.length >= 2 && shape != LINE && tint == null) {
            drawGradient(canvas);
        } else if ((solid != null || (tint != null && gradientColors != null)) && shape != LINE) {
            // A tinted gradient draws as its tint (SRC_IN keeps only the alpha, taken from the start color).
            int fill = solid != null ? solid.getColorForState(state, solid.getDefaultColor()) : gradientColors[0];
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(modulateAlpha(tinted(fill, state), getAlpha()));
            drawShape(canvas);
        }
        if (stroke != null && strokeWidth > 0 && shape != RING) {  // a ring's outline is not drawn
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokeWidth);
            paint.setColor(modulateAlpha(tinted(stroke.getColorForState(state, stroke.getDefaultColor()), state), getAlpha()));
            if (shape == LINE) {
                float y = b.exactCenterY();
                canvas.drawLine(b.left, y, b.right, y, paint);
            } else {
                drawShape(canvas);
            }
        }
    }

    private void drawShape(Canvas canvas) {
        if (shape == RING) {
            // A centered annulus (SeekBar's disabled thumb): drawn as a circle stroked to the ring's width.
            Rect b = getBounds();
            float thickness = ringThickness >= 0 ? ringThickness : b.width() / ringThicknessRatio;
            float inner = ringInnerRadius >= 0 ? ringInnerRadius : b.width() / ringInnerRadiusRatio;
            Paint.Style style = paint.getStyle();
            float width = paint.getStrokeWidth();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(thickness);
            canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), inner + thickness / 2, paint);
            paint.setStyle(style);
            paint.setStrokeWidth(width);
        } else if (shape == OVAL) {
            canvas.drawOval(rect, paint);
        } else {
            float r = Math.min(radius, Math.min(rect.width(), rect.height()) / 2);
            canvas.drawRoundRect(rect, r, r, paint);
        }
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        int[] rootAttrs = {Attrs.shape, Attrs.tint, Attrs.innerRadius, Attrs.thickness, Attrs.innerRadiusRatio,
                Attrs.thicknessRatio};
        java.util.Arrays.sort(rootAttrs);
        TypedArray a = obtain(r, theme, attrs, rootAttrs);
        shape = a.getInt(java.util.Arrays.binarySearch(rootAttrs, Attrs.shape), RECTANGLE);
        ringInnerRadius = a.getDimensionPixelSize(java.util.Arrays.binarySearch(rootAttrs, Attrs.innerRadius), -1);
        ringThickness = a.getDimensionPixelSize(java.util.Arrays.binarySearch(rootAttrs, Attrs.thickness), -1);
        ringInnerRadiusRatio = a.getFloat(java.util.Arrays.binarySearch(rootAttrs, Attrs.innerRadiusRatio), 3f);
        ringThicknessRatio = a.getFloat(java.util.Arrays.binarySearch(rootAttrs, Attrs.thicknessRatio), 9f);
        ColorStateList tintList = a.getColorStateList(java.util.Arrays.binarySearch(rootAttrs, Attrs.tint));
        if (tintList != null) tint = tintList;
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
                    TypedArray g = obtain(r, theme, attrs, GRADIENT_ATTRS);
                    int start = g.getColor(gat(Attrs.startColor), 0);
                    int end = g.getColor(gat(Attrs.endColor), 0);
                    gradientColors = g.hasValue(gat(Attrs.centerColor))
                            ? new int[] {start, g.getColor(gat(Attrs.centerColor), 0), end} : new int[] {start, end};
                    gradientType = g.getInt(gat(Attrs.type), LINEAR_GRADIENT);
                    orientation = orientationFor((int) g.getFloat(gat(Attrs.angle), 0));
                    gradientCenterX = fraction(g, gat(Attrs.centerX), 0.5f);
                    gradientCenterY = fraction(g, gat(Attrs.centerY), 0.5f);
                    TypedValue tv = g.peekValue(gat(Attrs.gradientRadius));
                    if (tv != null) {
                        gradientRadiusFraction = tv.type == TypedValue.TYPE_FRACTION;
                        gradientRadius = gradientRadiusFraction ? tv.getFraction(1f, 1f)
                                : tv.type == TypedValue.TYPE_DIMENSION ? tv.getDimension(r.getDisplayMetrics()) : tv.getFloat();
                    }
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

    /** The shape (rectangle with its corner radius, or oval); a line or ring casts no shadow. */
    @Override
    public void getOutline(android.graphics.Outline outline) {
        Rect b = getBounds();
        if (shape == RECTANGLE) {
            outline.setRoundRect(b, Math.min(radius, Math.min(b.width(), b.height()) / 2f));
        } else if (shape == OVAL) {
            outline.setOval(b);
        } else {
            outline.setEmpty();
            return;
        }
        int c = solid != null ? solid.getColorForState(getState(), solid.getDefaultColor()) : gradientColors != null ? 0xFF000000 : 0;
        outline.setAlpha(((c >>> 24) * getAlpha()) / (255f * 255f));
    }
}
