package android.view;

import android.content.ComponentName;
import android.content.Intent;

/** A menu of items (implemented by the app or by AndroidX's MenuBuilder). */
public interface Menu {
    int USER_MASK = 0x0000ffff;
    int USER_SHIFT = 0;
    int CATEGORY_MASK = 0xffff0000;
    int CATEGORY_SHIFT = 16;
    int SUPPORTED_MODIFIERS_MASK = 0x1000 | 0x2 | 0x1 | 0x10000 | 0x8 | 0x4;
    int FIRST = 1;
    int NONE = 0;
    int CATEGORY_CONTAINER = 0x00010000;
    int CATEGORY_SYSTEM = 0x00020000;
    int CATEGORY_SECONDARY = 0x00030000;
    int CATEGORY_ALTERNATIVE = 0x00040000;
    int FLAG_APPEND_TO_GROUP = 0x0001;
    int FLAG_PERFORM_NO_CLOSE = 0x0001;
    int FLAG_ALWAYS_PERFORM_CLOSE = 0x0002;

    MenuItem add(CharSequence title);
    MenuItem add(int titleRes);
    MenuItem add(int groupId, int itemId, int order, CharSequence title);
    MenuItem add(int groupId, int itemId, int order, int titleRes);
    SubMenu addSubMenu(CharSequence title);
    SubMenu addSubMenu(int titleRes);
    SubMenu addSubMenu(int groupId, int itemId, int order, CharSequence title);
    SubMenu addSubMenu(int groupId, int itemId, int order, int titleRes);
    int addIntentOptions(int groupId, int itemId, int order, ComponentName caller, Intent[] specifics,
            Intent intent, int flags, MenuItem[] outSpecificItems);
    void removeItem(int id);
    void removeGroup(int groupId);
    void clear();
    void setGroupCheckable(int group, boolean checkable, boolean exclusive);
    void setGroupVisible(int group, boolean visible);
    void setGroupEnabled(int group, boolean enabled);
    boolean hasVisibleItems();
    MenuItem findItem(int id);
    int size();
    MenuItem getItem(int index);
    void close();
    boolean performShortcut(int keyCode, KeyEvent event, int flags);
    boolean isShortcutKey(int keyCode, KeyEvent event);
    boolean performIdentifierAction(int id, int flags);
    void setQwertyMode(boolean isQwerty);

    default void setGroupDividerEnabled(boolean groupDividerEnabled) {}
}
