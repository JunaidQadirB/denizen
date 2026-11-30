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

    /**
     * The bar itself: an Up arrow (with DISPLAY_HOME_AS_UP), the title, then the options
     * menu's action items and an overflow button for the rest, as Android's action bar lays
     * them out. Glyphs are drawn in the title's color.
     */
    static final class ActionBarView extends LinearLayout {
        static final int HOME_ID = 0x0102002c;  // android.R.id.home

        private final TextView mTitle;
        private final Glyph mUp;
        private final LinearLayout mActions;
        private final Glyph mOverflow;
        private final Paint mShadow = new Paint();
        private final float mDp;
        private com.android.internal.view.menu.MenuBuilder mMenu;
        private com.android.internal.view.menu.MenuPopupHelper mOverflowPopup;
        private Runnable mOnUp;
        private View mCustomView;

        ActionBarView(Context context, int style, int height) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            mDp = context.getResources().getDisplayMetrics().density;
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
            int bar = height > 0 ? height : Math.round(56 * mDp);

            mUp = new Glyph(context, Glyph.UP);
            mUp.setVisibility(GONE);
            mUp.setOnClickListener(v -> { if (mOnUp != null) mOnUp.run(); });
            addView(mUp, new LinearLayout.LayoutParams(bar, bar));

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.leftMargin = Math.round(16 * mDp);
            lp.rightMargin = Math.round(8 * mDp);
            addView(mTitle, lp);

            mActions = new LinearLayout(context);
            mActions.setOrientation(HORIZONTAL);
            mActions.setGravity(Gravity.CENTER_VERTICAL);
            addView(mActions, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, bar));

            mOverflow = new Glyph(context, Glyph.OVERFLOW);
            mOverflow.setVisibility(GONE);
            mOverflow.setContentDescription("More options");
            mOverflow.setOnClickListener(v -> showOverflow());
            addView(mOverflow, new LinearLayout.LayoutParams(Math.round(48 * mDp), bar));
            mShadow.setColor(0x33000000);
        }

        void setTitle(CharSequence title) {
            mTitle.setText(title);
        }

        CharSequence getTitle() {
            return mTitle.getText();
        }

        void setTitleVisible(boolean visible) {
            mTitle.setVisibility(visible ? VISIBLE : INVISIBLE);
        }

        void setHomeAsUp(boolean up, Runnable onUp) {
            mOnUp = onUp;
            mUp.setVisibility(up ? VISIBLE : GONE);
            ((LinearLayout.LayoutParams) mTitle.getLayoutParams()).leftMargin = Math.round((up ? 8 : 16) * mDp);
            mTitle.requestLayout();
        }

        void setCustomView(View view) {
            if (mCustomView != null) removeView(mCustomView);
            mCustomView = view;
            if (view != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                addView(view, indexOfChild(mTitle) + 1, lp);
            }
        }

        View getCustomView() { return mCustomView; }

        int glyphColor() { return mTitle.getCurrentTextColor(); }

        /** Shows a menu's items: the ones asking for the bar (room for about half the width), the rest behind ⋮. */
        void setMenu(com.android.internal.view.menu.MenuBuilder menu) {
            mMenu = menu;
            if (mOverflowPopup != null) mOverflowPopup.dismiss();
            mActions.removeAllViews();
            boolean overflow = false;
            if (menu != null) {
                int room = Math.max(2, Math.round((getWidth() > 0 ? getWidth() : 360 * mDp) / (2 * 48 * mDp)));
                for (com.android.internal.view.menu.MenuItemImpl item : menu.getVisibleItems()) {
                    boolean inBar = item.requiresActionButton() || (item.requestsActionButton() && room > 0);
                    if (!inBar) {
                        overflow = true;
                        continue;
                    }
                    room--;
                    mActions.addView(actionButton(item));
                }
            }
            mOverflow.setVisibility(overflow ? VISIBLE : GONE);
        }

        private View actionButton(com.android.internal.view.menu.MenuItemImpl item) {
            View custom = item.getActionView();
            if (custom != null) {
                if (custom.getParent() instanceof ViewGroup) ((ViewGroup) custom.getParent()).removeView(custom);
                return custom;
            }
            Drawable icon = item.getIcon();
            View button;
            if (icon != null && !item.showsTextAsAction()) {
                android.widget.ImageView image = new android.widget.ImageView(getContext());
                image.setImageDrawable(icon.mutate());
                image.setScaleType(android.widget.ImageView.ScaleType.CENTER);
                if (item.getIconTintList() != null) image.setImageTintList(item.getIconTintList());
                image.setLayoutParams(new LinearLayout.LayoutParams(Math.round(48 * mDp), ViewGroup.LayoutParams.MATCH_PARENT));
                image.setContentDescription(item.getTitle());
                button = image;
            } else {
                TextView text = new TextView(getContext());
                text.setText(item.getTitle());
                text.setAllCaps(true);
                text.setTextSize(14);
                text.setTextColor(glyphColor());
                text.setGravity(Gravity.CENTER);
                text.setPadding(Math.round(12 * mDp), 0, Math.round(12 * mDp), 0);
                text.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
                button = text;
            }
            button.setEnabled(item.isEnabled());
            button.setAlpha(item.isEnabled() ? 1f : 0.4f);
            button.setClickable(true);
            button.setOnClickListener(v -> {
                if (item.hasSubMenu()) {
                    com.android.internal.view.menu.MenuPopupHelper sub = new com.android.internal.view.menu.MenuPopupHelper(
                            getContext(), (com.android.internal.view.menu.MenuBuilder) item.getSubMenu(), v);
                    sub.setGravity(Gravity.END);
                    sub.show();
                } else {
                    item.getMenu().performItemAction(item, 0);
                }
            });
            button.setOnLongClickListener(v -> true);
            return button;
        }

        /** Opens the overflow list (also the menu key's and openOptionsMenu's action). */
        boolean showOverflow() {
            if (mMenu == null) return false;
            com.android.internal.view.menu.MenuBuilder rest = mMenu;
            mOverflowPopup = new com.android.internal.view.menu.MenuPopupHelper(getContext(), rest,
                    mOverflow.getVisibility() == VISIBLE ? mOverflow : this);
            mOverflowPopup.setGravity(Gravity.END);
            mOverflowPopup.showOverflowOf(rest, mActionsShown());
            return true;
        }

        private java.util.Set<android.view.MenuItem> mActionsShown() {
            java.util.Set<android.view.MenuItem> shown = new java.util.HashSet<>();
            if (mMenu == null) return shown;
            int room = Math.max(2, Math.round((getWidth() > 0 ? getWidth() : 360 * mDp) / (2 * 48 * mDp)));
            for (com.android.internal.view.menu.MenuItemImpl item : mMenu.getVisibleItems()) {
                if (item.requiresActionButton() || (item.requestsActionButton() && room > 0)) {
                    room--;
                    shown.add(item);
                }
            }
            return shown;
        }

        void closeOverflow() {
            if (mOverflowPopup != null) mOverflowPopup.dismiss();
        }

        @Override
        public void draw(Canvas canvas) {
            super.draw(canvas);
            canvas.drawRect(0, getHeight() - 1, getWidth(), getHeight(), mShadow);
        }

        /** The Up arrow and the overflow dots, drawn in the bar's title color. */
        private final class Glyph extends View {
            static final int UP = 0;
            static final int OVERFLOW = 1;
            private final int mKind;
            private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

            Glyph(Context context, int kind) {
                super(context);
                mKind = kind;
                setClickable(true);
                setFocusable(true);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                int color = glyphColor();
                mPaint.setColor(isPressed() ? (color & 0x00FFFFFF) | 0x99000000 : color);
                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                float u = mDp;
                if (mKind == UP) {
                    mPaint.setStyle(Paint.Style.STROKE);
                    mPaint.setStrokeWidth(2 * u);
                    mPaint.setStrokeCap(Paint.Cap.SQUARE);
                    canvas.drawLine(cx - 8 * u, cy, cx + 8 * u, cy, mPaint);
                    canvas.drawLine(cx - 8 * u, cy, cx - 2 * u, cy - 6 * u, mPaint);
                    canvas.drawLine(cx - 8 * u, cy, cx - 2 * u, cy + 6 * u, mPaint);
                } else {
                    mPaint.setStyle(Paint.Style.FILL);
                    for (int i = -1; i <= 1; i++) canvas.drawCircle(cx, cy + i * 6 * u, 2 * u, mPaint);
                }
            }
        }
    }
}
