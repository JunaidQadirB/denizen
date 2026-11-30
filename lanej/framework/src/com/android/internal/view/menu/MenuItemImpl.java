package com.android.internal.view.menu;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.view.ActionProvider;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.SubMenu;
import android.view.View;

/** One item of a MenuBuilder. */
public class MenuItemImpl implements MenuItem {
    private final MenuBuilder mMenu;
    private final int mGroup;
    private final int mId;
    private final int mOrder;
    private CharSequence mTitle;
    private CharSequence mTitleCondensed;
    private Drawable mIcon;
    private int mIconRes;
    private Intent mIntent;
    private char mNumeric;
    private char mAlpha;
    private boolean mCheckable;
    private boolean mExclusive;
    private boolean mChecked;
    private boolean mVisible = true;
    private boolean mEnabled = true;
    private SubMenuBuilder mSubMenu;
    private OnMenuItemClickListener mClickListener;
    private OnActionExpandListener mExpandListener;
    private int mShowAsAction = SHOW_AS_ACTION_NEVER;
    private View mActionView;
    private ActionProvider mActionProvider;
    private boolean mExpanded;
    private ContextMenu.ContextMenuInfo mMenuInfo;
    private CharSequence mContentDescription;
    private CharSequence mTooltip;
    private ColorStateList mIconTint;
    private PorterDuff.Mode mIconTintMode;

    MenuItemImpl(MenuBuilder menu, int group, int id, int order, CharSequence title) {
        mMenu = menu;
        mGroup = group;
        mId = id;
        mOrder = order;
        mTitle = title;
    }

    public MenuBuilder getMenu() { return mMenu; }

    boolean invokeListener() {
        return mClickListener != null && mClickListener.onMenuItemClick(this);
    }

    @Override public int getItemId() { return mId; }
    @Override public int getGroupId() { return mGroup; }
    @Override public int getOrder() { return mOrder; }

    @Override
    public MenuItem setTitle(CharSequence title) {
        mTitle = title;
        if (mSubMenu != null) mSubMenu.setHeaderTitle(title);
        mMenu.onItemsChanged();
        return this;
    }

    @Override
    public MenuItem setTitle(int title) {
        return setTitle(mMenu.getContext().getResources().getText(title));
    }

    @Override public CharSequence getTitle() { return mTitle; }
    @Override public MenuItem setTitleCondensed(CharSequence title) { mTitleCondensed = title; return this; }
    @Override public CharSequence getTitleCondensed() { return mTitleCondensed != null ? mTitleCondensed : mTitle; }

    @Override
    public MenuItem setIcon(Drawable icon) {
        mIcon = icon;
        mIconRes = 0;
        mMenu.onItemsChanged();
        return this;
    }

    @Override
    public MenuItem setIcon(int iconRes) {
        mIconRes = iconRes;
        mIcon = null;
        mMenu.onItemsChanged();
        return this;
    }

    @Override
    public Drawable getIcon() {
        if (mIcon == null && mIconRes != 0) {
            mIcon = mMenu.getContext().getDrawable(mIconRes);
            mIconRes = 0;
        }
        return mIcon;
    }

    @Override public MenuItem setIntent(Intent intent) { mIntent = intent; return this; }
    @Override public Intent getIntent() { return mIntent; }

    @Override
    public MenuItem setShortcut(char numericChar, char alphaChar) {
        mNumeric = numericChar;
        mAlpha = Character.toLowerCase(alphaChar);
        return this;
    }

    @Override public MenuItem setNumericShortcut(char numericChar) { mNumeric = numericChar; return this; }
    @Override public char getNumericShortcut() { return mNumeric; }
    @Override public MenuItem setAlphabeticShortcut(char alphaChar) { mAlpha = Character.toLowerCase(alphaChar); return this; }
    @Override public char getAlphabeticShortcut() { return mAlpha; }

    @Override
    public MenuItem setCheckable(boolean checkable) {
        mCheckable = checkable;
        return this;
    }

    @Override public boolean isCheckable() { return mCheckable; }

    void setExclusive(boolean exclusive) { mExclusive = exclusive; }

    /** A radio-style item: checkable in a group where one is checked at a time. */
    public boolean isExclusiveCheckable() { return mCheckable && mExclusive; }

    @Override
    public MenuItem setChecked(boolean checked) {
        if (checked && isExclusiveCheckable()) mMenu.uncheckSiblings(this);
        mChecked = checked;
        return this;
    }

    void setCheckedInternal(boolean checked) { mChecked = checked; }

    @Override public boolean isChecked() { return mChecked; }

    @Override
    public MenuItem setVisible(boolean visible) {
        if (mVisible != visible) {
            mVisible = visible;
            mMenu.onItemsChanged();
        }
        return this;
    }

    @Override public boolean isVisible() { return mVisible; }

    @Override
    public MenuItem setEnabled(boolean enabled) {
        if (mEnabled != enabled) {
            mEnabled = enabled;
            mMenu.onItemsChanged();
        }
        return this;
    }

    @Override public boolean isEnabled() { return mEnabled; }
    @Override public boolean hasSubMenu() { return mSubMenu != null; }
    @Override public SubMenu getSubMenu() { return mSubMenu; }

    void setSubMenu(SubMenuBuilder sub) { mSubMenu = sub; }

    @Override
    public MenuItem setOnMenuItemClickListener(OnMenuItemClickListener l) {
        mClickListener = l;
        return this;
    }

    @Override public ContextMenu.ContextMenuInfo getMenuInfo() { return mMenuInfo; }
    void setMenuInfo(ContextMenu.ContextMenuInfo info) { mMenuInfo = info; }

    @Override
    public void setShowAsAction(int actionEnum) {
        mShowAsAction = actionEnum;
        mMenu.onItemsChanged();
    }

    @Override
    public MenuItem setShowAsActionFlags(int actionEnum) {
        setShowAsAction(actionEnum);
        return this;
    }

    public int getShowAsAction() { return mShowAsAction; }

    /** Shown in the bar rather than the overflow (always, or if room: the presenter decides room). */
    public boolean requestsActionButton() {
        return (mShowAsAction & (SHOW_AS_ACTION_ALWAYS | SHOW_AS_ACTION_IF_ROOM)) != 0;
    }

    public boolean requiresActionButton() { return (mShowAsAction & SHOW_AS_ACTION_ALWAYS) != 0; }
    public boolean showsTextAsAction() { return (mShowAsAction & SHOW_AS_ACTION_WITH_TEXT) != 0; }

    @Override
    public MenuItem setActionView(View view) {
        mActionView = view;
        mMenu.onItemsChanged();
        return this;
    }

    @Override
    public MenuItem setActionView(int resId) {
        return setActionView(LayoutInflater.from(mMenu.getContext()).inflate(resId, null, false));
    }

    @Override
    public View getActionView() {
        if (mActionView == null && mActionProvider != null) mActionView = mActionProvider.onCreateActionView(this);
        return mActionView;
    }

    @Override
    public MenuItem setActionProvider(ActionProvider actionProvider) {
        mActionProvider = actionProvider;
        return this;
    }

    @Override public ActionProvider getActionProvider() { return mActionProvider; }

    @Override
    public boolean expandActionView() {
        if (mExpanded || getActionView() == null) return false;
        if (mExpandListener != null && !mExpandListener.onMenuItemActionExpand(this)) return false;
        mExpanded = true;
        mMenu.onItemsChanged();
        return true;
    }

    @Override
    public boolean collapseActionView() {
        if (!mExpanded) return false;
        if (mExpandListener != null && !mExpandListener.onMenuItemActionCollapse(this)) return false;
        mExpanded = false;
        mMenu.onItemsChanged();
        return true;
    }

    @Override public boolean isActionViewExpanded() { return mExpanded; }

    @Override
    public MenuItem setOnActionExpandListener(OnActionExpandListener listener) {
        mExpandListener = listener;
        return this;
    }

    @Override public MenuItem setContentDescription(CharSequence d) { mContentDescription = d; return this; }
    @Override public CharSequence getContentDescription() { return mContentDescription; }
    @Override public MenuItem setTooltipText(CharSequence t) { mTooltip = t; return this; }
    @Override public CharSequence getTooltipText() { return mTooltip; }
    @Override public MenuItem setIconTintList(ColorStateList tint) { mIconTint = tint; return this; }
    @Override public ColorStateList getIconTintList() { return mIconTint; }
    @Override public MenuItem setIconTintMode(PorterDuff.Mode mode) { mIconTintMode = mode; return this; }
    @Override public PorterDuff.Mode getIconTintMode() { return mIconTintMode; }

    @Override
    public String toString() { return mTitle == null ? "" : mTitle.toString(); }
}
