package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Rect;

/** A drawable that draws another one; subclasses change how (clip, scale). */
public abstract class DrawableWrapper extends Drawable implements Drawable.Callback {
    private Drawable mDrawable;

    public DrawableWrapper(Drawable dr) {
        setDrawable(dr);
    }

    public Drawable getDrawable() { return mDrawable; }

    public void setDrawable(Drawable dr) {
        if (mDrawable != null) mDrawable.setCallback(null);
        mDrawable = dr;
        if (dr != null) {
            dr.setCallback(this);
            dr.setBounds(getBounds());
            dr.setLevel(getLevel());
            if (dr.isStateful()) dr.setState(getState());
        }
        invalidateSelf();
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        if (mDrawable != null) mDrawable.setBounds(bounds);
    }

    @Override
    public void draw(Canvas canvas) {
        if (mDrawable != null) mDrawable.draw(canvas);
    }

    @Override
    public boolean getPadding(Rect padding) {
        return mDrawable != null ? mDrawable.getPadding(padding) : super.getPadding(padding);
    }

    @Override public int getIntrinsicWidth() { return mDrawable != null ? mDrawable.getIntrinsicWidth() : -1; }
    @Override public int getIntrinsicHeight() { return mDrawable != null ? mDrawable.getIntrinsicHeight() : -1; }
    @Override public boolean isStateful() { return mDrawable != null && mDrawable.isStateful(); }
    @Override protected boolean onStateChange(int[] state) { return mDrawable != null && mDrawable.setState(state); }

    @Override
    protected boolean onLevelChange(int level) {
        return mDrawable != null && mDrawable.setLevel(level);
    }

    @Override
    public void setAlpha(int alpha) {
        super.setAlpha(alpha);
        if (mDrawable != null) mDrawable.setAlpha(alpha);
    }

    @Override
    public void setTintList(ColorStateList tint) {
        if (mDrawable != null) mDrawable.setTintList(tint);
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        super.setColorFilter(colorFilter);
        if (mDrawable != null) mDrawable.setColorFilter(colorFilter);
    }

    @Override public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    @Override public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    @Override public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }

    @Override
    public void getOutline(android.graphics.Outline outline) {
        if (mDrawable != null) mDrawable.getOutline(outline);
        else outline.setEmpty();
    }
}
