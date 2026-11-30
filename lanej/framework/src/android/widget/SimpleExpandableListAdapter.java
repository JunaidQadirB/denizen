package android.widget;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import java.util.List;
import java.util.Map;

/**
 * An ExpandableListAdapter over lists of Maps: each group and child row is a layout whose
 * TextViews (the "to" ids) show the values under the matching "from" keys.
 */
public class SimpleExpandableListAdapter extends BaseExpandableListAdapter {
    private final List<? extends Map<String, ?>> mGroupData;
    private final int mExpandedGroupLayout;
    private final int mCollapsedGroupLayout;
    private final String[] mGroupFrom;
    private final int[] mGroupTo;
    private final List<? extends List<? extends Map<String, ?>>> mChildData;
    private final int mChildLayout;
    private final int mLastChildLayout;
    private final String[] mChildFrom;
    private final int[] mChildTo;
    private final LayoutInflater mInflater;

    public SimpleExpandableListAdapter(Context context, List<? extends Map<String, ?>> groupData, int groupLayout,
            String[] groupFrom, int[] groupTo, List<? extends List<? extends Map<String, ?>>> childData,
            int childLayout, String[] childFrom, int[] childTo) {
        this(context, groupData, groupLayout, groupLayout, groupFrom, groupTo, childData, childLayout, childLayout,
                childFrom, childTo);
    }

    public SimpleExpandableListAdapter(Context context, List<? extends Map<String, ?>> groupData,
            int expandedGroupLayout, int collapsedGroupLayout, String[] groupFrom, int[] groupTo,
            List<? extends List<? extends Map<String, ?>>> childData, int childLayout, String[] childFrom,
            int[] childTo) {
        this(context, groupData, expandedGroupLayout, collapsedGroupLayout, groupFrom, groupTo, childData,
                childLayout, childLayout, childFrom, childTo);
    }

    public SimpleExpandableListAdapter(Context context, List<? extends Map<String, ?>> groupData,
            int expandedGroupLayout, int collapsedGroupLayout, String[] groupFrom, int[] groupTo,
            List<? extends List<? extends Map<String, ?>>> childData, int childLayout, int lastChildLayout,
            String[] childFrom, int[] childTo) {
        mGroupData = groupData;
        mExpandedGroupLayout = expandedGroupLayout;
        mCollapsedGroupLayout = collapsedGroupLayout;
        mGroupFrom = groupFrom;
        mGroupTo = groupTo;
        mChildData = childData;
        mChildLayout = childLayout;
        mLastChildLayout = lastChildLayout;
        mChildFrom = childFrom;
        mChildTo = childTo;
        mInflater = LayoutInflater.from(context);
    }

    @Override public Object getChild(int groupPosition, int childPosition) { return mChildData.get(groupPosition).get(childPosition); }
    @Override public long getChildId(int groupPosition, int childPosition) { return childPosition; }

    @Override
    public View getChildView(int groupPosition, int childPosition, boolean isLastChild, View convertView,
            ViewGroup parent) {
        View v = convertView != null ? convertView : newChildView(isLastChild, parent);
        bindView(v, mChildData.get(groupPosition).get(childPosition), mChildFrom, mChildTo);
        return v;
    }

    /** A new child row (the last-child layout for the group's last child). */
    public View newChildView(boolean isLastChild, ViewGroup parent) {
        return mInflater.inflate(isLastChild ? mLastChildLayout : mChildLayout, parent, false);
    }

    private static void bindView(View view, Map<String, ?> data, String[] from, int[] to) {
        int n = Math.min(from.length, to.length);
        for (int i = 0; i < n; i++) {
            View v = view.findViewById(to[i]);
            if (v instanceof TextView) {
                Object value = data.get(from[i]);
                ((TextView) v).setText(value == null ? "" : value.toString());
            }
        }
    }

    @Override public int getChildrenCount(int groupPosition) { return mChildData.get(groupPosition).size(); }
    @Override public Object getGroup(int groupPosition) { return mGroupData.get(groupPosition); }
    @Override public int getGroupCount() { return mGroupData.size(); }
    @Override public long getGroupId(int groupPosition) { return groupPosition; }

    @Override
    public View getGroupView(int groupPosition, boolean isExpanded, View convertView, ViewGroup parent) {
        View v = convertView != null ? convertView : newGroupView(isExpanded, parent);
        bindView(v, mGroupData.get(groupPosition), mGroupFrom, mGroupTo);
        return v;
    }

    /** A new group row (the expanded or collapsed layout). */
    public View newGroupView(boolean isExpanded, ViewGroup parent) {
        return mInflater.inflate(isExpanded ? mExpandedGroupLayout : mCollapsedGroupLayout, parent, false);
    }

    @Override public boolean isChildSelectable(int groupPosition, int childPosition) { return true; }
    @Override public boolean hasStableIds() { return true; }
}
