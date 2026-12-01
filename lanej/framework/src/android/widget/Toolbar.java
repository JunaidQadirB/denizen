package android.widget;

import android.app.ActionBar;
import android.content.Context;
import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.CollapsibleActionView;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import com.android.internal.view.menu.MenuBuilder;
import com.android.internal.view.menu.MenuItemImpl;
import com.android.internal.view.menu.MenuPopupHelper;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A Material app bar that lives in the layout: a navigation button, a logo, a title and
 * subtitle, custom child views, then a menu's action items and an overflow button. It is
 * laid out as Android's Toolbar is: the navigation button and the menu at the edges, the
 * logo and title from the content inset (16dp, or 72dp after a navigation button), title
 * margins collapsing into the inset. A menu item that expands its action view (a
 * SearchView) takes the title's place behind a collapse arrow. Activity.setActionBar
 * makes it the activity's action bar. Left-to-right layout only.
 */
public class Toolbar extends ViewGroup {
    private static final int[] ATTRS = View.sorted(Attrs.title, Attrs.subtitle, Attrs.navigationIcon,
            Attrs.navigationContentDescription, Attrs.logo, Attrs.logoDescription, Attrs.titleTextAppearance,
            Attrs.subtitleTextAppearance, Attrs.titleTextColor, Attrs.subtitleTextColor, Attrs.contentInsetStart,
            Attrs.contentInsetEnd, Attrs.contentInsetLeft, Attrs.contentInsetRight,
            Attrs.contentInsetStartWithNavigation, Attrs.contentInsetEndWithActions, Attrs.titleMargin,
            Attrs.titleMarginStart, Attrs.titleMarginEnd, Attrs.titleMarginTop, Attrs.titleMarginBottom,
            Attrs.popupTheme, Attrs.gravity);
    private static final int UNDEFINED = Integer.MIN_VALUE;

    /** Told when a menu item is clicked (after the item's own listener declined it). */
    public interface OnMenuItemClickListener {
        boolean onMenuItemClick(MenuItem item);
    }

    /** A child's place in the bar: gravity picks its horizontal side (start by default). */
    public static class LayoutParams extends ActionBar.LayoutParams {
        static final int CUSTOM = 0;
        static final int SYSTEM = 1;
        static final int EXPANDED = 2;
        int mViewType = CUSTOM;

        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            TypedArray a = c.obtainStyledAttributes(attrs, new int[] {Attrs.layout_gravity});
            gravity = a.getIntAttr(Attrs.layout_gravity, Gravity.NO_GRAVITY);
            a.recycle();
        }

        public LayoutParams(int width, int height) {
            super(width, height);
            gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        }

        public LayoutParams(int width, int height, int gravity) {
            super(width, height, gravity);
        }

        public LayoutParams(int gravity) {
            this(WRAP_CONTENT, MATCH_PARENT, gravity);
        }

        public LayoutParams(LayoutParams source) {
            super(source);
            gravity = source.gravity;
            mViewType = source.mViewType;
        }

        public LayoutParams(ActionBar.LayoutParams source) {
            super(source);
            gravity = source.gravity;
        }

        public LayoutParams(ViewGroup.MarginLayoutParams source) {
            super(source);
        }

        public LayoutParams(ViewGroup.LayoutParams source) {
            super(source);
        }
    }

    private final float mDp;
    private ImageButton mNavButtonView;
    private ImageView mLogoView;
    private TextView mTitleTextView;
    private TextView mSubtitleTextView;
    private ImageButton mCollapseButtonView;
    private final MenuView mMenuView;
    private MenuBuilder mMenu;
    private Context mPopupContext;
    private int mPopupTheme;
    private int mTitleTextAppearance;
    private int mSubtitleTextAppearance;
    private ColorStateList mTitleTextColor;
    private ColorStateList mSubtitleTextColor;
    private CharSequence mTitleText;
    private CharSequence mSubtitleText;
    private int mContentInsetStart;
    private int mContentInsetEnd;
    private int mContentInsetStartWithNavigation;
    private int mContentInsetEndWithActions;
    private int mTitleMarginStart;
    private int mTitleMarginEnd;
    private int mTitleMarginTop;
    private int mTitleMarginBottom;
    private int mGravity = Gravity.START | Gravity.CENTER_VERTICAL;
    private final int mMaxButtonHeight;
    private OnMenuItemClickListener mOnMenuItemClickListener;
    private MenuItemImpl mExpandedItem;
    private View mExpandedActionView;
    private MenuPopupHelper mOverflowPopup;
    private Drawable mOverflowIcon;

    public Toolbar(Context context) {
        this(context, null);
    }

    public Toolbar(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.toolbarStyle);
    }

    public Toolbar(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public Toolbar(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mDp = getResources().getDisplayMetrics().density;
        mMaxButtonHeight = Math.round(56 * mDp);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mTitleTextAppearance = a.getResourceIdAttr(Attrs.titleTextAppearance, 0);
        mSubtitleTextAppearance = a.getResourceIdAttr(Attrs.subtitleTextAppearance, 0);
        mGravity = a.getIntAttr(Attrs.gravity, mGravity);
        int titleMargin = a.getDimensionPixelSizeAttr(Attrs.titleMargin, Math.round(4 * mDp));
        mTitleMarginStart = a.getDimensionPixelSizeAttr(Attrs.titleMarginStart, titleMargin);
        mTitleMarginEnd = a.getDimensionPixelSizeAttr(Attrs.titleMarginEnd, titleMargin);
        mTitleMarginTop = a.getDimensionPixelSizeAttr(Attrs.titleMarginTop, titleMargin);
        mTitleMarginBottom = a.getDimensionPixelSizeAttr(Attrs.titleMarginBottom, titleMargin);
        int insetStart = a.getDimensionPixelSizeAttr(Attrs.contentInsetStart, UNDEFINED);
        int insetEnd = a.getDimensionPixelSizeAttr(Attrs.contentInsetEnd, UNDEFINED);
        int insetLeft = a.getDimensionPixelSizeAttr(Attrs.contentInsetLeft, 0);
        int insetRight = a.getDimensionPixelSizeAttr(Attrs.contentInsetRight, 0);
        mContentInsetStart = insetStart != UNDEFINED ? insetStart : (insetLeft != 0 ? insetLeft : Math.round(16 * mDp));
        mContentInsetEnd = insetEnd != UNDEFINED ? insetEnd : insetRight;
        mContentInsetStartWithNavigation = a.getDimensionPixelSizeAttr(Attrs.contentInsetStartWithNavigation,
                Math.round(72 * mDp));
        mContentInsetEndWithActions = a.getDimensionPixelSizeAttr(Attrs.contentInsetEndWithActions, 0);
        if (getMinimumHeight() == 0) setMinimumHeight(actionBarSize(context));
        mMenuView = new MenuView(context);
        setPopupTheme(a.getResourceIdAttr(Attrs.popupTheme, 0));

        CharSequence title = a.getTextAttr(Attrs.title);
        if (!TextUtils.isEmpty(title)) setTitle(title);
        CharSequence subtitle = a.getTextAttr(Attrs.subtitle);
        if (!TextUtils.isEmpty(subtitle)) setSubtitle(subtitle);
        if (a.hasAttr(Attrs.titleTextColor)) setTitleTextColor(a.getColorAttr(Attrs.titleTextColor, 0xFFFFFFFF));
        if (a.hasAttr(Attrs.subtitleTextColor)) setSubtitleTextColor(a.getColorAttr(Attrs.subtitleTextColor, 0xFFFFFFFF));
        Drawable nav = a.getDrawableAttr(Attrs.navigationIcon);
        if (nav != null) setNavigationIcon(nav);
        CharSequence navDesc = a.getTextAttr(Attrs.navigationContentDescription);
        if (!TextUtils.isEmpty(navDesc)) setNavigationContentDescription(navDesc);
        Drawable logo = a.getDrawableAttr(Attrs.logo);
        if (logo != null) setLogo(logo);
        CharSequence logoDesc = a.getTextAttr(Attrs.logoDescription);
        if (!TextUtils.isEmpty(logoDesc)) setLogoDescription(logoDesc);
        a.recycle();
    }

    private static int actionBarSize(Context context) {
        TypedValue v = new TypedValue();
        if (context.getTheme().resolveAttribute(Attrs.actionBarSize, v, true) && v.type == TypedValue.TYPE_DIMENSION) {
            return TypedValue.complexToDimensionPixelSize(v.data, context.getResources().getDisplayMetrics());
        }
        return Math.round(56 * context.getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------------- title and subtitle

    public void setTitle(int resId) { setTitle(getContext().getText(resId)); }

    public void setTitle(CharSequence title) {
        if (!TextUtils.isEmpty(title)) {
            if (mTitleTextView == null) {
                mTitleTextView = newTitleView(mTitleTextAppearance, mTitleTextColor);
            }
            if (mTitleTextView.getParent() != this) addSystemView(mTitleTextView);
        } else if (mTitleTextView != null && mTitleTextView.getParent() == this) {
            removeView(mTitleTextView);
        }
        if (mTitleTextView != null) mTitleTextView.setText(title);
        mTitleText = title;
    }

    public CharSequence getTitle() { return mTitleText; }

    public void setSubtitle(int resId) { setSubtitle(getContext().getText(resId)); }

    public void setSubtitle(CharSequence subtitle) {
        if (!TextUtils.isEmpty(subtitle)) {
            if (mSubtitleTextView == null) {
                mSubtitleTextView = newTitleView(mSubtitleTextAppearance, mSubtitleTextColor);
            }
            if (mSubtitleTextView.getParent() != this) addSystemView(mSubtitleTextView);
        } else if (mSubtitleTextView != null && mSubtitleTextView.getParent() == this) {
            removeView(mSubtitleTextView);
        }
        if (mSubtitleTextView != null) mSubtitleTextView.setText(subtitle);
        mSubtitleText = subtitle;
    }

    public CharSequence getSubtitle() { return mSubtitleText; }

    private TextView newTitleView(int appearance, ColorStateList color) {
        TextView t = new TextView(getContext());
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        if (appearance != 0) t.setTextAppearance(getContext(), appearance);
        if (color != null) t.setTextColor(color);
        return t;
    }

    public void setTitleTextAppearance(Context context, int resId) {
        mTitleTextAppearance = resId;
        if (mTitleTextView != null) mTitleTextView.setTextAppearance(context, resId);
    }

    public void setSubtitleTextAppearance(Context context, int resId) {
        mSubtitleTextAppearance = resId;
        if (mSubtitleTextView != null) mSubtitleTextView.setTextAppearance(context, resId);
    }

    public void setTitleTextColor(int color) {
        mTitleTextColor = ColorStateList.valueOf(color);
        if (mTitleTextView != null) mTitleTextView.setTextColor(color);
        mMenuView.invalidateGlyphs();
    }

    public void setSubtitleTextColor(int color) {
        mSubtitleTextColor = ColorStateList.valueOf(color);
        if (mSubtitleTextView != null) mSubtitleTextView.setTextColor(color);
    }

    /** @hide The color glyphs (overflow dots, the collapse arrow, decor tabs) are drawn in: the title's. */
    public int glyphColor() {
        if (mTitleTextColor != null) return mTitleTextColor.getDefaultColor();
        if (mTitleTextView != null) return mTitleTextView.getCurrentTextColor();
        TypedValue v = new TypedValue();
        if (getContext().getTheme().resolveAttribute(Attrs.textColorPrimary, v, true)) {
            if (v.type >= TypedValue.TYPE_FIRST_COLOR_INT && v.type <= TypedValue.TYPE_LAST_COLOR_INT) return v.data;
            if (v.resourceId != 0) {
                try {
                    return getContext().getColorStateList(v.resourceId).getDefaultColor();
                } catch (RuntimeException e) {
                    return 0xDE000000;
                }
            }
        }
        return 0xDE000000;
    }

    public int getTitleMarginStart() { return mTitleMarginStart; }
    public void setTitleMarginStart(int margin) { mTitleMarginStart = margin; requestLayout(); }
    public int getTitleMarginTop() { return mTitleMarginTop; }
    public void setTitleMarginTop(int margin) { mTitleMarginTop = margin; requestLayout(); }
    public int getTitleMarginEnd() { return mTitleMarginEnd; }
    public void setTitleMarginEnd(int margin) { mTitleMarginEnd = margin; requestLayout(); }
    public int getTitleMarginBottom() { return mTitleMarginBottom; }
    public void setTitleMarginBottom(int margin) { mTitleMarginBottom = margin; requestLayout(); }

    public void setTitleMargin(int start, int top, int end, int bottom) {
        mTitleMarginStart = start;
        mTitleMarginTop = top;
        mTitleMarginEnd = end;
        mTitleMarginBottom = bottom;
        requestLayout();
    }

    // ---------------------------------------------------------------- navigation and logo

    private void ensureNavButtonView() {
        if (mNavButtonView != null) return;
        mNavButtonView = newButton();
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        mNavButtonView.setLayoutParams(lp);
    }

    private ImageButton newButton() {
        ImageButton b = new ImageButton(getContext(), null, 0);
        b.setScaleType(ImageView.ScaleType.CENTER);
        b.setMinimumWidth(Math.round(56 * mDp));
        b.setMinimumHeight(Math.round(48 * mDp));
        TypedValue v = new TypedValue();
        if (getContext().getTheme().resolveAttribute(Attrs.selectableItemBackground, v, true) && v.resourceId != 0) {
            b.setBackgroundResource(v.resourceId);
        } else {
            b.setBackground(null);
        }
        return b;
    }

    public void setNavigationIcon(int resId) { setNavigationIcon(getContext().getDrawable(resId)); }

    public void setNavigationIcon(Drawable icon) {
        if (icon != null) {
            ensureNavButtonView();
            if (mNavButtonView.getParent() != this) addSystemView(mNavButtonView);
        } else if (mNavButtonView != null && mNavButtonView.getParent() == this) {
            removeView(mNavButtonView);
        }
        if (mNavButtonView != null) mNavButtonView.setImageDrawable(icon);
    }

    public Drawable getNavigationIcon() { return mNavButtonView != null ? mNavButtonView.getDrawable() : null; }

    public void setNavigationOnClickListener(OnClickListener listener) {
        ensureNavButtonView();
        mNavButtonView.setOnClickListener(listener);
    }

    public void setNavigationContentDescription(int resId) {
        setNavigationContentDescription(resId != 0 ? getContext().getText(resId) : null);
    }

    public void setNavigationContentDescription(CharSequence description) {
        if (!TextUtils.isEmpty(description)) ensureNavButtonView();
        if (mNavButtonView != null) mNavButtonView.setContentDescription(description);
    }

    public CharSequence getNavigationContentDescription() {
        return mNavButtonView != null ? mNavButtonView.getContentDescription() : null;
    }

    public void setLogo(int resId) { setLogo(getContext().getDrawable(resId)); }

    public void setLogo(Drawable drawable) {
        if (drawable != null) {
            if (mLogoView == null) {
                mLogoView = new ImageView(getContext());
                mLogoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                mLogoView.setAdjustViewBounds(true);
                mLogoView.setMaxHeight(Math.round(40 * mDp));
            }
            if (mLogoView.getParent() != this) addSystemView(mLogoView);
        } else if (mLogoView != null && mLogoView.getParent() == this) {
            removeView(mLogoView);
        }
        if (mLogoView != null) mLogoView.setImageDrawable(drawable);
    }

    public Drawable getLogo() { return mLogoView != null ? mLogoView.getDrawable() : null; }

    public void setLogoDescription(int resId) { setLogoDescription(getContext().getText(resId)); }

    public void setLogoDescription(CharSequence description) {
        if (!TextUtils.isEmpty(description) && mLogoView == null) setLogo(null);
        if (mLogoView != null) mLogoView.setContentDescription(description);
    }

    public CharSequence getLogoDescription() { return mLogoView != null ? mLogoView.getContentDescription() : null; }

    // ---------------------------------------------------------------- content insets

    public void setContentInsetsRelative(int contentInsetStart, int contentInsetEnd) {
        mContentInsetStart = contentInsetStart;
        mContentInsetEnd = contentInsetEnd;
        requestLayout();
    }

    public void setContentInsetsAbsolute(int contentInsetLeft, int contentInsetRight) {
        setContentInsetsRelative(contentInsetLeft, contentInsetRight);
    }

    public int getContentInsetStart() { return mContentInsetStart; }
    public int getContentInsetEnd() { return mContentInsetEnd; }
    public int getContentInsetLeft() { return mContentInsetStart; }
    public int getContentInsetRight() { return mContentInsetEnd; }
    public int getContentInsetStartWithNavigation() { return mContentInsetStartWithNavigation; }

    public void setContentInsetStartWithNavigation(int insetStartWithNavigation) {
        mContentInsetStartWithNavigation = Math.max(0, insetStartWithNavigation);
        requestLayout();
    }

    public int getContentInsetEndWithActions() { return mContentInsetEndWithActions; }

    public void setContentInsetEndWithActions(int insetEndWithActions) {
        mContentInsetEndWithActions = Math.max(0, insetEndWithActions);
        requestLayout();
    }

    private boolean hasNavigation() {
        return shouldLayout(mNavButtonView) || shouldLayout(mCollapseButtonView);
    }

    public int getCurrentContentInsetStart() {
        return hasNavigation() ? Math.max(mContentInsetStart, mContentInsetStartWithNavigation) : mContentInsetStart;
    }

    public int getCurrentContentInsetEnd() {
        return mMenuView.getChildCount() > 0 ? Math.max(mContentInsetEnd, mContentInsetEndWithActions) : mContentInsetEnd;
    }

    public int getCurrentContentInsetLeft() { return getCurrentContentInsetStart(); }
    public int getCurrentContentInsetRight() { return getCurrentContentInsetEnd(); }

    // ---------------------------------------------------------------- menu

    /** The toolbar's menu, made on first use. */
    public Menu getMenu() {
        ensureMenu();
        return mMenu;
    }

    private void ensureMenu() {
        if (mMenu != null) return;
        MenuBuilder menu = new MenuBuilder(getContext());
        menu.setCallback((m, item) -> mOnMenuItemClickListener != null && mOnMenuItemClickListener.onMenuItemClick(item));
        attachMenu(menu);
    }

    /**
     * @hide Shows another MenuBuilder (the activity's options menu when this is its action
     * bar); its callback stays the caller's.
     */
    public void setMenu(MenuBuilder menu) {
        if (menu == null) {
            if (mMenu != null) mMenu.setOnChangedListener(null);
            collapseActionView();
            mMenu = null;
            mMenuView.rebuild();
            return;
        }
        attachMenu(menu);
    }

    private void attachMenu(MenuBuilder menu) {
        if (mMenu != null && mMenu != menu) mMenu.setOnChangedListener(null);
        if (mExpandedItem != null && mExpandedItem.getMenu() != menu) collapseActionView();
        mMenu = menu;
        menu.setOnChangedListener(this::onMenuChanged);
        if (mMenuView.getParent() != this) addSystemView(mMenuView);
        mMenuView.rebuild();
    }

    /** Items were added, removed or changed; an action view may have expanded or collapsed. */
    private void onMenuChanged() {
        MenuItemImpl expanded = null;
        if (mMenu != null) {
            for (MenuItemImpl item : mMenu.getVisibleItems()) {
                if (item.isActionViewExpanded() && item.getActionView() != null) {
                    expanded = item;
                    break;
                }
            }
        }
        if (expanded != mExpandedItem) setExpandedItem(expanded);
        mMenuView.rebuild();
    }

    public void inflateMenu(int resId) {
        new MenuInflater(getContext()).inflate(resId, getMenu());
    }

    public void setOnMenuItemClickListener(OnMenuItemClickListener listener) {
        mOnMenuItemClickListener = listener;
    }

    public boolean isOverflowMenuShowing() {
        return mOverflowPopup != null && mOverflowPopup.isShowing();
    }

    public boolean showOverflowMenu() {
        if (mMenu == null) return false;
        mOverflowPopup = new MenuPopupHelper(popupContext(), mMenu,
                mMenuView.mOverflow.getParent() == mMenuView ? mMenuView.mOverflow : this);
        mOverflowPopup.setGravity(Gravity.END);
        mOverflowPopup.showOverflowOf(mMenu, mMenuView.shownInBar());
        return true;
    }

    public boolean hideOverflowMenu() {
        if (mOverflowPopup == null) return false;
        mOverflowPopup.dismiss();
        mOverflowPopup = null;
        return true;
    }

    public void dismissPopupMenus() { hideOverflowMenu(); }

    private Context popupContext() {
        return mPopupContext != null ? mPopupContext : getContext();
    }

    public void setPopupTheme(int resId) {
        if (mPopupTheme == resId) return;
        mPopupTheme = resId;
        mPopupContext = resId == 0 ? null : new ContextThemeWrapper(getContext(), resId);
    }

    public int getPopupTheme() { return mPopupTheme; }

    public void setOverflowIcon(Drawable icon) {
        mOverflowIcon = icon;
        mMenuView.invalidateGlyphs();
    }

    public Drawable getOverflowIcon() { return mOverflowIcon; }

    // ---------------------------------------------------------------- expanded action views

    public boolean hasExpandedActionView() { return mExpandedItem != null; }

    public void collapseActionView() {
        if (mExpandedItem != null) mExpandedItem.collapseActionView();
    }

    private void setExpandedItem(MenuItemImpl item) {
        if (mExpandedActionView != null) {
            if (mExpandedActionView instanceof CollapsibleActionView) {
                ((CollapsibleActionView) mExpandedActionView).onActionViewCollapsed();
            }
            removeView(mExpandedActionView);
            if (mCollapseButtonView != null) removeView(mCollapseButtonView);
            mExpandedActionView = null;
        }
        mExpandedItem = item;
        if (item == null) {
            setSystemViewsVisible(true);
            return;
        }
        View view = item.getActionView();
        if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
        if (mCollapseButtonView == null) {
            mCollapseButtonView = newButton();
            mCollapseButtonView.setImageDrawable(upIndicator(getContext(), glyphColor()));
            mCollapseButtonView.setContentDescription("Collapse");
            mCollapseButtonView.setOnClickListener(v -> collapseActionView());
        }
        LayoutParams buttonLp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonLp.mViewType = LayoutParams.EXPANDED;
        addView(mCollapseButtonView, buttonLp);
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        lp.mViewType = LayoutParams.EXPANDED;
        addView(view, lp);
        mExpandedActionView = view;
        setSystemViewsVisible(false);
        if (view instanceof CollapsibleActionView) ((CollapsibleActionView) view).onActionViewExpanded();
    }

    /** While an action view is expanded, only it, its collapse arrow and the menu show. */
    private void setSystemViewsVisible(boolean visible) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.mViewType == LayoutParams.EXPANDED || child == mMenuView) continue;
            child.setVisibility(visible ? VISIBLE : GONE);
        }
    }

    /** @hide The Up button's icon for this toolbar (ToolbarActionBar's DISPLAY_HOME_AS_UP). */
    public static Drawable upIndicatorFor(Toolbar toolbar) {
        return upIndicator(toolbar.getContext(), toolbar.glyphColor());
    }

    /** The theme's homeAsUpIndicator, else an arrow drawn in color. */
    static Drawable upIndicator(Context context, int color) {
        TypedValue v = new TypedValue();
        if (context.getTheme().resolveAttribute(Attrs.homeAsUpIndicator, v, true) && v.resourceId != 0) {
            try {
                Drawable d = context.getDrawable(v.resourceId);
                if (d != null) return d;
            } catch (RuntimeException e) {
                android.util.Log.w("Toolbar", "homeAsUpIndicator: " + e);
            }
        }
        return new ArrowDrawable(context.getResources().getDisplayMetrics().density, color);
    }

    // ---------------------------------------------------------------- children

    private void addSystemView(View v) {
        ViewGroup.LayoutParams vlp = v.getLayoutParams();
        LayoutParams lp;
        if (vlp == null) {
            lp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        } else if (!(vlp instanceof LayoutParams)) {
            lp = new LayoutParams(vlp);
        } else {
            lp = (LayoutParams) vlp;
        }
        lp.mViewType = LayoutParams.SYSTEM;
        addView(v, lp);
        if (mExpandedItem != null && v != mMenuView) v.setVisibility(GONE);
    }

    private boolean shouldLayout(View view) {
        return view != null && view.getParent() == this && view.getVisibility() != GONE;
    }

    @Override
    protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof LayoutParams;
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    @Override
    protected LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
        if (p instanceof LayoutParams) return new LayoutParams((LayoutParams) p);
        if (p instanceof ActionBar.LayoutParams) return new LayoutParams((ActionBar.LayoutParams) p);
        if (p instanceof MarginLayoutParams) return new LayoutParams((MarginLayoutParams) p);
        return new LayoutParams(p);
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    // ---------------------------------------------------------------- measure and layout

    private int horizontalMargins(View v) {
        MarginLayoutParams lp = (MarginLayoutParams) v.getLayoutParams();
        return lp.leftMargin + lp.rightMargin;
    }

    private int verticalMargins(View v) {
        MarginLayoutParams lp = (MarginLayoutParams) v.getLayoutParams();
        return lp.topMargin + lp.bottomMargin;
    }

    /** Measures a child within the width left over, returning the width it takes (margins included). */
    private int measureIn(View child, int widthSpec, int widthUsed, int heightSpec, int heightLimit) {
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        int childWidthSpec = getChildMeasureSpec(widthSpec,
                mPaddingLeft + mPaddingRight + lp.leftMargin + lp.rightMargin + widthUsed, lp.width);
        int childHeightSpec = getChildMeasureSpec(heightSpec,
                mPaddingTop + mPaddingBottom + lp.topMargin + lp.bottomMargin, lp.height);
        if (heightLimit >= 0 && MeasureSpec.getMode(childHeightSpec) != MeasureSpec.EXACTLY) {
            int size = MeasureSpec.getMode(childHeightSpec) == MeasureSpec.UNSPECIFIED ? heightLimit
                    : Math.min(MeasureSpec.getSize(childHeightSpec), heightLimit);
            childHeightSpec = MeasureSpec.makeMeasureSpec(size, MeasureSpec.AT_MOST);
        }
        child.measure(childWidthSpec, childHeightSpec);
        return child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = 0;
        int height = 0;
        int startInset = getCurrentContentInsetStart();
        int endInset = getCurrentContentInsetEnd();

        int navWidth = 0;
        for (View nav : new View[] {mNavButtonView, mCollapseButtonView}) {
            if (!shouldLayout(nav)) continue;
            navWidth += measureIn(nav, widthMeasureSpec, width + navWidth, heightMeasureSpec, mMaxButtonHeight);
            height = Math.max(height, nav.getMeasuredHeight() + verticalMargins(nav));
        }
        width += Math.max(startInset, navWidth);

        int menuWidth = 0;
        if (shouldLayout(mMenuView)) {
            menuWidth = measureIn(mMenuView, widthMeasureSpec, width, heightMeasureSpec, mMaxButtonHeight);
            height = Math.max(height, mMenuView.getMeasuredHeight() + verticalMargins(mMenuView));
        }
        width += Math.max(endInset, menuWidth);

        if (shouldLayout(mExpandedActionView)) {
            width += measureIn(mExpandedActionView, widthMeasureSpec, width, heightMeasureSpec, -1);
            height = Math.max(height, mExpandedActionView.getMeasuredHeight() + verticalMargins(mExpandedActionView));
        }
        if (shouldLayout(mLogoView)) {
            width += measureIn(mLogoView, widthMeasureSpec, width, heightMeasureSpec, -1);
            height = Math.max(height, mLogoView.getMeasuredHeight() + verticalMargins(mLogoView));
        }

        // Custom views before the title so the title takes what is left, as Android does.
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.mViewType != LayoutParams.CUSTOM || child.getVisibility() == GONE) continue;
            width += measureIn(child, widthMeasureSpec, width, heightMeasureSpec, -1);
            height = Math.max(height, child.getMeasuredHeight() + verticalMargins(child));
        }

        int titleWidth = 0;
        int titleHeight = 0;
        int titleMargins = mTitleMarginStart + mTitleMarginEnd;
        for (View t : new View[] {mTitleTextView, mSubtitleTextView}) {
            if (!shouldLayout(t)) continue;
            titleWidth = Math.max(titleWidth, measureIn(t, widthMeasureSpec, width + titleMargins, heightMeasureSpec, -1));
            titleHeight += t.getMeasuredHeight() + verticalMargins(t);
        }
        if (titleHeight > 0) {
            width += titleWidth + titleMargins;
            height = Math.max(height, titleHeight + mTitleMarginTop + mTitleMarginBottom);
        }

        width += mPaddingLeft + mPaddingRight;
        height += mPaddingTop + mPaddingBottom;
        setMeasuredDimension(resolveSize(Math.max(width, getSuggestedMinimumWidth()), widthMeasureSpec),
                resolveSize(Math.max(height, getSuggestedMinimumHeight()), heightMeasureSpec));
    }

    /** Top of a child given its gravity within the bar's height (buttons within maxButtonHeight). */
    private int childTop(View child, int gravity) {
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        int childHeight = child.getMeasuredHeight();
        int height = getHeight();
        switch (gravity & Gravity.VERTICAL_GRAVITY_MASK) {
            case Gravity.TOP:
                return mPaddingTop + lp.topMargin;
            case Gravity.BOTTOM:
                return height - mPaddingBottom - childHeight - lp.bottomMargin;
            default: {
                int space = height - mPaddingTop - mPaddingBottom;
                int spaceAbove = Math.max(lp.topMargin, (space - childHeight) / 2);
                int spaceBelow = space - childHeight - spaceAbove;
                if (spaceBelow < lp.bottomMargin) spaceAbove = Math.max(0, spaceAbove - (lp.bottomMargin - spaceBelow));
                return mPaddingTop + spaceAbove;
            }
        }
    }

    private int verticalGravity(View child) {
        int g = ((LayoutParams) child.getLayoutParams()).gravity & Gravity.VERTICAL_GRAVITY_MASK;
        return g != 0 ? g : (mGravity & Gravity.VERTICAL_GRAVITY_MASK);
    }

    /** A button sits in the top maxButtonHeight, centered there (Android's buttonGravity top). */
    private int buttonTop(View child) {
        int band = Math.min(getHeight() - mPaddingTop - mPaddingBottom, mMaxButtonHeight);
        return mPaddingTop + Math.max(0, (band - child.getMeasuredHeight()) / 2);
    }

    private int layoutLeft(View child, int left, int[] collapsing, int top) {
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        int l = lp.leftMargin - collapsing[0];
        left += Math.max(0, l);
        collapsing[0] = Math.max(0, -l);
        int w = child.getMeasuredWidth();
        child.layout(left, top, left + w, top + child.getMeasuredHeight());
        return left + w + lp.rightMargin;
    }

    private int layoutRight(View child, int right, int[] collapsing, int top) {
        MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
        int r = lp.rightMargin - collapsing[1];
        right -= Math.max(0, r);
        collapsing[1] = Math.max(0, -r);
        int w = child.getMeasuredWidth();
        child.layout(right - w, top, right, top + child.getMeasuredHeight());
        return right - w - lp.leftMargin;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = getWidth();
        int left = mPaddingLeft;
        int right = width - mPaddingRight;
        int[] collapsing = new int[2];

        if (shouldLayout(mNavButtonView)) left = layoutLeft(mNavButtonView, left, collapsing, buttonTop(mNavButtonView));
        if (shouldLayout(mCollapseButtonView)) {
            left = layoutLeft(mCollapseButtonView, left, collapsing, buttonTop(mCollapseButtonView));
        }
        if (shouldLayout(mMenuView)) right = layoutRight(mMenuView, right, collapsing, buttonTop(mMenuView));

        int insetLeft = getCurrentContentInsetLeft();
        int insetRight = getCurrentContentInsetRight();
        collapsing[0] = Math.max(0, insetLeft - left);
        collapsing[1] = Math.max(0, insetRight - (width - mPaddingRight - right));
        left = Math.max(left, insetLeft);
        right = Math.min(right, width - mPaddingRight - insetRight);

        if (shouldLayout(mExpandedActionView)) {
            left = layoutLeft(mExpandedActionView, left, collapsing,
                    childTop(mExpandedActionView, verticalGravity(mExpandedActionView)));
        }
        if (shouldLayout(mLogoView)) left = layoutLeft(mLogoView, left, collapsing, childTop(mLogoView, Gravity.CENTER_VERTICAL));

        boolean layoutTitle = shouldLayout(mTitleTextView);
        boolean layoutSubtitle = shouldLayout(mSubtitleTextView);
        if (layoutTitle || layoutSubtitle) left = layoutTitles(left, right, collapsing, layoutTitle, layoutSubtitle);

        // Custom views: start-gravity ones after the title, end ones before the menu, centered ones centered.
        List<View> centered = new ArrayList<>();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            if (lp.mViewType != LayoutParams.CUSTOM || child.getVisibility() == GONE) continue;
            int hg = Gravity.getAbsoluteGravity(lp.gravity, getLayoutDirection()) & Gravity.HORIZONTAL_GRAVITY_MASK;
            int top = childTop(child, verticalGravity(child));
            if (hg == Gravity.RIGHT) {
                right = layoutRight(child, right, collapsing, top);
            } else if (hg == Gravity.CENTER_HORIZONTAL) {
                centered.add(child);
            } else {
                left = layoutLeft(child, left, collapsing, top);
            }
        }
        for (View child : centered) {
            MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
            int w = child.getMeasuredWidth();
            int cl = Math.max(left + lp.leftMargin, Math.min(right - lp.rightMargin - w, (width - w) / 2));
            int top = childTop(child, verticalGravity(child));
            child.layout(cl, top, cl + w, top + child.getMeasuredHeight());
            left = cl + w + lp.rightMargin;
        }
    }

    /** The title above the subtitle, as a block placed by the bar's gravity, after the start title margin. */
    private int layoutTitles(int left, int right, int[] collapsing, boolean layoutTitle, boolean layoutSubtitle) {
        int titleHeight = 0;
        if (layoutTitle) titleHeight += mTitleTextView.getMeasuredHeight() + verticalMargins(mTitleTextView);
        if (layoutSubtitle) titleHeight += mSubtitleTextView.getMeasuredHeight() + verticalMargins(mSubtitleTextView);
        int height = getHeight();
        int titleTop;
        switch (mGravity & Gravity.VERTICAL_GRAVITY_MASK) {
            case Gravity.TOP:
                titleTop = mPaddingTop + mTitleMarginTop;
                break;
            case Gravity.BOTTOM:
                titleTop = height - mPaddingBottom - mTitleMarginBottom - titleHeight;
                break;
            default: {
                int space = height - mPaddingTop - mPaddingBottom;
                int spaceAbove = (space - titleHeight) / 2;
                if (spaceAbove < mTitleMarginTop) {
                    spaceAbove = mTitleMarginTop;
                } else {
                    int spaceBelow = space - titleHeight - spaceAbove;
                    if (spaceBelow < mTitleMarginBottom) {
                        spaceAbove = Math.max(0, spaceAbove - (mTitleMarginBottom - spaceBelow));
                    }
                }
                titleTop = mPaddingTop + spaceAbove;
            }
        }
        boolean titleHasWidth = (layoutTitle && mTitleTextView.getMeasuredWidth() > 0)
                || (layoutSubtitle && mSubtitleTextView.getMeasuredWidth() > 0);
        int ld = (titleHasWidth ? mTitleMarginStart : 0) - collapsing[0];
        left += Math.max(0, ld);
        collapsing[0] = Math.max(0, -ld);
        int maxRight = right - mTitleMarginEnd;
        int titleRight = left;
        for (TextView v : new TextView[] {layoutTitle ? mTitleTextView : null, layoutSubtitle ? mSubtitleTextView : null}) {
            if (v == null) continue;
            MarginLayoutParams lp = (MarginLayoutParams) v.getLayoutParams();
            titleTop += lp.topMargin;
            int w = Math.min(v.getMeasuredWidth(), Math.max(0, maxRight - left));
            v.layout(left, titleTop, left + w, titleTop + v.getMeasuredHeight());
            titleTop += v.getMeasuredHeight() + lp.bottomMargin;
            titleRight = Math.max(titleRight, left + w + mTitleMarginEnd);
        }
        return titleHasWidth ? titleRight : left;
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return Toolbar.class.getName();
    }

    // ---------------------------------------------------------------- the menu's row of buttons

    /** The menu's action items (as many as fit about half the bar) and the overflow button for the rest. */
    private final class MenuView extends LinearLayout {
        final View mOverflow;
        private final List<MenuItemImpl> mShown = new ArrayList<>();

        MenuView(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            mOverflow = new Glyph(context);
            mOverflow.setContentDescription("More options");
            mOverflow.setOnClickListener(v -> showOverflowMenu());
        }

        void invalidateGlyphs() {
            mOverflow.invalidate();
            if (mCollapseButtonView != null) mCollapseButtonView.invalidate();
        }

        Set<MenuItem> shownInBar() {
            return new HashSet<>(mShown);
        }

        private int room() {
            float barWidth = Toolbar.this.getWidth() > 0 ? Toolbar.this.getWidth() : 360 * mDp;
            return Math.max(2, Math.round(barWidth / (2 * 48 * mDp)));
        }

        void rebuild() {
            if (mOverflowPopup != null) hideOverflowMenu();
            removeAllViews();
            mShown.clear();
            boolean overflow = false;
            if (mMenu != null) {
                int room = room();
                for (MenuItemImpl item : mMenu.getVisibleItems()) {
                    boolean inBar = item.requiresActionButton() || (item.requestsActionButton() && room > 0);
                    if (!inBar) {
                        overflow = true;
                        continue;
                    }
                    room--;
                    mShown.add(item);
                    if (item == mExpandedItem) continue;  // its view is in the title's place
                    addView(actionButton(item));
                }
            }
            if (overflow) addView(mOverflow, new LinearLayout.LayoutParams(Math.round(48 * mDp), mMaxButtonHeight));
            requestLayout();
        }

        private View actionButton(MenuItemImpl item) {
            View custom = item.getActionView();
            boolean collapsible = (item.getShowAsAction() & MenuItem.SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW) != 0;
            if (custom != null && !collapsible) {
                if (custom.getParent() instanceof ViewGroup) ((ViewGroup) custom.getParent()).removeView(custom);
                return custom;
            }
            Drawable icon = item.getIcon();
            View button;
            if (icon != null && !item.showsTextAsAction()) {
                ImageView image = new ImageView(getContext());
                image.setImageDrawable(icon.mutate());
                image.setScaleType(ImageView.ScaleType.CENTER);
                if (item.getIconTintList() != null) image.setImageTintList(item.getIconTintList());
                image.setLayoutParams(new LinearLayout.LayoutParams(Math.round(48 * mDp), mMaxButtonHeight));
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
                text.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, mMaxButtonHeight));
                button = text;
            }
            button.setEnabled(item.isEnabled());
            button.setAlpha(item.isEnabled() ? 1f : 0.4f);
            button.setClickable(true);
            TypedValue v = new TypedValue();
            if (getContext().getTheme().resolveAttribute(Attrs.selectableItemBackground, v, true) && v.resourceId != 0) {
                button.setBackgroundResource(v.resourceId);
            }
            button.setOnClickListener(clicked -> {
                if (item.hasSubMenu()) {
                    MenuPopupHelper sub = new MenuPopupHelper(popupContext(), (MenuBuilder) item.getSubMenu(), clicked);
                    sub.setGravity(Gravity.END);
                    sub.show();
                } else if (!item.getMenu().performItemAction(item, 0) && custom != null) {
                    item.expandActionView();
                }
            });
            button.setOnLongClickListener(clicked -> true);
            return button;
        }

        /** The overflow dots, in the title's color (or the app's overflow icon). */
        private final class Glyph extends View {
            private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

            Glyph(Context context) {
                super(context);
                setClickable(true);
                setFocusable(true);
                TypedValue v = new TypedValue();
                if (context.getTheme().resolveAttribute(Attrs.selectableItemBackground, v, true) && v.resourceId != 0) {
                    setBackgroundResource(v.resourceId);
                }
            }

            @Override
            protected void onDraw(Canvas canvas) {
                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                if (mOverflowIcon != null) {
                    int w = Math.max(0, mOverflowIcon.getIntrinsicWidth());
                    int h = Math.max(0, mOverflowIcon.getIntrinsicHeight());
                    mOverflowIcon.setBounds(Math.round(cx - w / 2f), Math.round(cy - h / 2f),
                            Math.round(cx + w / 2f), Math.round(cy + h / 2f));
                    mOverflowIcon.draw(canvas);
                    return;
                }
                int color = glyphColor();
                mPaint.setColor(isPressed() ? (color & 0x00FFFFFF) | 0x99000000 : color);
                for (int i = -1; i <= 1; i++) canvas.drawCircle(cx, cy + i * 6 * mDp, 2 * mDp, mPaint);
            }
        }
    }

    /** A left arrow, 24dp, drawn in one color: the collapse and Up button when the theme has none. */
    static final class ArrowDrawable extends Drawable {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float mDp;

        ArrowDrawable(float dp, int color) {
            mDp = dp;
            mPaint.setColor(color);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(2 * dp);
            mPaint.setStrokeCap(Paint.Cap.SQUARE);
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float u = mDp;
            canvas.drawLine(cx - 8 * u, cy, cx + 8 * u, cy, mPaint);
            canvas.drawLine(cx - 8 * u, cy, cx - 2 * u, cy - 6 * u, mPaint);
            canvas.drawLine(cx - 8 * u, cy, cx - 2 * u, cy + 6 * u, mPaint);
        }

        @Override public int getIntrinsicWidth() { return Math.round(24 * mDp); }
        @Override public int getIntrinsicHeight() { return Math.round(24 * mDp); }
        @Override public void setAlpha(int alpha) { mPaint.setAlpha(alpha); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        @Override public void setColorFilter(android.graphics.ColorFilter colorFilter) { mPaint.setColorFilter(colorFilter); }
    }
}
