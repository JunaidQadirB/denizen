package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

/**
 * Shows a drawable (android:src) scaled by scaleType, with adjustViewBounds,
 * maxWidth/maxHeight and android:tint. MATRIX draws at the intrinsic size at
 * the top-left (custom matrices are not supported).
 */
public class ImageView extends View {
    /** How the drawable fits the view, as Android's ImageView.ScaleType. */
    public enum ScaleType { MATRIX, FIT_XY, FIT_START, FIT_CENTER, FIT_END, CENTER, CENTER_CROP, CENTER_INSIDE }

    private static final ScaleType[] SCALE_TYPES = {ScaleType.MATRIX, ScaleType.FIT_XY,
            ScaleType.FIT_START, ScaleType.FIT_CENTER, ScaleType.FIT_END, ScaleType.CENTER,
            ScaleType.CENTER_CROP, ScaleType.CENTER_INSIDE};
    private static final int[] ATTRS = sorted(Attrs.src, Attrs.scaleType, Attrs.adjustViewBounds,
            Attrs.maxWidth, Attrs.maxHeight, Attrs.tint);

    private Drawable mDrawable;
    private ScaleType mScaleType = ScaleType.FIT_CENTER;
    private boolean mAdjustViewBounds;
    private int mMaxWidth = Integer.MAX_VALUE;
    private int mMaxHeight = Integer.MAX_VALUE;
    private ColorStateList mTint;

    public ImageView(Context context) {
        super(context);
    }

    public ImageView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ImageView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public ImageView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        int st = a.getIntAttr(Attrs.scaleType, -1);
        if (st >= 0 && st < SCALE_TYPES.length) {
            mScaleType = SCALE_TYPES[st];
        }
        mAdjustViewBounds = a.getBooleanAttr(Attrs.adjustViewBounds, false);
        mMaxWidth = a.getDimensionPixelSizeAttr(Attrs.maxWidth, Integer.MAX_VALUE);
        mMaxHeight = a.getDimensionPixelSizeAttr(Attrs.maxHeight, Integer.MAX_VALUE);
        mTint = a.getColorStateListAttr(Attrs.tint);
        Drawable d = a.getDrawableAttr(Attrs.src);
        a.recycle();
        setImageDrawable(d);
    }

    public void setImageDrawable(Drawable drawable) {
        if (mDrawable == drawable) return;
        if (mDrawable != null) mDrawable.setCallback(null);
        mDrawable = drawable;
        if (drawable != null) {
            drawable.setCallback(this);
            if (mTint != null) drawable.setTintList(mTint);
            if (mColorFilter != null) drawable.setColorFilter(mColorFilter);
            if (drawable.isStateful()) drawable.setState(getDrawableState());
            drawable.setLevel(mLevel);
        }
        requestLayout();
        invalidate();
    }

    private int mLevel;
    private android.graphics.Matrix mMatrix = new android.graphics.Matrix();
    private android.graphics.PorterDuff.Mode mTintMode;

    /** file: and plain paths are decoded; android.resource: URIs load the resource. */
    public void setImageURI(android.net.Uri uri) {
        if (uri == null) {
            setImageDrawable(null);
            return;
        }
        String scheme = uri.getScheme();
        if ("android.resource".equals(scheme)) {
            String last = uri.getLastPathSegment();
            try {
                setImageResource(Integer.parseInt(last));
                return;
            } catch (NumberFormatException e) {
                setImageResource(getContext().getResources().getIdentifier(last, "drawable", getContext().getPackageName()));
                return;
            }
        }
        if (scheme == null || "file".equals(scheme)) {
            try (java.io.InputStream in = new java.io.FileInputStream(uri.getPath())) {
                android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeStream(in);
                setImageDrawable(b == null ? null : new android.graphics.drawable.BitmapDrawable(getResources(), b));
            } catch (java.io.IOException e) {
                android.util.Log.w("ImageView", "Unable to open " + uri, e);
                setImageDrawable(null);
            }
            return;
        }
        android.util.Log.w("ImageView", "Unable to open content: " + uri);
        setImageDrawable(null);
    }

    public void setImageLevel(int level) {
        mLevel = level;
        if (mDrawable != null && mDrawable.setLevel(level)) invalidate();
    }

    public android.graphics.Matrix getImageMatrix() { return mMatrix; }
    public void setImageMatrix(android.graphics.Matrix matrix) { mMatrix = matrix == null ? new android.graphics.Matrix() : matrix; invalidate(); }
    public ColorStateList getImageTintList() { return mTint; }
    public void setImageTintMode(android.graphics.PorterDuff.Mode tintMode) { mTintMode = tintMode; }
    public android.graphics.PorterDuff.Mode getImageTintMode() { return mTintMode; }

    @Override
    public boolean hasOverlappingRendering() { return getBackground() != null && mDrawable != null; }

    public void setImageResource(int resId) {
        setImageDrawable(resId == 0 ? null : getContext().getDrawable(resId));
    }

    public void setImageBitmap(Bitmap bm) {
        setImageDrawable(bm == null ? null : new BitmapDrawable(getResources(), bm));
    }

    public Drawable getDrawable() { return mDrawable; }

    public void setScaleType(ScaleType scaleType) {
        if (scaleType == null) throw new NullPointerException();
        mScaleType = scaleType;
        invalidate();
    }

    public ScaleType getScaleType() { return mScaleType; }

    public void setAdjustViewBounds(boolean adjust) {
        mAdjustViewBounds = adjust;
        if (adjust) mScaleType = ScaleType.FIT_CENTER;
        requestLayout();
    }

    public boolean getAdjustViewBounds() { return mAdjustViewBounds; }
    public void setMaxWidth(int maxWidth) { mMaxWidth = maxWidth; requestLayout(); }
    public void setMaxHeight(int maxHeight) { mMaxHeight = maxHeight; requestLayout(); }

    public void setImageTintList(ColorStateList tint) {
        mTint = tint;
        if (mDrawable != null) mDrawable.setTintList(tint);
        invalidate();
    }

    public void setColorFilter(int color) {
        setImageTintList(ColorStateList.valueOf(color));
    }

    public void setColorFilter(int color, android.graphics.PorterDuff.Mode mode) {
        setColorFilter(new android.graphics.PorterDuffColorFilter(color, mode));
    }

    private android.graphics.ColorFilter mColorFilter;

    /** A color filter applied to the image's drawable (now and when it changes). */
    public void setColorFilter(android.graphics.ColorFilter cf) {
        mColorFilter = cf;
        if (mDrawable != null) mDrawable.setColorFilter(cf);
        invalidate();
    }

    public android.graphics.ColorFilter getColorFilter() { return mColorFilter; }

    public void clearColorFilter() {
        setImageTintList(null);
        if (mColorFilter != null) setColorFilter((android.graphics.ColorFilter) null);
    }

    public void setImageAlpha(int alpha) {
        if (mDrawable != null) mDrawable.setAlpha(alpha);
        invalidate();
    }

    @Override
    protected boolean verifyDrawable(Drawable dr) {
        return dr == mDrawable || super.verifyDrawable(dr);
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (mDrawable != null && mDrawable.isStateful() && mDrawable.setState(getDrawableState())) {
            invalidate();
        }
    }

    /** Android's ImageView.onMeasure, including adjustViewBounds' aspect-ratio fit. */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = 0;
        int h = 0;
        float desiredAspect = 0;
        boolean resizeWidth = false;
        boolean resizeHeight = false;
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        if (mDrawable != null) {
            w = Math.max(1, mDrawable.getIntrinsicWidth());
            h = Math.max(1, mDrawable.getIntrinsicHeight());
            if (mAdjustViewBounds) {
                resizeWidth = widthMode != MeasureSpec.EXACTLY;
                resizeHeight = heightMode != MeasureSpec.EXACTLY;
                desiredAspect = (float) w / h;
            }
        }
        int pl = mPaddingLeft;
        int pr = mPaddingRight;
        int pt = mPaddingTop;
        int pb = mPaddingBottom;
        int widthSize;
        int heightSize;
        if (resizeWidth || resizeHeight) {
            widthSize = resolveAdjustedSize(w + pl + pr, mMaxWidth, widthMeasureSpec);
            heightSize = resolveAdjustedSize(h + pt + pb, mMaxHeight, heightMeasureSpec);
            if (desiredAspect != 0) {
                float actualAspect = (float) (widthSize - pl - pr) / (heightSize - pt - pb);
                if (Math.abs(actualAspect - desiredAspect) > 0.0000001) {
                    boolean done = false;
                    if (resizeWidth) {
                        int newWidth = (int) (desiredAspect * (heightSize - pt - pb)) + pl + pr;
                        if (!resizeHeight) {
                            widthSize = resolveAdjustedSize(newWidth, mMaxWidth, widthMeasureSpec);
                        }
                        if (newWidth <= widthSize) {
                            widthSize = newWidth;
                            done = true;
                        }
                    }
                    if (!done && resizeHeight) {
                        int newHeight = (int) ((widthSize - pl - pr) / desiredAspect) + pt + pb;
                        if (!resizeWidth) {
                            heightSize = resolveAdjustedSize(newHeight, mMaxHeight, heightMeasureSpec);
                        }
                        if (newHeight <= heightSize) {
                            heightSize = newHeight;
                        }
                    }
                }
            }
        } else {
            w = Math.max(w + pl + pr, getSuggestedMinimumWidth());
            h = Math.max(h + pt + pb, getSuggestedMinimumHeight());
            widthSize = resolveSize(w, widthMeasureSpec);
            heightSize = resolveSize(h, heightMeasureSpec);
        }
        setMeasuredDimension(widthSize, heightSize);
    }

    private static int resolveAdjustedSize(int desiredSize, int maxSize, int measureSpec) {
        int specMode = MeasureSpec.getMode(measureSpec);
        int specSize = MeasureSpec.getSize(measureSpec);
        switch (specMode) {
            case MeasureSpec.UNSPECIFIED:
                return Math.min(desiredSize, maxSize);
            case MeasureSpec.AT_MOST:
                return Math.min(Math.min(desiredSize, specSize), maxSize);
            case MeasureSpec.EXACTLY:
            default:
                return specSize;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mDrawable == null) return;
        int dw = mDrawable.getIntrinsicWidth();
        int dh = mDrawable.getIntrinsicHeight();
        int vw = getWidth() - mPaddingLeft - mPaddingRight;
        int vh = getHeight() - mPaddingTop - mPaddingBottom;
        if (vw <= 0 || vh <= 0) return;
        if (dw <= 0 || dh <= 0 || mScaleType == ScaleType.FIT_XY) {
            mDrawable.setBounds(mPaddingLeft, mPaddingTop, mPaddingLeft + vw, mPaddingTop + vh);
            mDrawable.draw(canvas);
            return;
        }
        float scale;
        switch (mScaleType) {
            case MATRIX:
            case CENTER:
                scale = 1f;
                break;
            case CENTER_CROP:
                scale = Math.max((float) vw / dw, (float) vh / dh);
                break;
            case CENTER_INSIDE:
                scale = Math.min(1f, Math.min((float) vw / dw, (float) vh / dh));
                break;
            default:
                scale = Math.min((float) vw / dw, (float) vh / dh);
                break;
        }
        int sw = Math.round(dw * scale);
        int sh = Math.round(dh * scale);
        int left;
        int top;
        switch (mScaleType) {
            case MATRIX:
            case FIT_START:
                left = 0;
                top = 0;
                break;
            case FIT_END:
                left = vw - sw;
                top = vh - sh;
                break;
            default:
                left = Math.round((vw - sw) * 0.5f);
                top = Math.round((vh - sh) * 0.5f);
                break;
        }
        boolean clip = sw > vw || sh > vh;
        if (clip) {
            canvas.save();
            canvas.clipRect(mPaddingLeft, mPaddingTop, mPaddingLeft + vw, mPaddingTop + vh);
        }
        mDrawable.setBounds(mPaddingLeft + left, mPaddingTop + top, mPaddingLeft + left + sw,
                mPaddingTop + top + sh);
        mDrawable.draw(canvas);
        if (clip) canvas.restore();
    }
}
