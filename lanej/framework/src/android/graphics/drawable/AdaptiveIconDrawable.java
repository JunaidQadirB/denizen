package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * A launcher icon in two layers, <adaptive-icon> (API 26). Both layers are 108dp squares of
 * which the middle 72dp is shown, through the launcher's mask. Here the mask is the bounds
 * (a square); callers that want a shape clip to it, as the Mac app icon does.
 */
public class AdaptiveIconDrawable extends Drawable {
    /** The share of each layer that shows: 72 of 108dp. */
    private static final float SHOWN = 72f / 108f;
    private static final int[] ITEM_ATTRS = {Attrs.drawable};

    private Drawable mBackground;
    private Drawable mForeground;
    private Drawable mMonochrome;
    private final Rect mLayerBounds = new Rect();

    AdaptiveIconDrawable() {}

    public AdaptiveIconDrawable(Drawable backgroundDrawable, Drawable foregroundDrawable) {
        this(backgroundDrawable, foregroundDrawable, null);
    }

    public AdaptiveIconDrawable(Drawable backgroundDrawable, Drawable foregroundDrawable, Drawable monochromeDrawable) {
        mBackground = backgroundDrawable;
        mForeground = foregroundDrawable;
        mMonochrome = monochromeDrawable;
    }

    public Drawable getBackground() { return mBackground; }
    public Drawable getForeground() { return mForeground; }
    public Drawable getMonochrome() { return mMonochrome; }

    /** The mask: the whole bounds, as a path. */
    public Path getIconMask() {
        Path p = new Path();
        Rect b = getBounds();
        p.addRect(b.left, b.top, b.right, b.bottom, Path.Direction.CW);
        return p;
    }

    public static float getExtraInsetFraction() { return (1f - SHOWN) / 2f / SHOWN; }

    @Override
    protected void onBoundsChange(Rect bounds) {
        // The layers are larger than the bounds so that their middle 72dp fills them.
        float extra = bounds.width() * getExtraInsetFraction();
        float extraY = bounds.height() * getExtraInsetFraction();
        mLayerBounds.set(Math.round(bounds.left - extra), Math.round(bounds.top - extraY),
                Math.round(bounds.right + extra), Math.round(bounds.bottom + extraY));
        if (mBackground != null) mBackground.setBounds(mLayerBounds);
        if (mForeground != null) mForeground.setBounds(mLayerBounds);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        int save = canvas.save();
        canvas.clipRect(b);
        if (mBackground != null) mBackground.draw(canvas);
        if (mForeground != null) mForeground.draw(canvas);
        canvas.restoreToCount(save);
    }

    @Override public int getIntrinsicWidth() { return layerSize(true); }
    @Override public int getIntrinsicHeight() { return layerSize(false); }

    private int layerSize(boolean width) {
        Drawable d = mForeground != null ? mForeground : mBackground;
        int s = d == null ? -1 : width ? d.getIntrinsicWidth() : d.getIntrinsicHeight();
        return s <= 0 ? -1 : Math.round(s * SHOWN);
    }

    @Override public void setAlpha(int alpha) {
        if (mBackground != null) mBackground.setAlpha(alpha);
        if (mForeground != null) mForeground.setAlpha(alpha);
    }

    @Override public void setColorFilter(ColorFilter colorFilter) {
        if (mBackground != null) mBackground.setColorFilter(colorFilter);
        if (mForeground != null) mForeground.setColorFilter(colorFilter);
    }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type != XmlPullParser.START_TAG) continue;
            String name = parser.getName();
            TypedArray a = obtain(r, theme, (AttributeSet) parser, ITEM_ATTRS);
            Drawable d = itemDrawable(r, parser, a, 0, theme);
            a.recycle();
            if ("background".equals(name)) mBackground = d;
            else if ("foreground".equals(name)) mForeground = d;
            else if ("monochrome".equals(name)) mMonochrome = d;
        }
    }
}
