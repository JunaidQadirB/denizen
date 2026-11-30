package android.preference;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

/**
 * Preference rows built in code. Android inflates its internal layouts
 * (preference_material, preference_category_material, preference_widget_*);
 * these are the same views with the same public ids, laid out as Material
 * lays them out: a 48dp minimum height, 16dp side padding, an icon frame,
 * title over summary, and a widget frame on the end.
 */
final class PreferenceViews {
    static final int ID_CHECKBOX = 0x01020001;      // android.R.id.checkbox
    static final int ID_EDIT = 0x01020003;          // android.R.id.edit
    static final int ID_ICON = 0x01020006;          // android.R.id.icon
    static final int ID_LIST = 0x0102000a;          // android.R.id.list
    static final int ID_MESSAGE = 0x0102000b;       // android.R.id.message
    static final int ID_SUMMARY = 0x01020010;       // android.R.id.summary
    static final int ID_TITLE = 0x01020016;         // android.R.id.title
    static final int ID_WIDGET_FRAME = 0x01020018;  // android.R.id.widget_frame
    static final int ID_ICON_FRAME = 0x0102003e;    // android.R.id.icon_frame
    static final int ID_SWITCH_WIDGET = 0x01020040; // android.R.id.switch_widget
    static final int LAYOUT_PREFERENCE_CATEGORY = 0x01090002;  // android.R.layout.preference_category

    private PreferenceViews() {}

    /** True for no layout or one of the framework's own: those are built here instead of inflated. */
    static boolean isFrameworkResource(int resId) {
        return resId == 0 || (resId >>> 24) == 0x01;
    }

    static int dp(Context c, float value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    static int attrDimen(Context c, int attr, int defDp) {
        TypedValue v = new TypedValue();
        if (c.getTheme().resolveAttribute(attr, v, true) && v.type == TypedValue.TYPE_DIMENSION) {
            return TypedValue.complexToDimensionPixelSize(v.data, c.getResources().getDisplayMetrics());
        }
        return dp(c, defDp);
    }

    static int attrRes(Context c, int attr) {
        TypedValue v = new TypedValue();
        return c.getTheme().resolveAttribute(attr, v, true) ? v.resourceId : 0;
    }

    static int attrColor(Context c, int attr, int defColor) {
        TypedArray a = c.obtainStyledAttributes(new int[] {attr});
        try {
            return a.getColor(0, defColor);
        } finally {
            a.recycle();
        }
    }

    /** A Material preference row: icon frame, title over summary, widget frame. */
    static View row(Context c) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(attrDimen(c, Attrs.listPreferredItemHeightSmall, 48));
        row.setPaddingRelative(attrDimen(c, Attrs.listPreferredItemPaddingStart, 16), 0,
                attrDimen(c, Attrs.listPreferredItemPaddingEnd, 16), 0);
        int background = attrRes(c, Attrs.selectableItemBackground);
        if (background != 0) row.setBackgroundResource(background);

        LinearLayout iconFrame = new LinearLayout(c);
        iconFrame.setId(ID_ICON_FRAME);
        iconFrame.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        iconFrame.setMinimumWidth(dp(c, 56));
        ImageView icon = new ImageView(c);
        icon.setId(ID_ICON);
        icon.setAdjustViewBounds(true);
        icon.setMaxWidth(dp(c, 48));
        icon.setMaxHeight(dp(c, 48));
        iconFrame.addView(icon, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(iconFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(0, dp(c, 16), 0, dp(c, 16));
        TextView title = new TextView(c);
        title.setId(ID_TITLE);
        int titleAppearance = attrRes(c, Attrs.textAppearanceListItem);
        if (titleAppearance != 0) title.setTextAppearance(titleAppearance);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView summary = new TextView(c);
        summary.setId(ID_SUMMARY);
        int summaryAppearance = attrRes(c, Attrs.textAppearanceListItemSecondary);
        if (summaryAppearance != 0) summary.setTextAppearance(summaryAppearance);
        int secondary = attrRes(c, Attrs.textColorSecondary);
        if (secondary != 0) summary.setTextColor(c.getResources().getColorStateList(secondary, c.getTheme()));
        summary.setMaxLines(10);
        texts.addView(summary, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout widgetFrame = new LinearLayout(c);
        widgetFrame.setId(ID_WIDGET_FRAME);
        widgetFrame.setOrientation(LinearLayout.VERTICAL);
        widgetFrame.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        widgetFrame.setPaddingRelative(dp(c, 16), 0, 0, 0);
        row.addView(widgetFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return row;
    }

    /** A category header: the title alone, in the accent color (preference_category_material). */
    static View categoryRow(Context c) {
        TextView title = new TextView(c);
        title.setId(ID_TITLE);
        int body2 = c.getResources().getIdentifier("TextAppearance.Material.Body2", "style", "android");
        if (body2 != 0) title.setTextAppearance(body2);
        title.setTextColor(attrColor(c, Attrs.colorAccent, 0xFF009688));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPaddingRelative(attrDimen(c, Attrs.listPreferredItemPaddingStart, 16), dp(c, 16),
                attrDimen(c, Attrs.listPreferredItemPaddingEnd, 16), dp(c, 8));
        return title;
    }

    /** The check box CheckBoxPreference shows (preference_widget_checkbox): not focusable or clickable. */
    static CheckBox checkBox(Context c, int id) {
        CheckBox box = new CheckBox(c);
        box.setId(id);
        box.setFocusable(false);
        box.setClickable(false);
        box.setBackground(null);
        return box;
    }

    /** The list a PreferenceScreen binds to, for a fragment, an activity or a nested screen's dialog. */
    static ListView list(Context c) {
        ListView list = new ListView(c);
        list.setId(ID_LIST);
        list.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return list;
    }
}
