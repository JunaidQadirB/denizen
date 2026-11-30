package com.android.internal.view.menu;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.MenuItem;
import android.view.SubMenu;
import android.view.View;

/** The menu of an item that opens a submenu; choices go to the parent menu's callback. */
public class SubMenuBuilder extends MenuBuilder implements SubMenu {
    private final MenuBuilder mParent;
    private final MenuItemImpl mItem;
    private CharSequence mHeaderTitle;
    private Drawable mHeaderIcon;

    SubMenuBuilder(Context context, MenuBuilder parent, MenuItemImpl item) {
        super(context);
        mParent = parent;
        mItem = item;
        mHeaderTitle = item.getTitle();
    }

    public MenuBuilder getParentMenu() { return mParent; }

    @Override public MenuBuilder getRootMenu() { return mParent.getRootMenu(); }

    @Override
    boolean dispatchSelected(MenuItem item) {
        return super.dispatchSelected(item) || mParent.dispatchSelected(item);
    }

    @Override
    void onItemsChanged() {
        mParent.onItemsChanged();
    }

    public CharSequence getHeaderTitle() { return mHeaderTitle; }
    @Override public SubMenu setHeaderTitle(int titleRes) { return setHeaderTitle(getContext().getText(titleRes)); }
    @Override public SubMenu setHeaderTitle(CharSequence title) { mHeaderTitle = title; return this; }
    @Override public SubMenu setHeaderIcon(int iconRes) { return setHeaderIcon(getContext().getDrawable(iconRes)); }
    @Override public SubMenu setHeaderIcon(Drawable icon) { mHeaderIcon = icon; return this; }
    @Override public SubMenu setHeaderView(View view) { return this; }
    @Override public void clearHeader() { mHeaderTitle = null; mHeaderIcon = null; }
    @Override public SubMenu setIcon(int iconRes) { mItem.setIcon(iconRes); return this; }
    @Override public SubMenu setIcon(Drawable icon) { mItem.setIcon(icon); return this; }
    @Override public MenuItem getItem() { return mItem; }
}
