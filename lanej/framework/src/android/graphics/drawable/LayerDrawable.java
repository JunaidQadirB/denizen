package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Layers drawn in order, each inset within the bounds (a <layer-list>). */
public class LayerDrawable extends Drawable implements Drawable.Callback {
    private static final int[] ITEM_ATTRS = {Attrs.id, Attrs.drawable, Attrs.left, Attrs.top,
            Attrs.right, Attrs.bottom};  // sorted

    static final class Layer {
        Drawable drawable;
        int id;
        final Rect insets = new Rect();
    }

    final List<Layer> layers = new ArrayList<>();

    LayerDrawable() {}

    public LayerDrawable(Drawable[] drawables) {
        for (Drawable d : drawables) {
            addLayer(d, 0);
        }
    }

    final void addLayer(Drawable d, int id) {
        Layer layer = new Layer();
        layer.drawable = d;
        layer.id = id;
        if (d != null) d.setCallback(this);
        layers.add(layer);
    }

    public int getNumberOfLayers() { return layers.size(); }
    public int getId(int index) { return layers.get(index).id; }
    public void setId(int index, int id) { layers.get(index).id = id; }
    public int addLayer(Drawable dr) { addLayer(dr, 0); return layers.size() - 1; }
    public void setDrawable(int index, Drawable drawable) { layers.get(index).drawable = drawable; if (drawable != null) { drawable.setCallback(this); drawable.setBounds(getBounds()); } invalidateSelf(); }
    public void setLayerInset(int index, int l, int t, int r, int b) { layers.get(index).insets.set(l, t, r, b); onBoundsChange(getBounds()); }

    public boolean setDrawableByLayerId(int id, Drawable drawable) {
        for (int i = 0; i < layers.size(); i++) {
            if (layers.get(i).id == id) {
                setDrawable(i, drawable);
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean onLevelChange(int level) {
        boolean changed = false;
        for (Layer l : layers) {
            if (l.drawable != null && l.drawable.setLevel(level)) changed = true;
        }
        return changed;
    }
    public Drawable getDrawable(int index) { return layers.get(index).drawable; }

    public Drawable findDrawableByLayerId(int id) {
        for (Layer l : layers) {
            if (l.id == id) return l.drawable;
        }
        return null;
    }

    @Override
    protected void onBoundsChange(Rect b) {
        for (Layer l : layers) {
            if (l.drawable != null) {
                l.drawable.setBounds(b.left + l.insets.left, b.top + l.insets.top,
                        b.right - l.insets.right, b.bottom - l.insets.bottom);
            }
        }
    }

    @Override
    public void draw(Canvas canvas) {
        for (Layer l : layers) {
            if (l.drawable != null) l.drawable.draw(canvas);
        }
    }

    /** Padding nests: each layer's padding adds to the ones below it (Android's default). */
    @Override
    public boolean getPadding(Rect padding) {
        padding.set(0, 0, 0, 0);
        Rect tmp = new Rect();
        boolean any = false;
        for (Layer l : layers) {
            if (l.drawable != null && l.drawable.getPadding(tmp)) {
                padding.left += tmp.left;
                padding.top += tmp.top;
                padding.right += tmp.right;
                padding.bottom += tmp.bottom;
                any = true;
            }
        }
        return any;
    }

    @Override
    public int getIntrinsicWidth() {
        int w = -1;
        for (Layer l : layers) {
            if (l.drawable != null && l.drawable.getIntrinsicWidth() >= 0) {
                w = Math.max(w, l.drawable.getIntrinsicWidth() + l.insets.left + l.insets.right);
            }
        }
        return w;
    }

    @Override
    public int getIntrinsicHeight() {
        int h = -1;
        for (Layer l : layers) {
            if (l.drawable != null && l.drawable.getIntrinsicHeight() >= 0) {
                h = Math.max(h, l.drawable.getIntrinsicHeight() + l.insets.top + l.insets.bottom);
            }
        }
        return h;
    }

    @Override
    public boolean isStateful() {
        for (Layer l : layers) {
            if (l.drawable != null && l.drawable.isStateful()) return true;
        }
        return false;
    }

    @Override
    protected boolean onStateChange(int[] state) {
        boolean changed = false;
        for (Layer l : layers) {
            if (l.drawable != null && l.drawable.setState(state)) changed = true;
        }
        return changed;
    }

    @Override
    public void setAlpha(int alpha) {
        super.setAlpha(alpha);
        for (Layer l : layers) {
            if (l.drawable != null) l.drawable.setAlpha(alpha);
        }
    }

    @Override
    public void setTintList(ColorStateList tint) {
        for (Layer l : layers) {
            if (l.drawable != null) l.drawable.setTintList(tint);
        }
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        inflateLayers(r, parser, attrs, theme);
    }

    /** Reads <item> children as layers. */
    final void inflateLayers(Resources r, XmlPullParser parser, AttributeSet attrs,
            Resources.Theme theme) throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type != XmlPullParser.START_TAG) {
                continue;
            }
            if (!"item".equals(parser.getName())) {
                skipChildren(parser);
                continue;
            }
            TypedArray a = obtain(r, theme, attrs, ITEM_ATTRS);
            Layer layer = new Layer();
            layer.id = a.getResourceId(0, 0);
            layer.insets.set(a.getDimensionPixelOffset(2, 0), a.getDimensionPixelOffset(3, 0),
                    a.getDimensionPixelOffset(4, 0), a.getDimensionPixelOffset(5, 0));
            layer.drawable = itemDrawable(r, parser, a, 1, theme);
            if (layer.drawable != null) layer.drawable.setCallback(this);
            layers.add(layer);
        }
    }

    @Override public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    @Override public void scheduleDrawable(Drawable who, Runnable what, long when) {}
    @Override public void unscheduleDrawable(Drawable who, Runnable what) {}
}
