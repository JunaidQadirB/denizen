package android.widget;

import android.content.Context;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import com.android.internal.view.menu.MenuBuilder;
import com.android.internal.view.menu.MenuPopupHelper;

/** A menu shown as a drop-down list under an anchor view. */
public class PopupMenu {
    /** Told when an item is clicked. */
    public interface OnMenuItemClickListener {
        boolean onMenuItemClick(MenuItem item);
    }

    /** Told when the menu closes. */
    public interface OnDismissListener {
        void onDismiss(PopupMenu menu);
    }

    private final Context mContext;
    private final MenuBuilder mMenu;
    private final MenuPopupHelper mPopup;
    private OnMenuItemClickListener mClickListener;
    private OnDismissListener mDismissListener;

    public PopupMenu(Context context, View anchor) {
        this(context, anchor, Gravity.NO_GRAVITY);
    }

    public PopupMenu(Context context, View anchor, int gravity) {
        this(context, anchor, gravity, 0, 0);
    }

    public PopupMenu(Context context, View anchor, int gravity, int popupStyleAttr, int popupStyleRes) {
        mContext = context;
        mMenu = new MenuBuilder(context);
        mMenu.setCallback((menu, item) -> mClickListener != null && mClickListener.onMenuItemClick(item));
        mPopup = new MenuPopupHelper(context, mMenu, anchor);
        mPopup.setGravity(gravity);
        mPopup.setOnDismissListener(() -> {
            if (mDismissListener != null) mDismissListener.onDismiss(this);
        });
    }

    public void setGravity(int gravity) { mPopup.setGravity(gravity); }
    public int getGravity() { return Gravity.NO_GRAVITY; }
    public Menu getMenu() { return mMenu; }
    public MenuInflater getMenuInflater() { return new MenuInflater(mContext); }
    public void inflate(int menuRes) { getMenuInflater().inflate(menuRes, mMenu); }
    public void show() { mPopup.show(); }
    public void dismiss() { mPopup.dismiss(); }
    public void setOnMenuItemClickListener(OnMenuItemClickListener listener) { mClickListener = listener; }
    public void setOnDismissListener(OnDismissListener listener) { mDismissListener = listener; }
    public void setForceShowIcon(boolean forceShow) {}
    public View.OnTouchListener getDragToOpenListener() { return (v, e) -> false; }
}
