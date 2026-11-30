package android.widget;

import android.database.DataSetObservable;
import android.database.DataSetObserver;

/** The usual ExpandableListAdapter base: observers, combined ids and one view type each. */
public abstract class BaseExpandableListAdapter implements ExpandableListAdapter, HeterogeneousExpandableList {
    private final DataSetObservable mDataSetObservable = new DataSetObservable();

    @Override public void registerDataSetObserver(DataSetObserver observer) { mDataSetObservable.registerObserver(observer); }
    @Override public void unregisterDataSetObserver(DataSetObserver observer) { mDataSetObservable.unregisterObserver(observer); }

    /** The data changed and the list should show it. */
    public void notifyDataSetChanged() { mDataSetObservable.notifyChanged(); }

    /** The data is no longer valid. */
    public void notifyDataSetInvalidated() { mDataSetObservable.notifyInvalidated(); }

    @Override public boolean areAllItemsEnabled() { return true; }
    @Override public void onGroupCollapsed(int groupPosition) {}
    @Override public void onGroupExpanded(int groupPosition) {}

    /** Android's packing: the child flag in the top bit, the group id in the next 31, the child id below. */
    @Override
    public long getCombinedChildId(long groupId, long childId) {
        return 0x8000000000000000L | ((groupId & 0x7FFFFFFFL) << 32) | (childId & 0xFFFFFFFFL);
    }

    @Override
    public long getCombinedGroupId(long groupId) {
        return (groupId & 0x7FFFFFFFL) << 32;
    }

    @Override public boolean isEmpty() { return getGroupCount() == 0; }
    @Override public int getChildType(int groupPosition, int childPosition) { return 0; }
    @Override public int getChildTypeCount() { return 1; }
    @Override public int getGroupType(int groupPosition) { return 0; }
    @Override public int getGroupTypeCount() { return 1; }
}
