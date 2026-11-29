package android.view;

import android.content.Context;

/** Supplies a menu item's action view and submenu. */
public abstract class ActionProvider {
    /** Told when the provider's visibility changes. */
    public interface VisibilityListener {
        void onActionProviderVisibilityChanged(boolean isVisible);
    }

    private VisibilityListener mVisibilityListener;

    public ActionProvider(Context context) {}

    @Deprecated
    public abstract View onCreateActionView();

    public View onCreateActionView(MenuItem forItem) { return onCreateActionView(); }
    public boolean overridesItemVisibility() { return false; }
    public boolean isVisible() { return true; }
    public void refreshVisibility() {
        if (mVisibilityListener != null && overridesItemVisibility()) {
            mVisibilityListener.onActionProviderVisibilityChanged(isVisible());
        }
    }
    public boolean onPerformDefaultAction() { return false; }
    public boolean hasSubMenu() { return false; }
    public void onPrepareSubMenu(SubMenu subMenu) {}
    public void setVisibilityListener(VisibilityListener listener) { mVisibilityListener = listener; }
}
