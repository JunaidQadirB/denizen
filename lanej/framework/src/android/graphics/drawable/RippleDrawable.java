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
 * Material's touch feedback. The layers draw as in a layer-list; while pressed
 * (or focused) the ripple color covers the content bounds, without the
 * animated circle (no animation yet).
 */
public class RippleDrawable extends LayerDrawable {
    private static final int MASK_ID = 0x0102002e;  // android.R.id.mask

    private ColorStateList color;
    private boolean active;
    private final Paint paint = new Paint();
    private final RectF rect = new RectF();
    private int radius = RADIUS_AUTO;
    private float hotspotX = Float.NaN;
    private float hotspotY = Float.NaN;

    public static final int RADIUS_AUTO = -1;

    RippleDrawable() {}

    public RippleDrawable(ColorStateList color, Drawable content, Drawable mask) {
        this.color = color;
        if (content != null) addLayer(content, 0);
        if (mask != null) addLayer(mask, MASK_ID);
    }

    public void setColor(ColorStateList color) {
        this.color = color;
        invalidateSelf();
    }

    /** The ripple circle's radius in pixels, or RADIUS_AUTO (the bounds are covered). */
    public void setRadius(int radius) { this.radius = radius; invalidateSelf(); }
    public int getRadius() { return radius; }

    @Override
    public void setHotspot(float x, float y) {
        hotspotX = x;
        hotspotY = y;
        if (active) invalidateSelf();
    }

    @Override
    public Rect getDirtyBounds() {
        Rect b = new Rect(getBounds());
        if (radius > 0) {
            float cx = Float.isNaN(hotspotX) ? b.exactCenterX() : hotspotX;
            float cy = Float.isNaN(hotspotY) ? b.exactCenterY() : hotspotY;
            b.union((int) Math.floor(cx - radius), (int) Math.floor(cy - radius),
                    (int) Math.ceil(cx + radius), (int) Math.ceil(cy + radius));
        }
        return b;
    }

    @Override public boolean isStateful() { return true; }

    @Override
    protected boolean onStateChange(int[] state) {
        boolean changed = super.onStateChange(state);
        boolean pressed = false;
        boolean enabled = false;
        for (int s : state) {
            if (s == Attrs.state_pressed) pressed = true;
            if (s == Attrs.state_enabled) enabled = true;
        }
        boolean now = pressed && enabled;
        changed |= now != active;
        active = now;
        return changed;
    }

    @Override
    public void draw(Canvas canvas) {
        for (Layer l : layers) {
            if (l.drawable != null && l.id != MASK_ID) l.drawable.draw(canvas);
        }
        if (active && color != null) {
            Rect b = contentBounds();
            int c = color.getColorForState(getState(), color.getDefaultColor());
            if ((c >>> 24) == 0xFF) c = (c & 0x00FFFFFF) | 0x40000000;  // keep content visible
            paint.setColor(c);
            rect.set(b.left, b.top, b.right, b.bottom);
            if (radius > 0 && layers.isEmpty()) {
                // A ripple with a set radius (Compose's): a circle at the touch point,
                // inside the bounds.
                float cx = Float.isNaN(hotspotX) ? rect.centerX() : hotspotX;
                float cy = Float.isNaN(hotspotY) ? rect.centerY() : hotspotY;
                int save = canvas.save();
                canvas.clipRect(rect);
                canvas.drawCircle(cx, cy, radius, paint);
                canvas.restoreToCount(save);
            } else {
                float corner = cornerRadius();
                canvas.drawRoundRect(rect, corner, corner, paint);
            }
        }
    }

    /** The area the ripple covers: the first layer's bounds (e.g. inside an inset). */
    private Rect contentBounds() {
        Drawable d = layers.isEmpty() ? null : innermost(layers.get(0).drawable);
        return d != null ? d.getBounds() : getBounds();
    }

    private float cornerRadius() {
        Drawable d = layers.isEmpty() ? null : innermost(layers.get(0).drawable);
        return d instanceof GradientDrawable ? ((GradientDrawable) d).getCornerRadius() : 0;
    }

    private static Drawable innermost(Drawable d) {
        while (true) {
            if (d instanceof InsetDrawable && ((InsetDrawable) d).getDrawable() != null) {
                d = ((InsetDrawable) d).getDrawable();
            } else if (d instanceof StateListDrawable && d.getCurrent() != null
                    && d.getCurrent() != d) {
                d = d.getCurrent();
            } else {
                return d;
            }
        }
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, new int[] {Attrs.color});
        color = a.getColorStateList(0);
        inflateLayers(r, parser, attrs, theme);
    }
}
