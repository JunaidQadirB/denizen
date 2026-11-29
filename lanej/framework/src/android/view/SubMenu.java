package android.view;

import android.graphics.drawable.Drawable;

/** A menu inside a menu item. */
public interface SubMenu extends Menu {
    SubMenu setHeaderTitle(int titleRes);
    SubMenu setHeaderTitle(CharSequence title);
    SubMenu setHeaderIcon(int iconRes);
    SubMenu setHeaderIcon(Drawable icon);
    SubMenu setHeaderView(View view);
    void clearHeader();
    SubMenu setIcon(int iconRes);
    SubMenu setIcon(Drawable icon);
    MenuItem getItem();
}
