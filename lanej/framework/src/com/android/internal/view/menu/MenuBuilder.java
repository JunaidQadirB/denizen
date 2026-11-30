package com.android.internal.view.menu;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.SubMenu;
import java.util.ArrayList;
import java.util.List;

/**
 * The platform's Menu: the options menu of an Activity's action bar, context menus and
 * PopupMenu all fill one of these. Items are kept in Android's order (category, then
 * orderInCategory, then insertion).
 */
public class MenuBuilder implements Menu {
    /** Told when an item is chosen (after the item's own click listener declined it). */
    public interface Callback {
        boolean onMenuItemSelected(MenuBuilder menu, MenuItem item);
        default void onMenuModeChange(MenuBuilder menu) {}
    }

    private final Context mContext;
    final ArrayList<MenuItemImpl> mItems = new ArrayList<>();
    private Callback mCallback;
    private boolean mQwerty = true;
    private boolean mGroupDividers;
    private Runnable mOnChanged;

    public MenuBuilder(Context context) {
        mContext = context;
    }

    public Context getContext() { return mContext; }
    public void setCallback(Callback callback) { mCallback = callback; }
    public Callback getCallback() { return mCallback; }

    /** @hide Run when items are added, removed or change visibility (the action bar redraws). */
    public void setOnChangedListener(Runnable r) { mOnChanged = r; }

    void onItemsChanged() {
        if (mOnChanged != null) mOnChanged.run();
    }

    private static int ordering(int categoryOrder) {
        return categoryOrder;  // category bits sort high, then the order
    }

    protected MenuItemImpl newItem(int group, int id, int categoryOrder, CharSequence title) {
        return new MenuItemImpl(this, group, id, categoryOrder, title);
    }

    private MenuItemImpl addInternal(int group, int id, int categoryOrder, CharSequence title) {
        MenuItemImpl item = newItem(group, id, categoryOrder, title);
        int key = ordering(categoryOrder);
        int at = mItems.size();  // after every item that sorts at or before it
        while (at > 0 && ordering(mItems.get(at - 1).getOrder()) > key) at--;
        mItems.add(at, item);
        onItemsChanged();
        return item;
    }

    private CharSequence text(int res) {
        return res == 0 ? "" : mContext.getResources().getText(res);
    }

    @Override public MenuItem add(CharSequence title) { return addInternal(0, 0, 0, title); }
    @Override public MenuItem add(int titleRes) { return addInternal(0, 0, 0, text(titleRes)); }
    @Override public MenuItem add(int groupId, int itemId, int order, CharSequence title) {
        return addInternal(groupId, itemId, order, title);
    }
    @Override public MenuItem add(int groupId, int itemId, int order, int titleRes) {
        return addInternal(groupId, itemId, order, text(titleRes));
    }

    @Override public SubMenu addSubMenu(CharSequence title) { return addSubMenu(0, 0, 0, title); }
    @Override public SubMenu addSubMenu(int titleRes) { return addSubMenu(0, 0, 0, text(titleRes)); }
    @Override public SubMenu addSubMenu(int groupId, int itemId, int order, int titleRes) {
        return addSubMenu(groupId, itemId, order, text(titleRes));
    }

    @Override
    public SubMenu addSubMenu(int groupId, int itemId, int order, CharSequence title) {
        MenuItemImpl item = addInternal(groupId, itemId, order, title);
        SubMenuBuilder sub = new SubMenuBuilder(mContext, this, item);
        item.setSubMenu(sub);
        return sub;
    }

    @Override
    public int addIntentOptions(int groupId, int itemId, int order, ComponentName caller, Intent[] specifics,
            Intent intent, int flags, MenuItem[] outSpecificItems) {
        if ((flags & FLAG_APPEND_TO_GROUP) == 0) removeGroup(groupId);
        return 0;  // no other apps to offer
    }

    @Override
    public void removeItem(int id) {
        for (int i = 0; i < mItems.size(); i++) {
            if (mItems.get(i).getItemId() == id) {
                mItems.remove(i);
                onItemsChanged();
                return;
            }
        }
    }

    @Override
    public void removeGroup(int groupId) {
        if (mItems.removeIf(it -> it.getGroupId() == groupId)) onItemsChanged();
    }

    @Override
    public void clear() {
        mItems.clear();
        onItemsChanged();
    }

    @Override
    public void setGroupCheckable(int group, boolean checkable, boolean exclusive) {
        for (MenuItemImpl it : mItems) {
            if (it.getGroupId() == group) {
                it.setCheckable(checkable);
                it.setExclusive(exclusive);
            }
        }
    }

    @Override
    public void setGroupVisible(int group, boolean visible) {
        for (MenuItemImpl it : mItems) if (it.getGroupId() == group) it.setVisible(visible);
    }

    @Override
    public void setGroupEnabled(int group, boolean enabled) {
        for (MenuItemImpl it : mItems) if (it.getGroupId() == group) it.setEnabled(enabled);
    }

    @Override
    public boolean hasVisibleItems() {
        for (MenuItemImpl it : mItems) if (it.isVisible()) return true;
        return false;
    }

    @Override
    public MenuItem findItem(int id) {
        for (MenuItemImpl it : mItems) {
            if (it.getItemId() == id) return it;
            if (it.hasSubMenu()) {
                MenuItem found = it.getSubMenu().findItem(id);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Override public int size() { return mItems.size(); }
    @Override public MenuItem getItem(int index) { return mItems.get(index); }

    /** The visible items, in order. */
    public List<MenuItemImpl> getVisibleItems() {
        List<MenuItemImpl> out = new ArrayList<>();
        for (MenuItemImpl it : mItems) if (it.isVisible()) out.add(it);
        return out;
    }

    private Runnable mOnClose;

    /** @hide Run by close(): whatever shows this menu dismisses it. */
    public void setOnCloseListener(Runnable r) { mOnClose = r; }

    @Override
    public void close() {
        if (mOnClose != null) mOnClose.run();
    }

    @Override
    public boolean performShortcut(int keyCode, KeyEvent event, int flags) {
        MenuItemImpl item = findShortcut(keyCode, event);
        return item != null && performItemAction(item, flags);
    }

    @Override
    public boolean isShortcutKey(int keyCode, KeyEvent event) {
        return findShortcut(keyCode, event) != null;
    }

    private MenuItemImpl findShortcut(int keyCode, KeyEvent event) {
        int ch = event == null ? 0 : Character.toLowerCase(event.getUnicodeChar());
        if (ch == 0) return null;
        for (MenuItemImpl it : mItems) {
            if (!it.isVisible() || !it.isEnabled()) continue;
            char c = mQwerty ? it.getAlphabeticShortcut() : it.getNumericShortcut();
            if (c != 0 && Character.toLowerCase(c) == ch) return it;
        }
        return null;
    }

    @Override
    public boolean performIdentifierAction(int id, int flags) {
        MenuItem item = findItem(id);
        return item instanceof MenuItemImpl && performItemAction((MenuItemImpl) item, flags);
    }

    /**
     * Android's order: the item's own click listener, then the menu's callback (the Activity's
     * onMenuItemSelected or the PopupMenu's listener), then the item's Intent. A checkable item
     * in an exclusive group unchecks its siblings.
     */
    public boolean performItemAction(MenuItemImpl item, int flags) {
        if (item == null || !item.isEnabled()) return false;
        if (item.invokeListener()) {
            if ((flags & FLAG_PERFORM_NO_CLOSE) == 0) closeAll();
            return true;
        }
        if (item.hasSubMenu()) return false;  // the presenter opens it
        boolean handled = dispatchSelected(item);
        if (!handled && item.getIntent() != null) {
            try {
                mContext.startActivity(item.getIntent());
                handled = true;
            } catch (RuntimeException e) {
                android.util.Log.w("MenuBuilder", "menu item intent: " + e);
            }
        }
        if ((flags & FLAG_PERFORM_NO_CLOSE) == 0) closeAll();
        return handled;
    }

    boolean dispatchSelected(MenuItem item) {
        return mCallback != null && mCallback.onMenuItemSelected(this, item);
    }

    /** The menu at the root of a submenu chain. */
    public MenuBuilder getRootMenu() { return this; }

    void closeAll() {
        getRootMenu().close();
    }

    void uncheckSiblings(MenuItemImpl checked) {
        for (MenuItemImpl it : mItems) {
            if (it != checked && it.getGroupId() == checked.getGroupId() && it.isExclusiveCheckable()) {
                it.setCheckedInternal(false);
            }
        }
    }

    @Override public void setQwertyMode(boolean isQwerty) { mQwerty = isQwerty; }
    @Override public void setGroupDividerEnabled(boolean enabled) { mGroupDividers = enabled; }
    public boolean isGroupDividerEnabled() { return mGroupDividers; }
}
