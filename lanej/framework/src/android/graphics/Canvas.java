package android.graphics;

/**
 * A drawing surface backed by a Core Graphics context owned by the window.
 * Coordinates are Android pixels, top-left origin, y down; the launcher maps
 * them onto points (one point is density/160 pixels). translate(), scale()
 * and save()/restore() map onto the CGContext's transform stack.
 *
 * Shapes drawn with a plain color go straight to Core Graphics. A paint with a shader, a
 * non-default blend mode or a dash pattern is drawn by clipping to the shape (or to its
 * stroke outline) and filling the clip, inside a saved graphics state.
 */
public class Canvas {
    private long context;  // CGContextRef, valid only during a draw pass
    private int saveCount;
    /** layers[n]: the save that took the count to n+1 opened a transparency layer. */
    private boolean[] layers = new boolean[16];
    /** The transform when this canvas was made: getMatrix/setMatrix are relative to it. */
    private final float[] baseCtm = new float[6];
    private DrawFilter drawFilter;
    private Bitmap mBitmap;

    /** A canvas drawing into a mutable bitmap. */
    public Canvas(Bitmap bitmap) {
        attach(bitmap);
    }

    /**
     * A canvas with nothing to draw into until setBitmap. Subclasses that forward every call
     * to another canvas (Compose's text canvas) start here, so this calls nothing overridable.
     */
    public Canvas() {
        attach(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888));
    }

    private int mBitmapWidth;
    private int mBitmapHeight;

    public void setBitmap(Bitmap bitmap) {
        attach(bitmap);
    }

    private void attach(Bitmap bitmap) {
        if (bitmap == null) return;
        mBitmap = bitmap;
        context = bitmap.contextHandle();
        mBitmapWidth = bitmap.getWidth();
        mBitmapHeight = bitmap.getHeight();
        saveCount = 0;
        nativeGetCTM(context, baseCtm);
    }

    public int getWidth() { return mBitmapWidth; }
    public int getHeight() { return mBitmapHeight; }
    public boolean isHardwareAccelerated() { return false; }
    public boolean isOpaque() { return false; }
    public void setDensity(int density) {}
    public int getDensity() { return 0; }
    public int getMaximumBitmapWidth() { return 32766; }
    public int getMaximumBitmapHeight() { return 32766; }
    public DrawFilter getDrawFilter() { return drawFilter; }
    public void setDrawFilter(DrawFilter filter) { drawFilter = filter; }
    /** Z reordering for elevated children: hardware rendering only. */
    public void enableZ() {}
    public void disableZ() {}

    /** @hide Created by ViewRootImpl for one draw pass. */
    public Canvas(long cgContext) {
        this.context = cgContext;
        nativeGetCTM(context, baseCtm);
    }

    // ---- state ----

    public int save() {
        nativeSave(context);
        markLayer(false);
        return ++saveCount;
    }

    public int save(int saveFlags) { return save(); }

    private void markLayer(boolean layer) {
        if (saveCount >= layers.length) layers = java.util.Arrays.copyOf(layers, layers.length * 2);
        layers[saveCount] = layer;
    }

    public void restore() {
        if (saveCount == 0) {
            throw new IllegalStateException("Underflow in restore");
        }
        saveCount--;
        if (layers[saveCount]) nativeEndLayer(context);
        else nativeRestore(context);
    }

    public int getSaveCount() { return saveCount; }

    public void restoreToCount(int count) {
        while (saveCount > Math.max(0, count - 1)) {
            restore();
        }
    }

    /** @hide Draws what follows, up to endAlphaLayer, as one group at the given opacity. */
    public void beginAlphaLayer(float alpha) {
        nativeBeginLayer(context, alpha);
    }

    /** @hide */
    public void endAlphaLayer() {
        nativeEndLayer(context);
    }

    /**
     * Draws what follows, up to the matching restore, into an offscreen group that is then
     * composited at alpha/255 (a paint's alpha for saveLayer), clipped to the bounds.
     */
    public int saveLayerAlpha(float left, float top, float right, float bottom, int alpha) {
        nativeBeginLayer(context, Math.max(0, Math.min(255, alpha)) / 255f);
        markLayer(true);
        saveCount++;
        nativeClipRect(context, left, top, right, bottom);
        return saveCount;
    }

    public int saveLayerAlpha(float left, float top, float right, float bottom, int alpha, int saveFlags) {
        return saveLayerAlpha(left, top, right, bottom, alpha);
    }

    public int saveLayerAlpha(RectF bounds, int alpha) {
        return bounds == null ? saveLayerAlphaUnbounded(alpha) : saveLayerAlpha(bounds.left, bounds.top, bounds.right, bounds.bottom, alpha);
    }

    public int saveLayerAlpha(RectF bounds, int alpha, int saveFlags) { return saveLayerAlpha(bounds, alpha); }

    private int saveLayerAlphaUnbounded(int alpha) {
        nativeBeginLayer(context, Math.max(0, Math.min(255, alpha)) / 255f);
        markLayer(true);
        return ++saveCount;
    }

    public int saveLayer(float left, float top, float right, float bottom, Paint paint) {
        return saveLayerAlpha(left, top, right, bottom, paint == null ? 255 : paint.getAlpha());
    }

    public int saveLayer(float left, float top, float right, float bottom, Paint paint, int saveFlags) {
        return saveLayer(left, top, right, bottom, paint);
    }

    public int saveLayer(RectF bounds, Paint paint) {
        int alpha = paint == null ? 255 : paint.getAlpha();
        return bounds == null ? saveLayerAlphaUnbounded(alpha) : saveLayerAlpha(bounds.left, bounds.top, bounds.right, bounds.bottom, alpha);
    }

    public int saveLayer(RectF bounds, Paint paint, int saveFlags) { return saveLayer(bounds, paint); }

    // ---- transform ----

    public void translate(float dx, float dy) {
        nativeTranslate(context, dx, dy);
    }

    public void scale(float sx, float sy) {
        nativeScale(context, sx, sy);
    }

    public void scale(float sx, float sy, float px, float py) {
        translate(px, py);
        scale(sx, sy);
        translate(-px, -py);
    }

    public void rotate(float degrees) {
        nativeRotate(context, (float) Math.toRadians(degrees));
    }

    public void rotate(float degrees, float px, float py) {
        translate(px, py);
        rotate(degrees);
        translate(-px, -py);
    }

    public void skew(float sx, float sy) {
        nativeConcat(context, 1, sy, sx, 1, 0, 0);
    }

    /** Applies matrix's affine part to the current transform. */
    public void concat(Matrix matrix) {
        if (matrix == null || matrix.isIdentity()) return;
        float[] v = matrix.v;
        nativeConcat(context, v[Matrix.MSCALE_X], v[Matrix.MSKEW_Y], v[Matrix.MSKEW_X],
                v[Matrix.MSCALE_Y], v[Matrix.MTRANS_X], v[Matrix.MTRANS_Y]);
    }

    // Affine transforms as Core Graphics stores them, [a b c d tx ty], applied to row vectors:
    // the CTM is M x base, so M = CTM x base^-1 and setting M concats M x base x CTM^-1.
    private static float[] mul(float[] p, float[] q) {
        return new float[] {
            p[0] * q[0] + p[1] * q[2], p[0] * q[1] + p[1] * q[3],
            p[2] * q[0] + p[3] * q[2], p[2] * q[1] + p[3] * q[3],
            p[4] * q[0] + p[5] * q[2] + q[4], p[4] * q[1] + p[5] * q[3] + q[5],
        };
    }

    private static float[] inverse(float[] m) {
        float det = m[0] * m[3] - m[1] * m[2];
        if (det == 0) return new float[] {1, 0, 0, 1, 0, 0};
        float a = m[3] / det, b = -m[1] / det, c = -m[2] / det, d = m[0] / det;
        return new float[] {a, b, c, d, -(m[4] * a + m[5] * c), -(m[4] * b + m[5] * d)};
    }

    public void getMatrix(Matrix ctm) {
        float[] cur = new float[6];
        nativeGetCTM(context, cur);
        float[] m = mul(cur, inverse(baseCtm));
        ctm.setValues(new float[] {m[0], m[2], m[4], m[1], m[3], m[5], 0, 0, 1});
    }

    public final Matrix getMatrix() {
        Matrix m = new Matrix();
        getMatrix(m);
        return m;
    }

    public void setMatrix(Matrix matrix) {
        float[] m = {1, 0, 0, 1, 0, 0};
        if (matrix != null) {
            float[] v = matrix.v;
            m = new float[] {v[Matrix.MSCALE_X], v[Matrix.MSKEW_Y], v[Matrix.MSKEW_X], v[Matrix.MSCALE_Y],
                v[Matrix.MTRANS_X], v[Matrix.MTRANS_Y]};
        }
        float[] cur = new float[6];
        nativeGetCTM(context, cur);
        float[] x = mul(mul(m, baseCtm), inverse(cur));
        nativeConcat(context, x[0], x[1], x[2], x[3], x[4], x[5]);
    }

    // ---- clip ----

    public boolean clipPath(Path path) {
        nativeClipPath(context, path.verbArray(), path.pointArray(), fillTypeCode(path));
        return true;
    }

    public boolean clipPath(Path path, Region.Op op) {
        if (op == Region.Op.DIFFERENCE) return clipOutPath(path);
        return clipPath(path);  // other ops beyond INTERSECT aren't allowed since API 28
    }

    public boolean clipOutPath(Path path) {
        Path out = new Path();
        out.addRect(-1e7f, -1e7f, 1e7f, 1e7f, Path.Direction.CW);
        out.addPath(path);
        nativeClipPath(context, out.verbArray(), out.pointArray(), 1);
        return true;
    }

    public boolean clipOutRect(float left, float top, float right, float bottom) {
        Path p = new Path();
        p.addRect(left, top, right, bottom, Path.Direction.CW);
        return clipOutPath(p);
    }

    public boolean clipOutRect(int left, int top, int right, int bottom) {
        return clipOutRect((float) left, (float) top, (float) right, (float) bottom);
    }

    public boolean clipOutRect(RectF r) { return clipOutRect(r.left, r.top, r.right, r.bottom); }
    public boolean clipOutRect(Rect r) { return clipOutRect(r.left, r.top, r.right, r.bottom); }

    private static int fillTypeCode(Path path) {
        Path.FillType t = path.getFillType();
        return t == Path.FillType.EVEN_ODD || t == Path.FillType.INVERSE_EVEN_ODD ? 1 : 0;
    }

    public boolean clipRect(float left, float top, float right, float bottom) {
        nativeClipRect(context, left, top, right, bottom);
        return true;
    }

    public boolean clipRect(float left, float top, float right, float bottom, Region.Op op) {
        if (op == Region.Op.DIFFERENCE) return clipOutRect(left, top, right, bottom);
        return clipRect(left, top, right, bottom);
    }

    public boolean clipRect(int left, int top, int right, int bottom) {
        return clipRect((float) left, (float) top, (float) right, (float) bottom);
    }

    public boolean clipRect(RectF r) {
        return clipRect(r.left, r.top, r.right, r.bottom);
    }

    public boolean clipRect(Rect r) {
        return clipRect(r.left, r.top, r.right, r.bottom);
    }

    public boolean clipRect(RectF r, Region.Op op) { return clipRect(r.left, r.top, r.right, r.bottom, op); }
    public boolean clipRect(Rect r, Region.Op op) { return clipRect(r.left, r.top, r.right, r.bottom, op); }

    // ---- fills ----

    /**
     * Fills the clip with color, composited by mode. CLEAR makes the pixels transparent: native
     * overlays (WebView) use it to open a hole in the window's tiles for the NSView behind them.
     */
    public void drawColor(int color, PorterDuff.Mode mode) {
        nativeDrawColorMode(context, color, mode.ordinal());
    }

    public void drawColor(int color) {
        nativeDrawColor(context, color);
    }

    public void drawColor(int color, BlendMode mode) { drawColor(color, mode.toPorterDuffMode()); }
    public void drawColor(long color) { drawColor(Color.toArgb(color)); }
    public void drawColor(long color, BlendMode mode) { drawColor(Color.toArgb(color), mode); }
    public void drawARGB(int a, int r, int g, int b) { drawColor(Color.argb(a, r, g, b)); }
    public void drawRGB(int r, int g, int b) { drawColor(Color.rgb(r, g, b)); }

    /** Fills the whole clip with the paint (its color, or its shader). */
    public void drawPaint(Paint paint) {
        if (paint.getShader() == null) {
            drawColor(paint.effectiveColor(), paint.compositeMode());
            return;
        }
        nativeSave(context);
        if (paint.compositeMode() != PorterDuff.Mode.SRC_OVER) nativeSetBlendMode(context, paint.compositeMode().ordinal());
        nativeSetAlpha(context, paint.getAlpha() / 255f);
        paint.getShader().fillWithLocalMatrix(this);
        nativeRestore(context);
    }

    // ---- shapes ----

    private static boolean plain(Paint paint) {
        return paint.getShader() == null && paint.compositeMode() == PorterDuff.Mode.SRC_OVER
                && !(paint.getPathEffect() instanceof DashPathEffect && paint.getStyle() != Paint.Style.FILL);
    }

    public void drawPath(Path path, Paint paint) {
        if (path.isEmpty()) return;
        if (plain(paint)) {
            nativeDrawPath(context, path.verbArray(), path.pointArray(), fillTypeCode(path),
                    paint.effectiveColor(), styleOf(paint), paint.getStrokeWidth(), paint.getStrokeCap().ordinal(),
                    paint.getStrokeJoin().ordinal(), paint.getStrokeMiter());
            return;
        }
        drawShaded(path, paint);
    }

    /** A shape with a shader, blend mode or dashes: clip to it (or its stroke) and fill the clip. */
    private void drawShaded(Path path, Paint paint) {
        int[] verbs = path.verbArray();
        float[] points = path.pointArray();
        int style = styleOf(paint);
        nativeSave(context);
        PorterDuff.Mode mode = paint.compositeMode();
        if (mode != PorterDuff.Mode.SRC_OVER) nativeSetBlendMode(context, mode.ordinal());
        if (paint.getPathEffect() instanceof DashPathEffect && style != 0) {
            DashPathEffect dash = (DashPathEffect) paint.getPathEffect();
            nativeSetLineDash(context, dash.mIntervals, dash.mPhase);
        }
        Shader shader = paint.getShader();
        if (shader == null) {
            nativeDrawPath(context, verbs, points, fillTypeCode(path), paint.effectiveColor(), style,
                    paint.getStrokeWidth(), paint.getStrokeCap().ordinal(), paint.getStrokeJoin().ordinal(),
                    paint.getStrokeMiter());
        } else {
            nativeSetAlpha(context, paint.getAlpha() / 255f);
            if (style != 1) {  // fill
                nativeSave(context);
                nativeClipPath(context, verbs, points, fillTypeCode(path));
                shader.fillWithLocalMatrix(this);
                nativeRestore(context);
            }
            if (style != 0) {  // stroke
                nativeSave(context);
                nativeClipStroke(context, verbs, points, paint.getStrokeWidth(), paint.getStrokeCap().ordinal(),
                        paint.getStrokeJoin().ordinal(), paint.getStrokeMiter());
                shader.fillWithLocalMatrix(this);
                nativeRestore(context);
            }
        }
        nativeRestore(context);
    }

    public void drawRect(float left, float top, float right, float bottom, Paint paint) {
        if (plain(paint) && paint.getStyle() != Paint.Style.FILL_AND_STROKE) {
            nativeDrawRoundRect(context, left, top, right, bottom, 0, 0, paint.effectiveColor(),
                    styleCode(paint), paint.getStrokeWidth());
            return;
        }
        Path p = new Path();
        p.addRect(left, top, right, bottom, Path.Direction.CW);
        drawPath(p, paint);
    }

    public void drawRect(Rect r, Paint paint) {
        drawRect(r.left, r.top, r.right, r.bottom, paint);
    }

    public void drawRect(RectF r, Paint paint) {
        drawRect(r.left, r.top, r.right, r.bottom, paint);
    }

    public void drawRoundRect(RectF r, float rx, float ry, Paint paint) {
        drawRoundRect(r.left, r.top, r.right, r.bottom, rx, ry, paint);
    }

    public void drawRoundRect(float left, float top, float right, float bottom, float rx, float ry,
            Paint paint) {
        if (plain(paint) && paint.getStyle() != Paint.Style.FILL_AND_STROKE) {
            nativeDrawRoundRect(context, left, top, right, bottom, rx, ry, paint.effectiveColor(),
                    styleCode(paint), paint.getStrokeWidth());
            return;
        }
        Path p = new Path();
        p.addRoundRect(left, top, right, bottom, rx, ry, Path.Direction.CW);
        drawPath(p, paint);
    }

    public void drawDoubleRoundRect(RectF outer, float outerRx, float outerRy, RectF inner, float innerRx, float innerRy,
            Paint paint) {
        Path p = new Path();
        p.addRoundRect(outer, outerRx, outerRy, Path.Direction.CW);
        p.addRoundRect(inner, innerRx, innerRy, Path.Direction.CCW);
        p.setFillType(Path.FillType.EVEN_ODD);
        drawPath(p, paint);
    }

    public void drawDoubleRoundRect(RectF outer, float[] outerRadii, RectF inner, float[] innerRadii, Paint paint) {
        Path p = new Path();
        p.addRoundRect(outer, outerRadii, Path.Direction.CW);
        p.addRoundRect(inner, innerRadii, Path.Direction.CCW);
        p.setFillType(Path.FillType.EVEN_ODD);
        drawPath(p, paint);
    }

    public void drawOval(RectF r, Paint paint) {
        drawOval(r.left, r.top, r.right, r.bottom, paint);
    }

    public void drawOval(float left, float top, float right, float bottom, Paint paint) {
        if (plain(paint) && paint.getStyle() != Paint.Style.FILL_AND_STROKE) {
            nativeDrawOval(context, left, top, right, bottom, paint.effectiveColor(), styleCode(paint),
                    paint.getStrokeWidth());
            return;
        }
        Path p = new Path();
        p.addOval(left, top, right, bottom, Path.Direction.CW);
        drawPath(p, paint);
    }

    public void drawCircle(float cx, float cy, float radius, Paint paint) {
        drawOval(cx - radius, cy - radius, cx + radius, cy + radius, paint);
    }

    /** An arc of the oval; with useCenter, a wedge to the center. */
    public void drawArc(float left, float top, float right, float bottom, float startAngle, float sweepAngle,
            boolean useCenter, Paint paint) {
        if (sweepAngle == 0) return;
        Path p = new Path();
        if (Math.abs(sweepAngle) >= 360f && !useCenter) {
            p.addOval(left, top, right, bottom, Path.Direction.CW);
        } else {
            if (useCenter) p.moveTo((left + right) / 2, (top + bottom) / 2);
            p.arcTo(left, top, right, bottom, startAngle, sweepAngle, !useCenter);
            if (useCenter) p.close();
        }
        drawPath(p, paint);
    }

    public void drawArc(RectF oval, float startAngle, float sweepAngle, boolean useCenter, Paint paint) {
        drawArc(oval.left, oval.top, oval.right, oval.bottom, startAngle, sweepAngle, useCenter, paint);
    }

    public void drawLine(float startX, float startY, float stopX, float stopY, Paint paint) {
        if (plain(paint) && paint.getStrokeCap() == Paint.Cap.BUTT) {
            nativeDrawLine(context, startX, startY, stopX, stopY, paint.effectiveColor(),
                    Math.max(1f, paint.getStrokeWidth()));
            return;
        }
        Path p = new Path();
        p.moveTo(startX, startY);
        p.lineTo(stopX, stopY);
        drawPath(p, strokeOf(paint));
    }

    /** Lines between each pair of points in pts: (x0,y0)-(x1,y1), (x2,y2)-(x3,y3), ... */
    public void drawLines(float[] pts, int offset, int count, Paint paint) {
        Path p = new Path();
        for (int i = offset; i + 3 < offset + count; i += 4) {
            p.moveTo(pts[i], pts[i + 1]);
            p.lineTo(pts[i + 2], pts[i + 3]);
        }
        drawPath(p, strokeOf(paint));
    }

    public void drawLines(float[] pts, Paint paint) { drawLines(pts, 0, pts.length, paint); }

    /** Points as squares (or circles, with a round cap) of the stroke width. */
    public void drawPoints(float[] pts, int offset, int count, Paint paint) {
        float w = Math.max(1f, paint.getStrokeWidth()), h = w / 2;
        Path p = new Path();
        for (int i = offset; i + 1 < offset + count; i += 2) {
            if (paint.getStrokeCap() == Paint.Cap.ROUND) p.addCircle(pts[i], pts[i + 1], h, Path.Direction.CW);
            else p.addRect(pts[i] - h, pts[i + 1] - h, pts[i] + h, pts[i + 1] + h, Path.Direction.CW);
        }
        Paint fill = new Paint(paint);
        fill.setStyle(Paint.Style.FILL);
        drawPath(p, fill);
    }

    public void drawPoints(float[] pts, Paint paint) { drawPoints(pts, 0, pts.length, paint); }
    public void drawPoint(float x, float y, Paint paint) { drawPoints(new float[] {x, y}, 0, 2, paint); }

    /** How drawVertices treats its vertex list. */
    public enum VertexMode { TRIANGLES, TRIANGLE_STRIP, TRIANGLE_FAN }

    /** Triangles filled with the paint (per-vertex colors and textures are not interpolated). */
    public void drawVertices(VertexMode mode, int vertexCount, float[] verts, int vertOffset, float[] texs,
            int texOffset, int[] colors, int colorOffset, short[] indices, int indexOffset, int indexCount, Paint paint) {
        int n = indices != null ? indexCount : vertexCount / 2;
        Path p = new Path();
        for (int t = 0; ; t++) {
            int a, b, c;
            if (mode == VertexMode.TRIANGLES) { a = 3 * t; b = a + 1; c = a + 2; }
            else if (mode == VertexMode.TRIANGLE_STRIP) { a = t; b = t + 1; c = t + 2; }
            else { a = 0; b = t + 1; c = t + 2; }
            if (c >= n) break;
            float[] xy = new float[6];
            int[] idx = {a, b, c};
            for (int k = 0; k < 3; k++) {
                int v = indices != null ? indices[indexOffset + idx[k]] : idx[k];
                xy[2 * k] = verts[vertOffset + 2 * v];
                xy[2 * k + 1] = verts[vertOffset + 2 * v + 1];
            }
            p.moveTo(xy[0], xy[1]);
            p.lineTo(xy[2], xy[3]);
            p.lineTo(xy[4], xy[5]);
            p.close();
        }
        Paint fill = new Paint(paint);
        fill.setStyle(Paint.Style.FILL);
        if (colors != null && colors.length > colorOffset && paint.getShader() == null) fill.setColor(colors[colorOffset]);
        drawPath(p, fill);
    }

    private static Paint strokeOf(Paint paint) {
        if (paint.getStyle() == Paint.Style.STROKE) return paint;
        Paint s = new Paint(paint);
        s.setStyle(Paint.Style.STROKE);
        return s;
    }

    // ---- text ----

    /** Draws text with its baseline at y, aligned at x by the paint's text alignment. */
    public void drawText(String text, float x, float y, Paint paint) {
        if (paint.getTextAlign() != Paint.Align.LEFT) {
            float w = paint.measureText(text);
            x -= paint.getTextAlign() == Paint.Align.CENTER ? w / 2 : w;
        }
        int color = paint.getShader() != null
                ? (paint.getShader().representativeColor() & 0x00FFFFFF) | (paint.getAlpha() << 24)
                : paint.effectiveColor();
        nativeDrawText(context, text, x, y, paint.getTextSize(), paint.getTypefaceStyle(), color);
    }

    public void drawText(CharSequence text, int start, int end, float x, float y, Paint paint) {
        drawText(text.subSequence(start, end).toString(), x, y, paint);
    }

    public void drawText(String text, int start, int end, float x, float y, Paint paint) {
        drawText(text.substring(start, end), x, y, paint);
    }

    public void drawText(char[] text, int index, int count, float x, float y, Paint paint) {
        drawText(new String(text, index, count), x, y, paint);
    }

    /** A run of text shaped as one unit (context is for shaping; bidi is left to Core Text). */
    public void drawTextRun(CharSequence text, int start, int end, int contextStart, int contextEnd, float x, float y,
            boolean isRtl, Paint paint) {
        drawText(text, start, end, x, y, paint);
    }

    public void drawTextRun(char[] text, int index, int count, int contextIndex, int contextCount, float x, float y,
            boolean isRtl, Paint paint) {
        drawText(text, index, count, x, y, paint);
    }

    /** Each character at its own position (pos holds x,y pairs). */
    public void drawPosText(String text, float[] pos, Paint paint) {
        for (int i = 0; i < text.length() && 2 * i + 1 < pos.length; i++) {
            drawText(text.substring(i, i + 1), pos[2 * i], pos[2 * i + 1], paint);
        }
    }

    public void drawPosText(char[] text, int index, int count, float[] pos, Paint paint) {
        drawPosText(new String(text, index, count), pos, paint);
    }

    /** Text along a path: drawn from the path's start, offset by the offsets (not bent). */
    public void drawTextOnPath(String text, Path path, float hOffset, float vOffset, Paint paint) {
        float x = 0, y = 0;
        if (path.pointCount >= 2) {
            x = path.points[0];
            y = path.points[1];
        }
        drawText(text, x + hOffset, y + vOffset, paint);
    }

    public void drawTextOnPath(char[] text, int index, int count, Path path, float hOffset, float vOffset, Paint paint) {
        drawTextOnPath(new String(text, index, count), path, hOffset, vOffset, paint);
    }

    // ---- bitmaps ----

    public void drawBitmap(Bitmap bitmap, float left, float top, Paint paint) {
        drawBitmap(bitmap, null, new RectF(left, top, left + bitmap.getWidth(),
                top + bitmap.getHeight()), paint);
    }

    public void drawBitmap(Bitmap bitmap, Rect src, Rect dst, Paint paint) {
        drawBitmap(bitmap, src, new RectF(dst), paint);
    }

    /**
     * A paint's tinting color filter (SRC_IN, SRC_ATOP, MULTIPLY) tints the bitmap; a color matrix
     * filter (ColorMatrixColorFilter, LightingColorFilter) transforms its pixels.
     */
    public void drawBitmap(Bitmap bitmap, Rect src, RectF dst, Paint paint) {
        int alpha = paint == null ? 255 : paint.getAlpha();
        ColorFilter f = paint == null ? null : paint.getColorFilter();
        float[] matrix = f == null ? null : f.colorMatrixArray();
        if (matrix != null) {
            drawBitmapThroughMatrix(bitmap, src, dst, alpha, matrix);
            return;
        }
        if (f instanceof BlendModeColorFilter) f = ((BlendModeColorFilter) f).toPorterDuff();
        if (f instanceof PorterDuffColorFilter) {
            PorterDuffColorFilter pd = (PorterDuffColorFilter) f;
            PorterDuff.Mode m = pd.getMode();
            if (m == PorterDuff.Mode.SRC_IN || m == PorterDuff.Mode.SRC_ATOP || m == PorterDuff.Mode.MULTIPLY) {
                // The tint's own alpha scales the bitmap's, as in Skia.
                int a = alpha * Color.alpha(pd.getColor()) / 255;
                drawBitmapTinted(bitmap, src, dst, a, pd.getColor() | 0xFF000000, m);
                return;
            }
        }
        drawBitmapTinted(bitmap, src, dst, alpha, 0);
    }

    /**
     * @hide For drawables: when filter is a color matrix filter, draws the bitmap through it and
     * returns true; otherwise draws nothing and returns false.
     */
    public boolean drawBitmapThroughColorMatrix(Bitmap bitmap, Rect src, RectF dst, int alpha, ColorFilter filter) {
        float[] matrix = filter == null ? null : filter.colorMatrixArray();
        if (matrix == null) return false;
        drawBitmapThroughMatrix(bitmap, src, dst, alpha, matrix);
        return true;
    }

    /** Draws bitmap with its pixels through a 4x5 color matrix (see ColorMatrixPixels). */
    private void drawBitmapThroughMatrix(Bitmap bitmap, Rect src, RectF dst, int alpha, float[] matrix) {
        Bitmap filtered = ColorMatrixPixels.filter(bitmap, matrix);
        drawBitmapTinted(filtered, src, dst, alpha, 0);
        if (filtered != bitmap && bitmap.isMutable()) filtered.recycle();  // not cached: made for this draw
    }

    public void drawBitmap(Bitmap bitmap, Matrix matrix, Paint paint) {
        save();
        concat(matrix);
        drawBitmap(bitmap, 0, 0, paint);
        restore();
    }

    public void drawBitmap(int[] colors, int offset, int stride, float x, float y, int width, int height,
            boolean hasAlpha, Paint paint) {
        if (width <= 0 || height <= 0) return;
        Bitmap b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        b.setPixels(colors, offset, stride, 0, 0, width, height);
        drawBitmap(b, x, y, paint);
    }

    public void drawBitmap(int[] colors, int offset, int stride, int x, int y, int width, int height,
            boolean hasAlpha, Paint paint) {
        drawBitmap(colors, offset, stride, (float) x, (float) y, width, height, hasAlpha, paint);
    }

    /** The bitmap stretched to the mesh's bounds (the mesh's inner warping is not applied). */
    public void drawBitmapMesh(Bitmap bitmap, int meshWidth, int meshHeight, float[] verts, int vertOffset,
            int[] colors, int colorOffset, Paint paint) {
        float l = Float.MAX_VALUE, t = Float.MAX_VALUE, r = -Float.MAX_VALUE, b = -Float.MAX_VALUE;
        int n = (meshWidth + 1) * (meshHeight + 1);
        for (int i = 0; i < n; i++) {
            float x = verts[vertOffset + 2 * i], y = verts[vertOffset + 2 * i + 1];
            l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y);
        }
        if (r > l && b > t) drawBitmap(bitmap, null, new RectF(l, t, r, b), paint);
    }

    /** @hide Tiles the bitmap over the clip, its top-left at the origin (BitmapShader REPEAT). */
    void drawTiledBitmap(Bitmap bitmap) {
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        if (w <= 0 || h <= 0) return;
        Rect clip = getClipBounds();
        int x0 = (int) Math.floor(clip.left / (float) w) * w, y0 = (int) Math.floor(clip.top / (float) h) * h;
        int tiles = 0;
        for (int y = y0; y < clip.bottom && tiles < 4096; y += h) {
            for (int x = x0; x < clip.right && tiles < 4096; x += w, tiles++) {
                drawBitmap(bitmap, x, y, null);
            }
        }
    }

    public void drawPicture(Picture picture) {
        picture.draw(this);
    }

    public void drawPicture(Picture picture, RectF dst) {
        save();
        translate(dst.left, dst.top);
        if (picture.getWidth() > 0 && picture.getHeight() > 0) {
            scale(dst.width() / picture.getWidth(), dst.height() / picture.getHeight());
        }
        drawPicture(picture);
        restore();
    }

    public void drawPicture(Picture picture, Rect dst) { drawPicture(picture, new RectF(dst)); }

    /**
     * @hide Draws a bitmap; with a non-zero tint the bitmap is an alpha mask
     * filled with the tint color (Android's SRC_IN tint on alpha-only assets).
     */
    public void drawBitmapTinted(Bitmap bitmap, Rect src, RectF dst, int alpha, int tint) {
        drawBitmapTinted(bitmap, src, dst, alpha, tint, PorterDuff.Mode.SRC_IN);
    }

    /** @hide As above, blending the tint by mode: SRC_IN (fill the alpha), MULTIPLY or SRC_ATOP. */
    public void drawBitmapTinted(Bitmap bitmap, Rect src, RectF dst, int alpha, int tint, PorterDuff.Mode mode) {
        int sl = src == null ? 0 : src.left;
        int st = src == null ? 0 : src.top;
        int sr = src == null ? bitmap.getWidth() : src.right;
        int sb = src == null ? bitmap.getHeight() : src.bottom;
        nativeDrawBitmap(context, bitmap.nativeHandle(), sl, st, sr, sb, dst.left, dst.top,
                dst.right, dst.bottom, alpha, tint, tintModeCode(mode));
    }

    private static int styleCode(Paint paint) {
        return paint.getStyle() == Paint.Style.STROKE ? 1 : 0;
    }

    private static int styleOf(Paint paint) {
        return paint.getStyle() == Paint.Style.STROKE ? 1 : paint.getStyle() == Paint.Style.FILL_AND_STROKE ? 2 : 0;
    }

    /** @hide For ComposeShader: what follows composites by mode until the next restore. */
    void setBlendMode(PorterDuff.Mode mode) {
        nativeSetBlendMode(context, mode.ordinal());
    }

    private static native void nativeSave(long ctx);
    private static native void nativeRestore(long ctx);
    private static native void nativeTranslate(long ctx, float dx, float dy);
    private static native void nativeScale(long ctx, float sx, float sy);
    public enum EdgeType { BW, AA }

    /** True when nothing drawn inside the rect (current coordinates) could show through the clip. */
    public boolean quickReject(float left, float top, float right, float bottom) {
        return nativeQuickReject(context, left, top, right, bottom);
    }

    public boolean quickReject(float left, float top, float right, float bottom, EdgeType type) {
        return quickReject(left, top, right, bottom);
    }

    public boolean quickReject(RectF rect) {
        return quickReject(rect.left, rect.top, rect.right, rect.bottom);
    }

    public boolean quickReject(RectF rect, EdgeType type) {
        return quickReject(rect);
    }

    public boolean quickReject(Path path) {
        RectF b = new RectF();
        path.computeBounds(b, false);
        return quickReject(b);
    }

    public boolean quickReject(Path path, EdgeType type) { return quickReject(path); }

    /** The clip's bounds in current coordinates, rounded out; false when the clip is empty. */
    public boolean getClipBounds(Rect bounds) {
        float[] b = new float[4];
        nativeGetClipBounds(context, b);
        bounds.set((int) Math.floor(b[0]), (int) Math.floor(b[1]), (int) Math.ceil(b[2]), (int) Math.ceil(b[3]));
        return !bounds.isEmpty();
    }

    public final Rect getClipBounds() {
        Rect r = new Rect();
        getClipBounds(r);
        return r;
    }

    private static native boolean nativeQuickReject(long ctx, float l, float t, float r, float b);
    private static native void nativeGetClipBounds(long ctx, float[] out);

    private static native void nativeClipRect(long ctx, float l, float t, float r, float b);
    private static native void nativeRotate(long ctx, float radians);
    private static native void nativeBeginLayer(long ctx, float alpha);
    private static native void nativeEndLayer(long ctx);
    private static native void nativeConcat(long ctx, float a, float b, float c, float d, float tx,
            float ty);
    private static native void nativeGetCTM(long ctx, float[] out);
    private static native void nativeSetAlpha(long ctx, float alpha);
    private static native void nativeSetBlendMode(long ctx, int porterDuffMode);
    private static native void nativeSetLineDash(long ctx, float[] intervals, float phase);
    private static native void nativeClipStroke(long ctx, int[] verbs, float[] points, float strokeWidth, int cap,
            int join, float miter);
    private static native void nativeClipPath(long ctx, int[] verbs, float[] points, int fillType);
    private static native void nativeDrawPath(long ctx, int[] verbs, float[] points, int fillType,
            int color, int style, float strokeWidth, int cap, int join, float miter);
    private static native void nativeDrawColor(long ctx, int color);
    private static native void nativeDrawColorMode(long ctx, int color, int porterDuffMode);
    /**
     * @hide Fills the clip with a gradient: type 0 linear (x0,y0)->(x1,y1), 1 radial at (x0,y0),
     * 2 sweep around (x0,y0).
     */
    public void drawGradient(int type, float x0, float y0, float x1, float y1, float radius, int[] colors, float[] positions) {
        nativeDrawGradient(context, type, x0, y0, x1, y1, radius, colors, positions);
    }

    /** @hide The shadow of an outline raised by elevation pixels, drawn outside the outline. */
    public void drawShadow(float l, float t, float r, float b, float radius, float elevation, float alpha) {
        nativeDrawShadow(context, l, t, r, b, radius, elevation, alpha);
    }

    private static native void nativeDrawShadow(long ctx, float l, float t, float r, float b, float radius,
            float elevation, float alpha);
    private static native void nativeDrawGradient(long ctx, int type, float x0, float y0, float x1, float y1,
            float radius, int[] colors, float[] positions);
    private static native void nativeDrawRoundRect(long ctx, float l, float t, float r, float b,
            float rx, float ry, int color, int style, float strokeWidth);
    private static native void nativeDrawOval(long ctx, float l, float t, float r, float b,
            int color, int style, float strokeWidth);
    private static native void nativeDrawLine(long ctx, float x0, float y0, float x1, float y1,
            int color, float width);
    private static native void nativeDrawText(long ctx, String text, float x, float y, float size,
            int style, int color);
    private static int tintModeCode(PorterDuff.Mode mode) {
        if (mode == PorterDuff.Mode.MULTIPLY) return 1;
        if (mode == PorterDuff.Mode.SRC_ATOP) return 2;
        return 0;
    }

    private static native void nativeDrawBitmap(long ctx, long image, int sl, int st, int sr,
            int sb, float dl, float dt, float dr, float db, int alpha, int tint, int tintMode);
}
