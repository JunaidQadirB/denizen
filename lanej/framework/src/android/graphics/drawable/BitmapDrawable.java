package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Draws a bitmap stretched to its bounds, or tiled (setTileModeXY, android:tileMode); its
 * intrinsic size is the bitmap's, scaled from the bitmap's density to the display's. An
 * android:tint makes the bitmap an alpha mask filled with the tint (how Material's *_mtrl_alpha
 * assets work); a color matrix filter (setColorFilter) transforms its pixels.
 */
public class BitmapDrawable extends Drawable {
    private Bitmap bitmap;
    private int targetDensity = 160;
    private ColorStateList tint;
    private int tintColor;
    private Shader.TileMode tileModeX;
    private Shader.TileMode tileModeY;
    private final RectF dst = new RectF();

    /** Deprecated public API on Android: an empty drawable (no bitmap), sized -1. */
    @Deprecated
    public BitmapDrawable() {}

    public BitmapDrawable(Resources res, Bitmap bitmap) {
        this.bitmap = bitmap;
        if (res != null) {
            targetDensity = res.getDisplayMetrics().densityDpi;
        }
    }

    public final Bitmap getBitmap() { return bitmap; }

    @Deprecated
    public BitmapDrawable(Bitmap bitmap) {
        this(null, bitmap);
    }

    public BitmapDrawable(Resources res, String filepath) {
        this(res, android.graphics.BitmapFactory.decodeFile(filepath));
    }

    public BitmapDrawable(Resources res, java.io.InputStream is) {
        this(res, android.graphics.BitmapFactory.decodeStream(is));
    }

    public void setGravity(int gravity) {}
    public void setAntiAlias(boolean aa) {}

    /**
     * Repeats the bitmap across the bounds instead of stretching it: REPEAT tiles, MIRROR tiles
     * flipping every other copy, CLAMP draws it once and extends its edge pixels. A null mode
     * on one axis with the other set is CLAMP, as Android's shader makes it; both null stretch.
     */
    public void setTileModeXY(Shader.TileMode xmode, Shader.TileMode ymode) {
        if (tileModeX == xmode && tileModeY == ymode) return;
        tileModeX = xmode;
        tileModeY = ymode;
        invalidateSelf();
    }

    public void setTileModeX(Shader.TileMode mode) { setTileModeXY(mode, tileModeY); }
    public final void setTileModeY(Shader.TileMode mode) { setTileModeXY(tileModeX, mode); }
    public Shader.TileMode getTileModeX() { return tileModeX; }
    public Shader.TileMode getTileModeY() { return tileModeY; }
    public void setTargetDensity(int density) { targetDensity = density; }
    public void setTargetDensity(android.util.DisplayMetrics metrics) { targetDensity = metrics.densityDpi; }
    public final android.graphics.Paint getPaint() { return new android.graphics.Paint(); }

    @Override
    public int getIntrinsicWidth() {
        return bitmap == null ? -1 : bitmap.getScaledWidth(targetDensity);
    }

    @Override
    public int getIntrinsicHeight() {
        return bitmap == null ? -1 : bitmap.getScaledHeight(targetDensity);
    }

    @Override
    public void setTintList(ColorStateList tint) {
        if (sameTint(this.tint, tint)) return;
        this.tint = tint;
        updateTint(getState());
        invalidateSelf();
    }

    @Override
    public boolean isStateful() {
        return tint != null && tint.isStateful();
    }

    @Override
    protected boolean onStateChange(int[] state) {
        return updateTint(state);
    }

    private boolean updateTint(int[] state) {
        int c = tint == null ? 0 : tint.getColorForState(state, tint.getDefaultColor());
        boolean changed = c != tintColor;
        tintColor = c;
        return changed;
    }

    @Override
    public void draw(Canvas canvas) {
        if (bitmap == null) {
            return;
        }
        Rect b = getBounds();
        if (tileModeX != null || tileModeY != null) {
            drawTiled(canvas, b);
            return;
        }
        dst.set(b.left, b.top, b.right, b.bottom);
        drawPiece(canvas, null, dst);
    }

    /** One piece of the bitmap: through a color matrix filter when set, else tinted (or plain). */
    private void drawPiece(Canvas canvas, Rect src, RectF to) {
        if (canvas.drawBitmapThroughColorMatrix(bitmap, src, to, getAlpha(), getColorFilter())) return;
        canvas.drawBitmapTinted(bitmap, src, to, getAlpha(), tint == null ? 0 : tintColor, tintMode());
    }

    /** At most this many pieces per frame, so a tiny bitmap tiled over a huge view cannot stall. */
    private static final int MAX_TILES = 4096;

    /** Covers bounds with copies of the bitmap at its intrinsic size, from the top-left corner. */
    private void drawTiled(Canvas canvas, Rect bounds) {
        int tw = Math.max(1, getIntrinsicWidth()), th = Math.max(1, getIntrinsicHeight());
        int[] xs = spans(tileModeX, bounds.left, bounds.right, tw, bitmap.getWidth());
        int[] ys = spans(tileModeY, bounds.top, bounds.bottom, th, bitmap.getHeight());
        canvas.save();
        canvas.clipRect(bounds);
        Rect src = new Rect();
        int pieces = 0;
        for (int j = 0; j < ys.length && pieces < MAX_TILES; j += 5) {
            for (int i = 0; i < xs.length && pieces < MAX_TILES; i += 5, pieces++) {
                src.set(xs[i], ys[j], xs[i + 1], ys[j + 1]);
                dst.set(xs[i + 2], ys[j + 2], xs[i + 3], ys[j + 3]);
                boolean flipX = xs[i + 4] != 0, flipY = ys[j + 4] != 0;
                if (flipX || flipY) {
                    canvas.save();
                    canvas.scale(flipX ? -1 : 1, flipY ? -1 : 1, dst.centerX(), dst.centerY());
                    drawPiece(canvas, src, dst);
                    canvas.restore();
                } else {
                    drawPiece(canvas, src, dst);
                }
            }
        }
        canvas.restore();
    }

    /**
     * The pieces along one axis from start to end, five ints each: source from, source to,
     * destination from, destination to, mirrored (0 or 1). tile is the copy's drawn size, size
     * the bitmap's in pixels. CLAMP (and null) is one copy plus its last pixel row or column
     * stretched to the end.
     */
    private static int[] spans(Shader.TileMode mode, int start, int end, int tile, int size) {
        if (mode == Shader.TileMode.REPEAT || mode == Shader.TileMode.MIRROR) {
            int n = Math.max(1, Math.min(MAX_TILES, (end - start + tile - 1) / tile));
            int[] out = new int[n * 5];
            for (int k = 0; k < n; k++) {
                int at = start + k * tile;
                boolean mirrored = mode == Shader.TileMode.MIRROR && (k & 1) == 1;
                out[k * 5] = 0;
                out[k * 5 + 1] = size;
                out[k * 5 + 2] = at;
                out[k * 5 + 3] = at + tile;
                out[k * 5 + 4] = mirrored ? 1 : 0;
            }
            return out;
        }
        if (mode == Shader.TileMode.DECAL || start + tile >= end) {
            return new int[] {0, size, start, start + tile, 0};  // DECAL: transparent past the copy
        }
        return new int[] {0, size, start, start + tile, 0, size - 1, size, start + tile, end, 0};
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        targetDensity = r.getDisplayMetrics().densityDpi;
        int[] ids = {Attrs.src, Attrs.tint, Attrs.tileMode, Attrs.alpha, Attrs.tileModeX, Attrs.tileModeY};  // sorted
        TypedArray a = obtain(r, theme, attrs, ids);
        Drawable src = a.getDrawable(0);
        if (src instanceof BitmapDrawable) {
            bitmap = ((BitmapDrawable) src).bitmap;
        }
        ColorStateList t = a.getColorStateList(1);
        if (t != null) {
            setTintList(t);
        }
        // android:tileMode is -1 (disabled), 0 clamp, 1 repeat, 2 mirror; tileModeX/Y override it per axis.
        Shader.TileMode both = tileModeOf(a.getInt(2, -1));
        setAlpha(Math.round(a.getFloat(3, 1f) * 255));
        Shader.TileMode x = a.hasValue(4) ? tileModeOf(a.getInt(4, -1)) : both;
        Shader.TileMode y = a.hasValue(5) ? tileModeOf(a.getInt(5, -1)) : both;
        setTileModeXY(x, y);
        skipChildren(parser);
    }

    private static Shader.TileMode tileModeOf(int value) {
        switch (value) {
            case 0: return Shader.TileMode.CLAMP;
            case 1: return Shader.TileMode.REPEAT;
            case 2: return Shader.TileMode.MIRROR;
            default: return null;
        }
    }

    @Override
    public ConstantState getConstantState() {
        final Bitmap b = bitmap;
        final int density = targetDensity;
        final ColorStateList t = tint;
        final Shader.TileMode tx = tileModeX, ty = tileModeY;
        return new ConstantState() {
            @Override
            public Drawable newDrawable() {
                BitmapDrawable d = new BitmapDrawable();
                d.bitmap = b;
                d.targetDensity = density;
                d.tileModeX = tx;
                d.tileModeY = ty;
                if (t != null) d.setTintList(t);
                return d;
            }
        };
    }

    /** Bitmaps may be transparent anywhere, so they cast no shadow. */
    @Override
    public void getOutline(android.graphics.Outline outline) {
        outline.setEmpty();
    }
}
