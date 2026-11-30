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
import android.widget.Toolbar;

/**
 * An Activity's window content: the theme's windowBackground, an action bar
 * (when the theme has windowActionBar and not windowNoTitle) and the content
 * frame (android.R.id.content) that setContentView fills. The action bar is a
 * platform Toolbar with the id android:id/action_bar, as Material's decor has
 * (apps find it by that id): actionBarSize tall, the actionBarStyle background,
 * the title in its titleTextStyle, styled through the theme's actionBarTheme
 * overlay, with a one-pixel shadow line under it.
 */
final class DecorView extends LinearLayout {
    static final int ID_CONTENT = 0x01020002;  // android.R.id.content

    private static final int[] THEME_ATTRS = View.sorted(Attrs.windowBackground,
            Attrs.windowNoTitle, Attrs.windowActionBar, Attrs.actionBarSize, Attrs.actionBarStyle,
            Attrs.actionBarTheme, Attrs.windowFullscreen);
    private static final int[] BAR_ATTRS = View.sorted(Attrs.background, Attrs.height,
            Attrs.titleTextStyle);

    private final FrameLayout mContent;
    private Toolbar mActionBar;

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
            mActionBar = newActionBar(barContext(activity, barTheme), barStyle, height);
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

    /** The bar: a Toolbar in toolbarStyle, then the actionBarStyle's background and title style. */
    private static Toolbar newActionBar(Context context, int style, int height) {
        final Paint shadow = new Paint();
        shadow.setColor(0x33000000);
        Toolbar bar = new Toolbar(context, null, Attrs.toolbarStyle) {
            @Override
            public void draw(Canvas canvas) {
                super.draw(canvas);
                canvas.drawRect(0, getHeight() - 1, getWidth(), getHeight(), shadow);
            }
        };
        int id = context.getResources().getIdentifier("action_bar", "id", "android");
        if (id != 0) bar.setId(id);
        TypedArray a = context.getTheme().obtainStyledAttributes(null, BAR_ATTRS, Attrs.actionBarStyle, style);
        Drawable bg = a.getDrawableAttr(Attrs.background);
        int titleStyle = a.getResourceIdAttr(Attrs.titleTextStyle, 0);
        a.recycle();
        bar.setBackground(bg != null ? bg : new ColorDrawable(0xFF3F51B5));
        if (titleStyle != 0) bar.setTitleTextAppearance(context, titleStyle);
        bar.setMinimumHeight(height);
        return bar;
    }

    FrameLayout content() { return mContent; }

    /** The decor's action bar Toolbar, or null when the theme has none. */
    Toolbar actionBar() { return mActionBar; }

    private LinearLayout mTabStrip;

    /**
     * The action bar's navigation tabs, in a strip under it with the bar's background; the
     * selected tab is underlined. Null tabs hide the strip.
     */
    void showTabs(java.util.List<? extends ActionBar.Tab> tabs, ActionBar.Tab selected,
            java.util.function.Consumer<ActionBar.Tab> onSelect) {
        if (mActionBar == null) return;
        if (tabs == null || tabs.isEmpty()) {
            if (mTabStrip != null) mTabStrip.setVisibility(GONE);
            return;
        }
        Context c = mActionBar.getContext();
        float dp = c.getResources().getDisplayMetrics().density;
        if (mTabStrip == null) {
            mTabStrip = new LinearLayout(c);
            mTabStrip.setOrientation(HORIZONTAL);
            addView(mTabStrip, indexOfChild(mActionBar) + 1,
                    new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Math.round(48 * dp)));
        }
        Drawable bg = mActionBar.getBackground();
        mTabStrip.setBackground(bg != null && bg.getConstantState() != null ? bg.getConstantState().newDrawable() : bg);
        mTabStrip.setVisibility(VISIBLE);
        mTabStrip.removeAllViews();
        final int color = mActionBar.glyphColor();
        for (final ActionBar.Tab tab : tabs) {
            View custom = ActionBar.tabCustomView(tab);
            View cell;
            if (custom != null) {
                if (custom.getParent() instanceof ViewGroup) ((ViewGroup) custom.getParent()).removeView(custom);
                cell = custom;
            } else {
                TextView text = new TextView(c);
                text.setText(ActionBar.tabText(tab));
                text.setAllCaps(true);
                text.setTextSize(14);
                text.setSingleLine(true);
                text.setGravity(Gravity.CENTER);
                text.setTextColor(tab == selected ? color : (color & 0x00FFFFFF) | 0xB3000000);
                Drawable icon = ActionBar.tabIcon(tab);
                if (icon != null) text.setCompoundDrawablesWithIntrinsicBounds(icon, null, null, null);
                cell = text;
            }
            final boolean isSelected = tab == selected;
            FrameLayout frame = new FrameLayout(c) {
                private final Paint mLine = new Paint();
                @Override
                protected void dispatchDraw(Canvas canvas) {
                    super.dispatchDraw(canvas);
                    if (isSelected) {
                        mLine.setColor(color);
                        canvas.drawRect(0, getHeight() - 2 * dp, getWidth(), getHeight(), mLine);
                    }
                }
            };
            frame.setWillNotDraw(false);
            frame.addView(cell, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            frame.setClickable(true);
            frame.setOnClickListener(v -> onSelect.accept(tab));
            mTabStrip.addView(frame, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        }
    }
}
