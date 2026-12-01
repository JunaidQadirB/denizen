package android.view;

/** An action view told when its menu item expands into it and collapses back (SearchView). */
public interface CollapsibleActionView {
    void onActionViewExpanded();
    void onActionViewCollapsed();
}
