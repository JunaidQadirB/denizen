package com.android.internal.view.menu;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.ContextMenu;
import android.view.View;

/** A long-pressed view's menu: every item carries the view's ContextMenuInfo. */
public class ContextMenuBuilder extends MenuBuilder implements ContextMenu {
    private CharSequence mHeaderTitle;
    private ContextMenuInfo mInfo;

    public ContextMenuBuilder(Context context) {
        super(context);
    }

    public void setMenuInfo(ContextMenuInfo info) { mInfo = info; }

    @Override
    protected MenuItemImpl newItem(int group, int id, int categoryOrder, CharSequence title) {
        MenuItemImpl item = super.newItem(group, id, categoryOrder, title);
        item.setMenuInfo(mInfo);
        return item;
    }

    public CharSequence getHeaderTitle() { return mHeaderTitle; }

    @Override public ContextMenu setHeaderTitle(int titleRes) { return setHeaderTitle(getContext().getText(titleRes)); }
    @Override public ContextMenu setHeaderTitle(CharSequence title) { mHeaderTitle = title; return this; }
    @Override public ContextMenu setHeaderIcon(int iconRes) { return this; }
    @Override public ContextMenu setHeaderIcon(Drawable icon) { return this; }
    @Override public ContextMenu setHeaderView(View view) { return this; }
    @Override public void clearHeader() { mHeaderTitle = null; }
}
