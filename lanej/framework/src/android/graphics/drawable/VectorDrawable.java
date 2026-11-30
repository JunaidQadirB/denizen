package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.util.Log;
import android.util.PathParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * A &lt;vector&gt; drawable: groups (rotation, pivot, scale, translation),
 * paths (fill and stroke colors or color state lists, alphas, width, cap,
 * join, miter, fill type) and clip paths, scaled from the viewport to the
 * bounds, with android:tint and android:alpha. Gradient fills draw with no
 * fill; trimmed paths draw whole unless fully trimmed away.
 */
public class VectorDrawable extends Drawable {
    private static final int[] ROOT_ATTRS = sorted(Attrs.name, Attrs.tint, Attrs.height, Attrs.width,
            Attrs.alpha, Attrs.autoMirrored, Attrs.viewportWidth, Attrs.viewportHeight, Attrs.tintMode);
    private static final int[] GROUP_ATTRS = sorted(Attrs.name, Attrs.pivotX, Attrs.pivotY, Attrs.scaleX,
            Attrs.scaleY, Attrs.rotation, Attrs.translateX, Attrs.translateY);
    private static final int[] PATH_ATTRS = sorted(Attrs.name, Attrs.fillColor, Attrs.pathData,
            Attrs.strokeColor, Attrs.strokeWidth, Attrs.fillAlpha, Attrs.strokeAlpha, Attrs.fillType,
            Attrs.strokeLineCap, Attrs.strokeLineJoin, Attrs.strokeMiterLimit, Attrs.trimPathStart,
            Attrs.trimPathEnd, Attrs.trimPathOffset);
    private static final int[] CLIP_ATTRS = sorted(Attrs.name, Attrs.pathData);

    static int[] sorted(int... ids) {
        int[] c = ids.clone();
        java.util.Arrays.sort(c);
        return c;
    }

    /** A node of the vector tree. */
    abstract static class Node {
        abstract void draw(Canvas canvas, VectorDrawable root, int[] state);
        abstract boolean isStateful();
    }

    static final class Group extends Node {
        String name;
        float rotation, pivotX, pivotY, scaleX = 1, scaleY = 1, translateX, translateY;
        final List<Node> children = new ArrayList<>();

        Matrix localMatrix() {
            Matrix m = new Matrix();
            m.postTranslate(-pivotX, -pivotY);
            m.postScale(scaleX, scaleY);
            m.postRotate(rotation, 0, 0);
            m.postTranslate(translateX + pivotX, translateY + pivotY);
            return m;
        }

        @Override
        void draw(Canvas canvas, VectorDrawable root, int[] state) {
            canvas.save();
            canvas.concat(localMatrix());
            for (Node n : children) n.draw(canvas, root, state);
            canvas.restore();
        }

        @Override
        boolean isStateful() {
            for (Node n : children) if (n.isStateful()) return true;
            return false;
        }
    }

    static final class ClipPath extends Node {
        Path path;

        @Override
        void draw(Canvas canvas, VectorDrawable root, int[] state) {
            if (path != null) canvas.clipPath(path);
        }

        @Override
        boolean isStateful() { return false; }
    }

    static final class FullPath extends Node {
        String name;
        Path path;
        ColorStateList fill;
        ColorStateList stroke;
        float strokeWidth;
        float fillAlpha = 1;
        float strokeAlpha = 1;
        int fillType;
        int cap;
        int join;
        float miter = 4;
        float trimStart;
        float trimEnd = 1;

        @Override
        void draw(Canvas canvas, VectorDrawable root, int[] state) {
            if (path == null || trimEnd - trimStart <= 0) return;
            path.setFillType(fillType == 1 ? Path.FillType.EVEN_ODD : Path.FillType.WINDING);
            Paint p = root.mPaint;
            if (fill != null) {
                int c = fill.getColorForState(state, fill.getDefaultColor());
                if ((c >>> 24) != 0) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(root.finalColor(c, fillAlpha));
                    canvas.drawPath(path, p);
                }
            }
            if (stroke != null && strokeWidth > 0) {
                int c = stroke.getColorForState(state, stroke.getDefaultColor());
                if ((c >>> 24) != 0) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(strokeWidth);
                    p.setStrokeCap(Paint.Cap.values()[Math.min(2, Math.max(0, cap))]);
                    p.setStrokeJoin(Paint.Join.values()[Math.min(2, Math.max(0, join))]);
                    p.setStrokeMiter(miter);
                    p.setColor(root.finalColor(c, strokeAlpha));
                    canvas.drawPath(path, p);
                }
            }
        }

        @Override
        boolean isStateful() {
            return (fill != null && fill.isStateful()) || (stroke != null && stroke.isStateful());
        }
    }

    private Group mRoot = new Group();
    private int mWidth = -1;
    private int mHeight = -1;
    private float mViewportWidth;
    private float mViewportHeight;
    private ColorStateList mTint;
    private int mTintColor;
    private float mAlpha = 1;
    final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public VectorDrawable() {}

    @Override public int getIntrinsicWidth() { return mWidth; }
    @Override public int getIntrinsicHeight() { return mHeight; }

    @Override
    public void setTintList(ColorStateList tint) {
        if (sameTint(mTint, tint)) return;
        mTint = tint;
        updateTint(getState());
        invalidateSelf();
    }

    private boolean updateTint(int[] state) {
        int c = mTint == null ? 0 : mTint.getColorForState(state, mTint.getDefaultColor());
        boolean changed = c != mTintColor;
        mTintColor = c;
        return changed;
    }

    @Override
    public boolean isStateful() {
        return (mTint != null && mTint.isStateful()) || mRoot.isStateful();
    }

    @Override
    protected boolean onStateChange(int[] state) {
        return updateTint(state) | mRoot.isStateful();
    }

    @Override
    public int getAlpha() { return Math.round(mAlpha * 255); }

    @Override
    public void setAlpha(int alpha) {
        mAlpha = alpha / 255f;
        invalidateSelf();
    }

    /** A path color with its alpha, the root alpha and (as SRC_IN) the tint applied. */
    int finalColor(int color, float pathAlpha) {
        float a = (color >>> 24) / 255f * pathAlpha * mAlpha;
        int rgb = color & 0x00FFFFFF;
        if (mTint != null) {
            a *= (mTintColor >>> 24) / 255f;
            rgb = mTintColor & 0x00FFFFFF;
        }
        return (Math.round(Math.max(0, Math.min(1, a)) * 255) << 24) | rgb;
    }

    @Override
    public void draw(Canvas canvas) {
        android.graphics.Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0 || mViewportWidth <= 0 || mViewportHeight <= 0) return;
        canvas.save();
        canvas.translate(b.left, b.top);
        canvas.clipRect(0, 0, b.width(), b.height());
        canvas.scale(b.width() / mViewportWidth, b.height() / mViewportHeight);
        mRoot.draw(canvas, this, getState());
        canvas.restore();
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, ROOT_ATTRS);
        mWidth = a.getDimensionPixelSizeAttr(Attrs.width, -1);
        mHeight = a.getDimensionPixelSizeAttr(Attrs.height, -1);
        mViewportWidth = a.getFloatAttr(Attrs.viewportWidth, 0);
        mViewportHeight = a.getFloatAttr(Attrs.viewportHeight, 0);
        mAlpha = a.getFloatAttr(Attrs.alpha, 1);
        ColorStateList tint = a.hasAttr(Attrs.tint) ? safeColors(a, Attrs.tint) : null;
        a.recycle();
        if (mViewportWidth <= 0 || mViewportHeight <= 0) {
            throw new XmlPullParserException("<vector> requires viewportWidth and viewportHeight > 0");
        }
        if (tint != null) setTintList(tint);

        List<Group> stack = new ArrayList<>();
        stack.add(mRoot);
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            Group parent = stack.get(stack.size() - 1);
            if (type == XmlPullParser.START_TAG) {
                switch (parser.getName()) {
                    case "group": {
                        Group g = new Group();
                        TypedArray ga = obtain(r, theme, attrs, GROUP_ATTRS);
                        g.name = ga.getStringAttr(Attrs.name);
                        g.rotation = ga.getFloatAttr(Attrs.rotation, 0);
                        g.pivotX = ga.getFloatAttr(Attrs.pivotX, 0);
                        g.pivotY = ga.getFloatAttr(Attrs.pivotY, 0);
                        g.scaleX = ga.getFloatAttr(Attrs.scaleX, 1);
                        g.scaleY = ga.getFloatAttr(Attrs.scaleY, 1);
                        g.translateX = ga.getFloatAttr(Attrs.translateX, 0);
                        g.translateY = ga.getFloatAttr(Attrs.translateY, 0);
                        ga.recycle();
                        parent.children.add(g);
                        stack.add(g);
                        break;
                    }
                    case "path": {
                        FullPath p = new FullPath();
                        TypedArray pa = obtain(r, theme, attrs, PATH_ATTRS);
                        p.name = pa.getStringAttr(Attrs.name);
                        String data = pa.getStringAttr(Attrs.pathData);
                        p.path = data == null ? null : PathParser.createPathFromPathData(data);
                        p.fill = pa.hasAttr(Attrs.fillColor) ? safeColors(pa, Attrs.fillColor) : null;
                        p.stroke = pa.hasAttr(Attrs.strokeColor) ? safeColors(pa, Attrs.strokeColor) : null;
                        p.strokeWidth = pa.getFloatAttr(Attrs.strokeWidth, 0);
                        p.fillAlpha = pa.getFloatAttr(Attrs.fillAlpha, 1);
                        p.strokeAlpha = pa.getFloatAttr(Attrs.strokeAlpha, 1);
                        p.fillType = pa.getIntAttr(Attrs.fillType, 0);
                        p.cap = pa.getIntAttr(Attrs.strokeLineCap, 0);
                        p.join = pa.getIntAttr(Attrs.strokeLineJoin, 0);
                        p.miter = pa.getFloatAttr(Attrs.strokeMiterLimit, 4);
                        p.trimStart = pa.getFloatAttr(Attrs.trimPathStart, 0);
                        p.trimEnd = pa.getFloatAttr(Attrs.trimPathEnd, 1);
                        pa.recycle();
                        parent.children.add(p);
                        break;
                    }
                    case "clip-path": {
                        ClipPath c = new ClipPath();
                        TypedArray ca = obtain(r, theme, attrs, CLIP_ATTRS);
                        String data = ca.getStringAttr(Attrs.pathData);
                        ca.recycle();
                        c.path = data == null ? null : PathParser.createPathFromPathData(data);
                        parent.children.add(c);
                        break;
                    }
                    default:
                        break;
                }
            } else if (type == XmlPullParser.END_TAG && "group".equals(parser.getName())) {
                stack.remove(stack.size() - 1);
            }
        }
    }

    /** A color attribute as a state list; a gradient (complex color) gives null, logged once. */
    private static ColorStateList safeColors(TypedArray a, int attr) {
        try {
            return a.getColorStateListAttr(attr);
        } catch (RuntimeException e) {
            synchronized (VectorDrawable.class) {
                if (!sWarnedGradient) {
                    sWarnedGradient = true;
                    Log.w("VectorDrawable", "gradient colors in vectors are not supported yet: " + e.getMessage());
                }
            }
            return null;
        }
    }

    private static boolean sWarnedGradient;

    /** Finds a group or path by android:name (AnimatedVectorDrawable targets). */
    Object findNamed(String name) {
        return findNamed(mRoot, name);
    }

    private static Object findNamed(Group g, String name) {
        if (name.equals(g.name)) return g;
        for (Node n : g.children) {
            if (n instanceof FullPath && name.equals(((FullPath) n).name)) return n;
            if (n instanceof Group) {
                Object o = findNamed((Group) n, name);
                if (o != null) return o;
            }
        }
        return null;
    }

    @Override
    public ConstantState getConstantState() {
        return null;  // each inflation is its own tree; Resources does not cache XML drawables
    }
}
