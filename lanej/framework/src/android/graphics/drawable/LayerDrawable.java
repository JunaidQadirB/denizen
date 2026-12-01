package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.Gravity;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Layers drawn in order (a <layer-list>). Each layer sits in the bounds less
 * its insets (start/end are left/right here) and, in the default NEST padding
 * mode, less the padding of the layers below it; a layer with a gravity or a
 * width/height is placed inside that area by Gravity, as on Android 6+.
 */
public class LayerDrawable extends Drawable implements Drawable.Callback {
    public static final int PADDING_MODE_NEST = 0;
    public static final int PADDING_MODE_STACK = 1;
    public static final int INSET_UNDEFINED = Integer.MIN_VALUE;

    private static final int[] ITEM_ATTRS = sortedAttrs(Attrs.id, Attrs.drawable, Attrs.left, Attrs.top, Attrs.right,
            Attrs.bottom, Attrs.start, Attrs.end, Attrs.gravity, Attrs.width, Attrs.height);
    private static final int[] ROOT_ATTRS = sortedAttrs(Attrs.paddingLeft, Attrs.paddingTop, Attrs.paddingRight,
            Attrs.paddingBottom, Attrs.paddingStart, Attrs.paddingEnd, Attrs.paddingMode);

    static final class Layer {
        Drawable drawable;
        int id;
        final Rect insets = new Rect();
        int gravity;      // Gravity.NO_GRAVITY: fill, unless a size is given
        int width = -1;   // -1: the drawable's intrinsic width
        int height = -1;
    }

    final List<Layer> layers = new ArrayList<>();
    private int mPaddingMode = PADDING_MODE_NEST;
    private final Rect mPaddingOverride = new Rect(-1, -1, -1, -1);  // -1: not set
    private final Rect mTmpPadding = new Rect();
    private final Rect mTmpContainer = new Rect();
    private final Rect mTmpOut = new Rect();

    static int[] sortedAttrs(int... ids) {
        int[] s = ids.clone();
        java.util.Arrays.sort(s);
        return s;
    }

    private static int at(int[] attrs, int attr) {
        return java.util.Arrays.binarySearch(attrs, attr);
    }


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

    public void setLayerGravity(int index, int gravity) { layers.get(index).gravity = gravity; onBoundsChange(getBounds()); }
    public int getLayerGravity(int index) { return layers.get(index).gravity; }
    public void setLayerWidth(int index, int w) { layers.get(index).width = w; onBoundsChange(getBounds()); }
    public int getLayerWidth(int index) { return layers.get(index).width; }
    public void setLayerHeight(int index, int h) { layers.get(index).height = h; onBoundsChange(getBounds()); }
    public int getLayerHeight(int index) { return layers.get(index).height; }
    public void setLayerSize(int index, int w, int h) { Layer l = layers.get(index); l.width = w; l.height = h; onBoundsChange(getBounds()); }
    public void setLayerInsetLeft(int index, int l) { layers.get(index).insets.left = l; onBoundsChange(getBounds()); }
    public void setLayerInsetRight(int index, int r) { layers.get(index).insets.right = r; onBoundsChange(getBounds()); }
    public void setLayerInsetTop(int index, int t) { layers.get(index).insets.top = t; onBoundsChange(getBounds()); }
    public void setLayerInsetBottom(int index, int b) { layers.get(index).insets.bottom = b; onBoundsChange(getBounds()); }
    public void setLayerInsetStart(int index, int s) { setLayerInsetLeft(index, s); }
    public void setLayerInsetEnd(int index, int e) { setLayerInsetRight(index, e); }
    public void setLayerInsetRelative(int index, int s, int t, int e, int b) { setLayerInset(index, s, t, e, b); }
    public void setPaddingMode(int mode) { mPaddingMode = mode; onBoundsChange(getBounds()); }
    public int getPaddingMode() { return mPaddingMode; }
    public void setPadding(int left, int top, int right, int bottom) { mPaddingOverride.set(left, top, right, bottom); invalidateSelf(); }
    public void setPaddingRelative(int start, int top, int end, int bottom) { setPadding(start, top, end, bottom); }
    public int getLeftPadding() { return mPaddingOverride.left; }
    public int getRightPadding() { return mPaddingOverride.right; }
    public int getTopPadding() { return mPaddingOverride.top; }
    public int getBottomPadding() { return mPaddingOverride.bottom; }

    /** Android's LayerDrawable.resolveGravity: a missing axis fills, or starts at the top/start when sized. */
    private static int resolveGravity(int gravity, int width, int height, int intrinsicWidth, int intrinsicHeight) {
        if ((gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == 0 && (gravity & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) == 0) {
            gravity |= width < 0 ? Gravity.FILL_HORIZONTAL : Gravity.START;
        }
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == 0) {
            gravity |= height < 0 ? Gravity.FILL_VERTICAL : Gravity.TOP;
        }
        if (width < 0 && intrinsicWidth < 0) gravity |= Gravity.FILL_HORIZONTAL;
        if (height < 0 && intrinsicHeight < 0) gravity |= Gravity.FILL_VERTICAL;
        return gravity;
    }

    @Override
    protected void onBoundsChange(Rect b) {
        int padL = 0, padT = 0, padR = 0, padB = 0;
        for (Layer l : layers) {
            Drawable d = l.drawable;
            if (d == null) continue;
            mTmpContainer.set(b.left + l.insets.left + padL, b.top + l.insets.top + padT,
                    b.right - l.insets.right - padR, b.bottom - l.insets.bottom - padB);
            int iw = d.getIntrinsicWidth();
            int ih = d.getIntrinsicHeight();
            int gravity = resolveGravity(l.gravity, l.width, l.height, iw, ih);
            int w = l.width < 0 ? iw : l.width;
            int h = l.height < 0 ? ih : l.height;
            Gravity.apply(gravity, w, h, mTmpContainer, mTmpOut);
            d.setBounds(mTmpOut);
            if (mPaddingMode == PADDING_MODE_NEST && d.getPadding(mTmpPadding)) {
                padL += mTmpPadding.left;
                padT += mTmpPadding.top;
                padR += mTmpPadding.right;
                padB += mTmpPadding.bottom;
            }
        }
    }

    @Override
    public void draw(Canvas canvas) {
        for (Layer l : layers) {
            if (l.drawable != null) l.drawable.draw(canvas);
        }
    }

    /** NEST: the layers' paddings add up; STACK: the largest of each side. An explicit layer-list padding wins. */
    @Override
    public boolean getPadding(Rect padding) {
        padding.set(0, 0, 0, 0);
        boolean any = false;
        for (Layer l : layers) {
            if (l.drawable != null && l.drawable.getPadding(mTmpPadding)) {
                if (mPaddingMode == PADDING_MODE_NEST) {
                    padding.left += mTmpPadding.left;
                    padding.top += mTmpPadding.top;
                    padding.right += mTmpPadding.right;
                    padding.bottom += mTmpPadding.bottom;
                } else {
                    padding.left = Math.max(padding.left, mTmpPadding.left);
                    padding.top = Math.max(padding.top, mTmpPadding.top);
                    padding.right = Math.max(padding.right, mTmpPadding.right);
                    padding.bottom = Math.max(padding.bottom, mTmpPadding.bottom);
                }
                any = true;
            }
        }
        if (mPaddingOverride.left >= 0) { padding.left = mPaddingOverride.left; any = true; }
        if (mPaddingOverride.top >= 0) { padding.top = mPaddingOverride.top; any = true; }
        if (mPaddingOverride.right >= 0) { padding.right = mPaddingOverride.right; any = true; }
        if (mPaddingOverride.bottom >= 0) { padding.bottom = mPaddingOverride.bottom; any = true; }
        return any;
    }

    @Override
    public int getIntrinsicWidth() {
        int w = -1;
        int pad = 0;
        for (Layer l : layers) {
            if (l.drawable == null) continue;
            int lw = l.width < 0 ? l.drawable.getIntrinsicWidth() : l.width;
            if (lw >= 0) w = Math.max(w, lw + l.insets.left + l.insets.right + pad);
            if (mPaddingMode == PADDING_MODE_NEST && l.drawable.getPadding(mTmpPadding)) pad += mTmpPadding.left + mTmpPadding.right;
        }
        return w;
    }

    @Override
    public int getIntrinsicHeight() {
        int h = -1;
        int pad = 0;
        for (Layer l : layers) {
            if (l.drawable == null) continue;
            int lh = l.height < 0 ? l.drawable.getIntrinsicHeight() : l.height;
            if (lh >= 0) h = Math.max(h, lh + l.insets.top + l.insets.bottom + pad);
            if (mPaddingMode == PADDING_MODE_NEST && l.drawable.getPadding(mTmpPadding)) pad += mTmpPadding.top + mTmpPadding.bottom;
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
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        super.setColorFilter(colorFilter);
        for (Layer l : layers) {
            if (l.drawable != null) l.drawable.setColorFilter(colorFilter);
        }
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, ROOT_ATTRS);
        int left = a.getDimensionPixelOffset(at(ROOT_ATTRS, Attrs.paddingLeft), -1);
        int right = a.getDimensionPixelOffset(at(ROOT_ATTRS, Attrs.paddingRight), -1);
        mPaddingOverride.set(a.getDimensionPixelOffset(at(ROOT_ATTRS, Attrs.paddingStart), left),
                a.getDimensionPixelOffset(at(ROOT_ATTRS, Attrs.paddingTop), -1),
                a.getDimensionPixelOffset(at(ROOT_ATTRS, Attrs.paddingEnd), right),
                a.getDimensionPixelOffset(at(ROOT_ATTRS, Attrs.paddingBottom), -1));
        mPaddingMode = a.getInt(at(ROOT_ATTRS, Attrs.paddingMode), PADDING_MODE_NEST);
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
            layer.id = a.getResourceId(at(ITEM_ATTRS, Attrs.id), 0);
            int left = a.getDimensionPixelOffset(at(ITEM_ATTRS, Attrs.left), 0);
            int right = a.getDimensionPixelOffset(at(ITEM_ATTRS, Attrs.right), 0);
            layer.insets.set(a.getDimensionPixelOffset(at(ITEM_ATTRS, Attrs.start), left),
                    a.getDimensionPixelOffset(at(ITEM_ATTRS, Attrs.top), 0),
                    a.getDimensionPixelOffset(at(ITEM_ATTRS, Attrs.end), right),
                    a.getDimensionPixelOffset(at(ITEM_ATTRS, Attrs.bottom), 0));
            layer.gravity = a.getInt(at(ITEM_ATTRS, Attrs.gravity), Gravity.NO_GRAVITY);
            layer.width = a.getDimensionPixelSize(at(ITEM_ATTRS, Attrs.width), -1);
            layer.height = a.getDimensionPixelSize(at(ITEM_ATTRS, Attrs.height), -1);
            layer.drawable = itemDrawable(r, parser, a, at(ITEM_ATTRS, Attrs.drawable), theme);
            if (layer.drawable != null) layer.drawable.setCallback(this);
            layers.add(layer);
        }
    }

    @Override public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    @Override public void scheduleDrawable(Drawable who, Runnable what, long when) {}
    @Override public void unscheduleDrawable(Drawable who, Runnable what) {}

    /** The first layer with an outline, as Android does. */
    @Override
    public void getOutline(android.graphics.Outline outline) {
        for (Layer l : layers) {
            if (l.drawable == null) continue;
            l.drawable.getOutline(outline);
            if (!outline.isEmpty()) return;
        }
        outline.setEmpty();
    }
}
