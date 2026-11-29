package android.app;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * An Activity's window content: the theme's windowBackground, an action bar
 * (when the theme has windowActionBar and not windowNoTitle) and the content
 * frame (android.R.id.content) that setContentView fills. The action bar is
 * the Material one in its simplest form: actionBarSize tall, the
 * actionBarStyle background, the title in its titleTextStyle, styled through
 * the theme's actionBarTheme overlay.
 */
final class DecorView extends LinearLayout {
    static final int ID_CONTENT = 0x01020002;  // android.R.id.content

    private static final int[] THEME_ATTRS = View.sorted(Attrs.windowBackground,
            Attrs.windowNoTitle, Attrs.windowActionBar, Attrs.actionBarSize, Attrs.actionBarStyle,
            Attrs.actionBarTheme, Attrs.windowFullscreen);
    private static final int[] BAR_ATTRS = View.sorted(Attrs.background, Attrs.height,
            Attrs.titleTextStyle);

    private final FrameLayout mContent;
    private ActionBarView mActionBar;

    DecorView(Activity activity, boolean noTitleRequested) {
        super(activity);
        setOrientation(VERTICAL);
        TypedArray a = activity.getTheme().obtainStyledAttributes(THEME_ATTRS);
        Drawable bg = a.getDrawableAttr(Attrs.windowBackground);
        setBackground(bg != null ? bg : new ColorDrawable(0xFFFAFAFA));
        boolean wantBar = a.getBooleanAttr(Attrs.windowActionBar, false)
                && !a.getBooleanAttr(Attrs.windowNoTitle, false) && !noTitleRequested;
        if (wantBar) {
            int height = a.getDimensionPixelSizeAttr(Attrs.actionBarSize,
                    Math.round(56 * activity.getResources().getDisplayMetrics().density));
            int barStyle = a.getResourceIdAttr(Attrs.actionBarStyle, 0);
            int barTheme = a.getResourceIdAttr(Attrs.actionBarTheme, 0);
            mActionBar = new ActionBarView(barContext(activity, barTheme), barStyle, height);
            addView(mActionBar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, height));
        }
        a.recycle();
        mContent = new FrameLayout(activity);
        mContent.setId(ID_CONTENT);
        addView(mContent, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private static Context barContext(Activity activity, int overlay) {
        if (overlay == 0) return activity;
        Resources.Theme t = activity.getResources().newTheme();
        t.setTo(activity.getTheme());
        t.applyStyle(overlay, true);
        return new ContextThemeWrapper(activity, t);
    }

    FrameLayout content() { return mContent; }

    ActionBarView actionBar() { return mActionBar; }

    void setTitle(CharSequence title) {
        if (mActionBar != null) mActionBar.setTitle(title);
    }

    /** The bar itself: background plus a title, vertically centred, inset 16 dp. */
    static final class ActionBarView extends FrameLayout {
        private final TextView mTitle;
        private final Paint mShadow = new Paint();

        ActionBarView(Context context, int style, int height) {
            super(context);
            float dp = context.getResources().getDisplayMetrics().density;
            TypedArray a = context.getTheme().obtainStyledAttributes(null, BAR_ATTRS,
                    Attrs.actionBarStyle, style);
            Drawable bg = a.getDrawableAttr(Attrs.background);
            int titleStyle = a.getResourceIdAttr(Attrs.titleTextStyle, 0);
            a.recycle();
            setBackground(bg != null ? bg : new ColorDrawable(0xFF3F51B5));
            mTitle = new TextView(context);
            mTitle.setSingleLine(true);
            if (titleStyle != 0) {
                mTitle.setTextAppearance(context, titleStyle);
            } else {
                mTitle.setTextSize(20);
            }
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER_VERTICAL | Gravity.START);
            lp.leftMargin = Math.round(16 * dp);
            lp.rightMargin = Math.round(16 * dp);
            addView(mTitle, lp);
            mShadow.setColor(0x33000000);
        }

        void setTitle(CharSequence title) {
            mTitle.setText(title);
        }

        CharSequence getTitle() {
            return mTitle.getText();
        }

        @Override
        public void draw(Canvas canvas) {
            super.draw(canvas);
            canvas.drawRect(0, getHeight() - 1, getWidth(), getHeight(), mShadow);
        }
    }
}
