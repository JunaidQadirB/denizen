package android.view;

import android.graphics.drawable.Drawable;

/** A menu for a long-pressed view. */
public interface ContextMenu extends Menu {
    ContextMenu setHeaderTitle(int titleRes);
    ContextMenu setHeaderTitle(CharSequence title);
    ContextMenu setHeaderIcon(int iconRes);
    ContextMenu setHeaderIcon(Drawable icon);
    ContextMenu setHeaderView(View view);
    void clearHeader();

    /** Extra information about the item a context menu is for. */
    interface ContextMenuInfo {}
}
