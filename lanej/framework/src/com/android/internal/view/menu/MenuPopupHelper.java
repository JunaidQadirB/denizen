package com.android.internal.view.menu;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.TextView;
import java.util.List;

/**
 * Shows a MenuBuilder: as a drop-down list under an anchor (the action bar's overflow,
 * PopupMenu), or as a dialog (context menus, as Android shows them). A submenu replaces
 * the list it came from.
 */
public class MenuPopupHelper {
    private final Context mContext;
    private final MenuBuilder mMenu;
    private View mAnchor;
    private int mGravity = Gravity.START;
    private PopupWindow mPopup;
    private AlertDialog mDialog;
    private Runnable mOnDismiss;

    public MenuPopupHelper(Context context, MenuBuilder menu, View anchor) {
        mContext = context;
        mMenu = menu;
        mAnchor = anchor;
        menu.setOnCloseListener(this::dismiss);
    }

    public void setAnchorView(View anchor) { mAnchor = anchor; }
    public void setGravity(int gravity) { mGravity = gravity; }
    public void setOnDismissListener(Runnable r) { mOnDismiss = r; }
    public boolean isShowing() { return (mPopup != null && mPopup.isShowing()) || (mDialog != null && mDialog.isShowing()); }

    public void dismiss() {
        PopupWindow p = mPopup;
        AlertDialog d = mDialog;
        mPopup = null;
        mDialog = null;
        if (p != null) p.dismiss();
        if (d != null) d.dismiss();
    }

    /** As a drop-down list under the anchor. */
    public void show() {
        showList(mMenu);
    }

    private java.util.Set<android.view.MenuItem> mExclude;

    /** The action bar's overflow: the menu without the items the bar already shows. */
    public void showOverflowOf(MenuBuilder menu, java.util.Set<android.view.MenuItem> shownInBar) {
        mExclude = shownInBar;
        showList(menu);
    }

    private void showList(MenuBuilder menu) {
        dismissQuietly();
        final List<MenuItemImpl> items = menu.getVisibleItems();
        if (menu == mMenu && mExclude != null) items.removeIf(mExclude::contains);
        if (items.isEmpty()) return;
        float dp = mContext.getResources().getDisplayMetrics().density;
        ListView list = new ListView(mContext);
        list.setDivider(null);
        list.setAdapter(new ItemAdapter(items));
        list.setOnItemClickListener((parent, view, position, id) -> choose(items.get(position)));
        PopupWindow popup = new PopupWindow(mContext, null, android.content.res.Attrs.popupMenuStyle);
        Drawable bg = popup.getBackground();
        if (bg == null || bg.getOpacity() == android.graphics.PixelFormat.TRANSPARENT) {
            // The theme's floating background color (dark under a dark action bar), else white.
            popup.setBackgroundDrawable(new ColorDrawable(themeColor(android.content.res.Attrs.colorBackgroundFloating, 0xFFFFFFFF)));
        }
        popup.setElevation(8 * dp);
        popup.setContentView(list);
        popup.setFocusable(true);
        popup.setOutsideTouchable(true);
        int width = measureWidth(list, items, dp);
        popup.setWidth(width);
        int max = mAnchor != null ? popup.getMaxAvailableHeight(mAnchor, 0) : Math.round(480 * dp);
        list.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(max, View.MeasureSpec.AT_MOST));
        popup.setHeight(Math.min(max, list.getMeasuredHeight()));
        popup.setOnDismissListener(() -> {
            if (mPopup == popup) {
                mPopup = null;
                if (mOnDismiss != null) mOnDismiss.run();
            }
        });
        mPopup = popup;
        if (mAnchor != null) {
            boolean end = (Gravity.getAbsoluteGravity(mGravity, mAnchor.getLayoutDirection()) & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.RIGHT;
            popup.showAsDropDown(mAnchor, end ? mAnchor.getWidth() - width : 0, -mAnchor.getHeight());
        }
    }

    /** As a dialog with the menu's header title (context menus). */
    public void showAsDialog(CharSequence title) {
        showDialog(mMenu, title);
    }

    private void showDialog(MenuBuilder menu, CharSequence title) {
        dismissQuietly();
        final List<MenuItemImpl> items = menu.getVisibleItems();
        if (items.isEmpty()) return;
        CharSequence[] titles = new CharSequence[items.size()];
        for (int i = 0; i < titles.length; i++) titles[i] = items.get(i).getTitle();
        AlertDialog.Builder b = new AlertDialog.Builder(mContext);
        if (title != null) b.setTitle(title);
        b.setItems(titles, (dialog, which) -> choose(items.get(which)));
        b.setOnDismissListener(dialog -> {
            if (mDialog == dialog) {
                mDialog = null;
                if (mOnDismiss != null) mOnDismiss.run();
            }
        });
        mDialog = b.show();
    }

    private void dismissQuietly() {
        Runnable keep = mOnDismiss;
        mOnDismiss = null;
        dismiss();
        mOnDismiss = keep;
    }

    private void choose(MenuItemImpl item) {
        if (!item.isEnabled()) return;
        if (item.hasSubMenu()) {
            SubMenuBuilder sub = (SubMenuBuilder) item.getSubMenu();
            if (item.getMenu().performItemAction(item, android.view.Menu.FLAG_PERFORM_NO_CLOSE)) {
                dismiss();
                return;
            }
            if (mDialog != null) showDialog(sub, sub.getHeaderTitle());
            else showList(sub);
            return;
        }
        if (item.isCheckable()) item.setChecked(item.isExclusiveCheckable() || !item.isChecked());
        dismiss();
        item.getMenu().performItemAction(item, 0);
    }

    /** An opaque color attribute of the menu's theme, or def. */
    private int themeColor(int attr, int def) {
        android.content.res.TypedArray a = mContext.obtainStyledAttributes(new int[] {attr});
        int c = a.getColor(0, def);
        a.recycle();
        return (c >>> 24) == 0 ? def : c | 0xFF000000;
    }

    private int measureWidth(ListView list, List<MenuItemImpl> items, float dp) {
        Paint p = new Paint();
        p.setTextSize(16 * mContext.getResources().getDisplayMetrics().scaledDensity);
        float widest = 0;
        for (MenuItemImpl it : items) {
            widest = Math.max(widest, p.measureText(String.valueOf(it.getTitle())));
        }
        int unit = Math.round(56 * dp);  // Android sizes menus in 56 dp steps, 112 dp at least
        int w = Math.round(widest + 16 * dp * 2 + 32 * dp);
        w = Math.max(2 * unit, ((w + unit - 1) / unit) * unit);
        return Math.min(w, Math.round(280 * dp));
    }

    /** Rows: the title, a check mark or radio dot for checkable items, an arrow for submenus. */
    private final class ItemAdapter extends BaseAdapter {
        private final List<MenuItemImpl> mItems;

        ItemAdapter(List<MenuItemImpl> items) { mItems = items; }

        @Override public int getCount() { return mItems.size(); }
        @Override public Object getItem(int position) { return mItems.get(position); }
        @Override public long getItemId(int position) { return mItems.get(position).getItemId(); }
        @Override public boolean isEnabled(int position) { return mItems.get(position).isEnabled(); }
        @Override public boolean areAllItemsEnabled() { return false; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Row row = convertView instanceof Row ? (Row) convertView : new Row(mContext);
            row.bind(mItems.get(position));
            return row;
        }
    }

    private static final class Row extends TextView {
        private final Paint mMark = new Paint(Paint.ANTI_ALIAS_FLAG);
        private MenuItemImpl mItem;
        private final float mDp;
        private final int mText;

        Row(Context context) {
            super(context);
            mDp = context.getResources().getDisplayMetrics().density;
            android.content.res.TypedArray a = context.obtainStyledAttributes(
                    new int[] {android.content.res.Attrs.textColorPrimary});
            android.content.res.ColorStateList c = a.getColorStateList(0);
            a.recycle();
            mText = c != null ? c.getDefaultColor() : 0xDE000000;
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            setSingleLine(true);
            setGravity(Gravity.CENTER_VERTICAL);
            setMinHeight(Math.round(48 * mDp));
            setPadding(Math.round(16 * mDp), 0, Math.round(48 * mDp), 0);
        }

        void bind(MenuItemImpl item) {
            mItem = item;
            setText(item.getTitle());
            setEnabled(item.isEnabled());
            setTextColor(item.isEnabled() ? mText : (mText & 0x00FFFFFF) | 0x61000000);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (mItem == null) return;
            float cx = getWidth() - 28 * mDp;
            float cy = getHeight() / 2f;
            mMark.setColor((mText & 0x00FFFFFF) | (mItem.isEnabled() ? 0x8A000000 : 0x61000000));
            mMark.setStrokeWidth(2 * mDp);
            if (mItem.hasSubMenu()) {
                mMark.setStyle(Paint.Style.STROKE);
                canvas.drawLine(cx - 3 * mDp, cy - 6 * mDp, cx + 3 * mDp, cy, mMark);
                canvas.drawLine(cx + 3 * mDp, cy, cx - 3 * mDp, cy + 6 * mDp, mMark);
            } else if (mItem.isCheckable()) {
                if (mItem.isExclusiveCheckable()) {
                    mMark.setStyle(Paint.Style.STROKE);
                    canvas.drawCircle(cx, cy, 9 * mDp, mMark);
                    if (mItem.isChecked()) {
                        mMark.setStyle(Paint.Style.FILL);
                        canvas.drawCircle(cx, cy, 5 * mDp, mMark);
                    }
                } else {
                    mMark.setStyle(Paint.Style.STROKE);
                    canvas.drawRect(cx - 8 * mDp, cy - 8 * mDp, cx + 8 * mDp, cy + 8 * mDp, mMark);
                    if (mItem.isChecked()) {
                        canvas.drawLine(cx - 5 * mDp, cy, cx - 1 * mDp, cy + 4 * mDp, mMark);
                        canvas.drawLine(cx - 1 * mDp, cy + 4 * mDp, cx + 6 * mDp, cy - 4 * mDp, mMark);
                    }
                }
            }
        }
    }
}
