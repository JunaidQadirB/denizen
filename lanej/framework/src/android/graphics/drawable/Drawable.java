package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.NinePatchChunk;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.util.Log;
import android.util.StateSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Something that can be drawn into bounds, as Android's Drawable. Inflation
 * from XML supports color, bitmap, nine-patch, shape, inset, layer-list,
 * selector and ripple; other root tags give an empty drawable (logged once).
 */
public abstract class Drawable {
    /** Notified when a drawable needs redrawing (Views implement it). */
    public interface Callback {
        void invalidateDrawable(Drawable who);
        void scheduleDrawable(Drawable who, Runnable what, long when);
        void unscheduleDrawable(Drawable who, Runnable what);
    }

    /** Shared state, to create more drawables like this one. */
    public abstract static class ConstantState {
        public abstract Drawable newDrawable();

        public Drawable newDrawable(Resources res) {
            return newDrawable();
        }

        public int getChangingConfigurations() { return 0; }
        public Drawable newDrawable(Resources res, Resources.Theme theme) { return newDrawable(res); }
        public boolean canApplyTheme() { return false; }
    }

    /** The opacity of two drawables drawn one over the other (PixelFormat values). */
    public static int resolveOpacity(int op1, int op2) {
        if (op1 == op2) return op1;
        if (op1 == 0 || op2 == 0) return 0;     // UNKNOWN
        if (op1 == -3 || op2 == -3) return -3;  // TRANSLUCENT
        if (op1 == -2 || op2 == -2) return -2;  // TRANSPARENT
        return -1;                              // OPAQUE
    }

    public boolean onLayoutDirectionChanged(int layoutDirection) { return false; }

    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs)
            throws XmlPullParserException, java.io.IOException {
        inflate(r, parser, attrs, null);
    }

    private final Rect bounds = new Rect();
    private int[] state = StateSet.WILD_CARD;
    private Callback callback;
    private int alpha = 255;
    private boolean visible = true;

    public void draw(Canvas canvas) {}

    public void setBounds(int left, int top, int right, int bottom) {
        if (bounds.left != left || bounds.top != top || bounds.right != right
                || bounds.bottom != bottom) {
            bounds.set(left, top, right, bottom);
            onBoundsChange(bounds);
        }
    }

    public void setBounds(Rect r) { setBounds(r.left, r.top, r.right, r.bottom); }
    public final Rect getBounds() { return bounds; }
    public final Rect copyBounds() { return new Rect(bounds.left, bounds.top, bounds.right, bounds.bottom); }
    protected void onBoundsChange(Rect bounds) {}

    public int getIntrinsicWidth() { return -1; }
    public int getIntrinsicHeight() { return -1; }
    public int getMinimumWidth() { return Math.max(0, getIntrinsicWidth()); }
    public int getMinimumHeight() { return Math.max(0, getIntrinsicHeight()); }

    /** Content padding; false when the drawable has none. */
    public boolean getPadding(Rect padding) {
        padding.set(0, 0, 0, 0);
        return false;
    }

    public boolean isStateful() { return false; }

    public boolean setState(int[] stateSet) {
        if (!java.util.Arrays.equals(state, stateSet)) {
            state = stateSet;
            return onStateChange(stateSet);
        }
        return false;
    }

    public int[] getState() { return state; }
    protected boolean onStateChange(int[] state) { return false; }
    public Drawable getCurrent() { return this; }

    public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
    public int getAlpha() { return alpha; }
    public int getOpacity() { return -3; }  // PixelFormat.TRANSLUCENT

    public void setTint(int tint) { setTintList(ColorStateList.valueOf(tint)); }

    /**
     * @hide Whether two tints draw the same: setting an unchanged tint must not invalidate,
     * or a view that re-tints in invalidate() (Material's switch) recurses without end.
     */
    static boolean sameTint(ColorStateList a, ColorStateList b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return !a.isStateful() && !b.isStateful() && a.getDefaultColor() == b.getDefaultColor();
    }

    private android.graphics.ColorFilter mColorFilter;
    private int mChangingConfigurations;

    /**
     * A PorterDuff filter draws as a tint in its mode; BitmapDrawable also draws color matrix
     * filters (ColorMatrixColorFilter, LightingColorFilter); other filters are kept, not drawn.
     */
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        mColorFilter = colorFilter;
        if (colorFilter instanceof android.graphics.PorterDuffColorFilter) {
            android.graphics.PorterDuffColorFilter pd = (android.graphics.PorterDuffColorFilter) colorFilter;
            setTintMode(pd.getMode());
            setTintList(ColorStateList.valueOf(pd.getColor()));
        } else if (colorFilter == null) {
            setTintList(null);
        }
        invalidateSelf();
    }

    public void setColorFilter(int color, android.graphics.PorterDuff.Mode mode) {
        setColorFilter(new android.graphics.PorterDuffColorFilter(color, mode));
    }

    public android.graphics.ColorFilter getColorFilter() { return mColorFilter; }
    public void clearColorFilter() { setColorFilter(null); }
    private android.graphics.PorterDuff.Mode mTintMode = android.graphics.PorterDuff.Mode.SRC_IN;

    /** How the tint blends; bitmaps honour SRC_IN, MULTIPLY and SRC_ATOP. */
    public void setTintMode(android.graphics.PorterDuff.Mode tintMode) {
        mTintMode = tintMode == null ? android.graphics.PorterDuff.Mode.SRC_IN : tintMode;
        invalidateSelf();
    }

    /** @hide */
    android.graphics.PorterDuff.Mode tintMode() { return mTintMode; }
    public void setChangingConfigurations(int configs) { mChangingConfigurations = configs; }
    public int getChangingConfigurations() { return mChangingConfigurations; }
    public void setDither(boolean dither) {}
    public void setFilterBitmap(boolean filter) {}
    public boolean isFilterBitmap() { return true; }
    public void setAutoMirrored(boolean mirrored) {}
    public boolean isAutoMirrored() { return false; }
    public void setHotspot(float x, float y) {}
    /** The area drawing may touch: the bounds, unless a subclass draws outside them. */
    public android.graphics.Rect getDirtyBounds() { return getBounds(); }
    public void setHotspotBounds(int left, int top, int right, int bottom) {}
    public void getHotspotBounds(android.graphics.Rect outRect) { outRect.set(getBounds()); }
    public boolean setLayoutDirection(int layoutDirection) { return false; }
    public int getLayoutDirection() { return 0; }
    public final boolean setLevel(int level) { mLevel = level; return onLevelChange(level); }
    public final int getLevel() { return mLevel; }
    protected boolean onLevelChange(int level) { return false; }
    private int mLevel;
    public void jumpToCurrentState() {}
    public boolean canApplyTheme() { return false; }
    public void applyTheme(Resources.Theme t) {}
    public void getOutline(android.graphics.Outline outline) { outline.setRect(getBounds()); }
    public boolean hasFocusStateSpecified() { return false; }
    public android.graphics.Region getTransparentRegion() { return null; }
    public android.graphics.Insets getOpticalInsets() { return android.graphics.Insets.NONE; }
    public void unscheduleSelf(Runnable what) { if (getCallback() != null) getCallback().unscheduleDrawable(this, what); }
    public void scheduleSelf(Runnable what, long when) { if (getCallback() != null) getCallback().scheduleDrawable(this, what, when); }
    public final void copyBounds(android.graphics.Rect bounds) { bounds.set(getBounds()); }
    public static Drawable createFromStream(java.io.InputStream is, String srcName) {
        android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeStream(is);
        return b == null ? null : new BitmapDrawable(null, b);
    }
    public static Drawable createFromPath(String pathName) {
        android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(pathName);
        return b == null ? null : new BitmapDrawable(null, b);
    }
    public void setTintList(ColorStateList tint) {}

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = this.visible != visible;
        this.visible = visible;
        return changed;
    }

    public final boolean isVisible() { return visible; }

    public final void setCallback(Callback cb) { callback = cb; }
    public Callback getCallback() { return callback; }

    public void invalidateSelf() {
        if (callback != null) callback.invalidateDrawable(this);
    }

    public ConstantState getConstantState() { return null; }
    public Drawable mutate() { return this; }

    // ---------------------------------------------------------------- inflation

    /** Inflates the drawable XML at parser's root element. */
    public static Drawable createFromXml(Resources r, XmlPullParser parser, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        int type;
        while ((type = parser.next()) != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) {
            // Skip to the root element.
        }
        if (type != XmlPullParser.START_TAG) {
            throw new XmlPullParserException("No start tag found");
        }
        return createFromXmlInner(r, parser, (AttributeSet) parser, theme);
    }

    public static Drawable createFromXml(Resources r, XmlPullParser parser)
            throws XmlPullParserException, IOException {
        return createFromXml(r, parser, null);
    }

    /** Inflates the element parser is on (and its children). */
    public static Drawable createFromXmlInner(Resources r, XmlPullParser parser, AttributeSet attrs,
            Resources.Theme theme) throws XmlPullParserException, IOException {
        Drawable d;
        switch (parser.getName()) {
            case "selector": d = new StateListDrawable(); break;
            case "animated-selector": d = new StateListDrawable(); break;
            case "clip": d = new ClipDrawable(); break;
            case "scale": d = new ScaleDrawable(); break;
            case "level-list": d = new LevelListDrawable(); break;
            case "transition": d = new TransitionDrawable(); break;
            case "shape": d = new GradientDrawable(); break;
            case "inset": d = new InsetDrawable(); break;
            case "layer-list": d = new LayerDrawable(); break;
            case "ripple": d = new RippleDrawable(); break;
            case "bitmap": d = new BitmapDrawable(); break;
            case "nine-patch": d = new NinePatchDrawable(); break;
            case "vector": d = new VectorDrawable(); break;
            case "animated-vector": d = new AnimatedVectorDrawable(); break;
            case "adaptive-icon": d = new AdaptiveIconDrawable(); break;
            case "color": d = new ColorDrawable(); break;
            case "animation-list": d = new AnimationDrawable(); break;
            case "animated-rotate": d = new AnimatedRotateDrawable(); break;
            default:
                d = new EmptyDrawable(parser.getName());
                break;
        }
        d.inflate(r, parser, attrs, theme);
        return d;
    }

    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        skipChildren(parser);
    }

    /** A decoded image resource: a NinePatchDrawable when it carries a 9-patch chunk. */
    public static Drawable createFromImageBytes(Resources res, byte[] bytes, int valueDensity) {
        Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        if (bitmap == null) {
            return null;
        }
        int density = valueDensity == 0 ? 160
                : valueDensity == 0xffff ? res.getDisplayMetrics().densityDpi : valueDensity;
        bitmap.setDensity(density);
        NinePatchChunk chunk = NinePatchChunk.parse(bitmap.getNinePatchChunk());
        if (chunk != null) {
            return new NinePatchDrawable(res, bitmap, chunk);
        }
        return new BitmapDrawable(res, bitmap);
    }

    // ---------------------------------------------------------------- helpers

    static void skipChildren(XmlPullParser parser) throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            // Children are not used.
        }
    }

    static TypedArray obtain(Resources r, Resources.Theme theme, AttributeSet attrs, int[] ids) {
        return theme != null ? theme.obtainStyledAttributes(attrs, ids, 0, 0)
                : r.obtainAttributes(attrs, ids);
    }

    /**
     * The drawable of an <item>: its android:drawable attribute, else its first
     * child element. Consumes the item's children.
     */
    static Drawable itemDrawable(Resources r, XmlPullParser parser, TypedArray a, int drawableIndex,
            Resources.Theme theme) throws XmlPullParserException, IOException {
        Drawable d = drawableIndex >= 0 ? a.getDrawable(drawableIndex) : null;
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type == XmlPullParser.START_TAG && d == null) {
                d = createFromXmlInner(r, parser, (AttributeSet) parser, theme);
            } else if (type == XmlPullParser.START_TAG) {
                skipChildren(parser);
            }
        }
        return d;
    }

    static int modulateAlpha(int color, int alpha) {
        int a = (color >>> 24) * (alpha + (alpha >> 7)) >> 8;
        return (color & 0x00FFFFFF) | (a << 24);
    }

    /** A drawable for unsupported XML (e.g. vector): draws nothing, keeps its declared size. */
    static final class EmptyDrawable extends Drawable {
        private static final java.util.Set<String> warned = new java.util.HashSet<>();
        private final String tag;
        private int width = -1;
        private int height = -1;

        EmptyDrawable(String tag) {
            this.tag = tag;
        }

        @Override
        public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs,
                Resources.Theme theme) throws XmlPullParserException, IOException {
            if ("vector".equals(tag)) {
                TypedArray a = obtain(r, theme, attrs, new int[] {Attrs.height, Attrs.width});
                height = a.getDimensionPixelSize(0, -1);
                width = a.getDimensionPixelSize(1, -1);
            }
            synchronized (warned) {
                if (warned.add(tag)) {
                    Log.w("Drawable", "<" + tag + "> drawables are not supported yet; drawn empty");
                }
            }
            skipChildren(parser);
        }

        @Override public int getIntrinsicWidth() { return width; }
        @Override public int getIntrinsicHeight() { return height; }
    }
}
