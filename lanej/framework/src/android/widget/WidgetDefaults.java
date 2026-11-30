package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * Material-style drawables for Switch, SeekBar and RatingBar, used only when the theme and the
 * layout give a widget none (a theme without switchStyle or seekBarStyle). Each draws with the
 * theme's control colors, reacting to state_checked, state_pressed and state_enabled.
 */
final class WidgetDefaults {
    private static final int[] COLOR_ATTRS = View.sorted(Attrs.colorControlActivated, Attrs.colorControlNormal,
            Attrs.colorForeground, Attrs.colorAccent);
    private static final int MATERIAL_TEAL = 0xff009688;
    private static final int DISABLED_ALPHA = 0x61;  // 38%, Material's disabled opacity

    private WidgetDefaults() {}

    /** The theme's activated, normal and foreground colors. */
    static final class Colors {
        final int activated;
        final int normal;
        final int foreground;

        Colors(Context context) {
            TypedArray a = context.getTheme().obtainStyledAttributes(COLOR_ATTRS);
            int accent = a.getColorAttr(Attrs.colorAccent, MATERIAL_TEAL);
            activated = a.getColorAttr(Attrs.colorControlActivated, accent);
            foreground = a.getColorAttr(Attrs.colorForeground, Color.BLACK);
            normal = a.getColorAttr(Attrs.colorControlNormal, withAlpha(foreground, 0x8a));
            a.recycle();
        }
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00ffffff) | ((alpha & 0xff) << 24);
    }

    /** Scales a color's own alpha by alpha / 255. */
    static int scaleAlpha(int color, int alpha) {
        return withAlpha(color, Color.alpha(color) * alpha / 255);
    }

    static boolean hasState(int[] states, int state) {
        if (states == null) return false;
        for (int s : states) {
            if (s == state) return true;
        }
        return false;
    }

    static boolean isEnabled(int[] states) {
        return hasState(states, Attrs.state_enabled);
    }

    /** A Drawable whose look depends on the view's checked, pressed and enabled states. */
    private abstract static class StatefulDrawable extends Drawable {
        final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float mDensity;
        final Colors mColors;

        StatefulDrawable(Context context) {
            mDensity = context.getResources().getDisplayMetrics().density;
            mColors = new Colors(context);
        }

        @Override
        public boolean isStateful() {
            return true;
        }

        @Override
        protected boolean onStateChange(int[] stateSet) {
            invalidateSelf();
            return true;
        }

        int dp(float value) {
            return Math.round(value * mDensity);
        }

        boolean checked() { return hasState(getState(), Attrs.state_checked); }
        boolean pressed() { return hasState(getState(), Attrs.state_pressed); }
        boolean enabled() { return isEnabled(getState()); }
    }

    /** Switch thumb: a 20 dp disc with a soft shadow, in a 24 dp square. */
    static final class SwitchThumb extends StatefulDrawable {
        SwitchThumb(Context context) {
            super(context);
        }

        @Override public int getIntrinsicWidth() { return dp(24); }
        @Override public int getIntrinsicHeight() { return dp(24); }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float r = dp(10);
            int off = 0xfffafafa;
            int color = checked() ? mColors.activated : off;
            if (!enabled()) color = checked() ? scaleAlpha(mColors.activated, 0x80) : 0xffbdbdbd;
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(0x1f000000);
            canvas.drawCircle(cx, cy + dp(1), r + dp(1), mPaint);
            mPaint.setColor(0x14000000);
            canvas.drawCircle(cx, cy + dp(0.5f), r + dp(0.5f), mPaint);
            mPaint.setColor(color);
            canvas.drawCircle(cx, cy, r, mPaint);
        }
    }

    /** Switch track: a 14 dp rounded bar ending under the thumb's centers. */
    static final class SwitchTrack extends StatefulDrawable {
        private final RectF mRect = new RectF();

        SwitchTrack(Context context) {
            super(context);
        }

        @Override public int getIntrinsicHeight() { return dp(14); }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float h = dp(14);
            float top = b.exactCenterY() - h / 2;
            mRect.set(b.left + dp(5), top, b.right - dp(5), top + h);
            int color = checked() ? withAlpha(mColors.activated, 0x80) : withAlpha(mColors.foreground, 0x4d);
            if (!enabled()) color = scaleAlpha(color, 0x60);
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(color);
            canvas.drawRoundRect(mRect, h / 2, h / 2, mPaint);
        }
    }

    /** SeekBar thumb: a disc that grows while pressed, in a 20 dp square. */
    static final class SeekThumb extends StatefulDrawable {
        SeekThumb(Context context) {
            super(context);
        }

        @Override public int getIntrinsicWidth() { return dp(20); }
        @Override public int getIntrinsicHeight() { return dp(20); }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            mPaint.setStyle(Paint.Style.FILL);
            if (!enabled()) {
                mPaint.setColor(withAlpha(mColors.normal, DISABLED_ALPHA));
                canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), dp(5), mPaint);
                return;
            }
            if (pressed()) {
                mPaint.setColor(withAlpha(mColors.activated, 0x33));
                canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), dp(10), mPaint);
            }
            mPaint.setColor(mColors.activated);
            canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), dp(pressed() ? 8 : 6), mPaint);
        }
    }

    /**
     * SeekBar track: a 2 dp line, colored up to the level (progress, 0 to 10000). Drawn as one
     * drawable, so ProgressBar sets its level directly.
     */
    static final class SeekTrack extends StatefulDrawable {
        SeekTrack(Context context) {
            super(context);
        }

        @Override public int getIntrinsicHeight() { return dp(2); }

        @Override
        protected boolean onLevelChange(int level) {
            invalidateSelf();
            return true;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float h = dp(2);
            float top = b.exactCenterY() - h / 2;
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(withAlpha(mColors.normal, 0x4d));
            canvas.drawRect(b.left, top, b.right, top + h, mPaint);
            if (!enabled()) return;
            float end = b.left + b.width() * getLevel() / 10000f;
            mPaint.setColor(mColors.activated);
            canvas.drawRect(b.left, top, end, top + h, mPaint);
        }
    }

    /** A five-pointed star filling a square, for RatingBar without a progress drawable. */
    static Path star(float left, float top, float size) {
        Path p = new Path();
        float cx = left + size / 2;
        float cy = top + size / 2 + size * 0.04f;
        float outer = size * 0.48f;
        float inner = outer * 0.42f;
        for (int i = 0; i < 10; i++) {
            double angle = Math.PI / 5 * i - Math.PI / 2;
            float r = i % 2 == 0 ? outer : inner;
            float x = cx + (float) (Math.cos(angle) * r);
            float y = cy + (float) (Math.sin(angle) * r);
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }
}
