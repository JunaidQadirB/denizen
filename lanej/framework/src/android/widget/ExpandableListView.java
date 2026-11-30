package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.database.DataSetObserver;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.ContextMenu;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A two-level list: groups that expand, on a click, to show their children. The rows
 * come from an ExpandableListAdapter, flattened into one ListView by a connector that
 * keeps the expanded groups. Each group row gets the group indicator (the theme's
 * expander arrow, in its expanded or collapsed state) between indicatorLeft and
 * indicatorRight. Positions are passed around packed into a long: the child flag in
 * the top bit, the group in the next 31 bits, the child in the low 32.
 */
public class ExpandableListView extends ListView {
    public static final int PACKED_POSITION_TYPE_GROUP = 0;
    public static final int PACKED_POSITION_TYPE_CHILD = 1;
    public static final int PACKED_POSITION_TYPE_NULL = 2;
    public static final long PACKED_POSITION_VALUE_NULL = 0x00000000FFFFFFFFL;
    public static final int CHILD_INDICATOR_INHERIT = -1;

    private static final long PACKED_POSITION_MASK_CHILD = 0x00000000FFFFFFFFL;
    private static final long PACKED_POSITION_MASK_GROUP = 0x7FFFFFFF00000000L;
    private static final long PACKED_POSITION_MASK_TYPE = 0x8000000000000000L;
    private static final long PACKED_POSITION_SHIFT_GROUP = 32;
    private static final long PACKED_POSITION_SHIFT_TYPE = 63;
    private static final long PACKED_POSITION_INT_MASK_CHILD = 0xFFFFFFFFL;
    private static final long PACKED_POSITION_INT_MASK_GROUP = 0x7FFFFFFFL;

    private static final int[] ATTRS = View.sorted(Attrs.groupIndicator, Attrs.childIndicator,
            Attrs.indicatorLeft, Attrs.indicatorRight, Attrs.childIndicatorLeft, Attrs.childIndicatorRight,
            Attrs.childDivider);
    private static final int[] EMPTY_STATE_SET = {};
    private static final int[][] GROUP_STATE_SETS = {
        EMPTY_STATE_SET,
        {Attrs.state_expanded},
        {Attrs.state_empty},
        {Attrs.state_expanded, Attrs.state_empty},
    };
    private static final int[] CHILD_LAST_STATE_SET = {Attrs.state_last};

    /** Told when a group is clicked; return true to stop it expanding or collapsing. */
    public interface OnGroupClickListener {
        boolean onGroupClick(ExpandableListView parent, View v, int groupPosition, long id);
    }

    /** Told when a child is clicked; return true when handled. */
    public interface OnChildClickListener {
        boolean onChildClick(ExpandableListView parent, View v, int groupPosition, int childPosition, long id);
    }

    /** Told when a group collapses. */
    public interface OnGroupCollapseListener {
        void onGroupCollapse(int groupPosition);
    }

    /** Told when a group expands. */
    public interface OnGroupExpandListener {
        void onGroupExpand(int groupPosition);
    }

    /** The group or child a context menu was opened for. */
    public static class ExpandableListContextMenuInfo implements ContextMenu.ContextMenuInfo {
        public View targetView;
        public long packedPosition;
        public long id;

        public ExpandableListContextMenuInfo(View targetView, long packedPosition, long id) {
            this.targetView = targetView;
            this.packedPosition = packedPosition;
            this.id = id;
        }
    }

    private Connector mConnector;
    private ExpandableListAdapter mExpandableAdapter;
    private Drawable mGroupIndicator;
    private Drawable mChildIndicator;
    private Drawable mChildDivider;
    private int mIndicatorLeft;
    private int mIndicatorRight;
    private int mChildIndicatorLeft = CHILD_INDICATOR_INHERIT;
    private int mChildIndicatorRight = CHILD_INDICATOR_INHERIT;
    private OnGroupClickListener mOnGroupClickListener;
    private OnChildClickListener mOnChildClickListener;
    private OnGroupCollapseListener mOnGroupCollapseListener;
    private OnGroupExpandListener mOnGroupExpandListener;

    public ExpandableListView(Context context) {
        this(context, null);
    }

    public ExpandableListView(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.expandableListViewStyle);
    }

    public ExpandableListView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public ExpandableListView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mGroupIndicator = a.getDrawable(at(Attrs.groupIndicator));
        mChildIndicator = a.getDrawable(at(Attrs.childIndicator));
        mIndicatorLeft = a.getDimensionPixelSize(at(Attrs.indicatorLeft), 0);
        mIndicatorRight = a.getDimensionPixelSize(at(Attrs.indicatorRight), 0);
        if (mIndicatorRight == 0 && mGroupIndicator != null) {
            mIndicatorRight = mIndicatorLeft + Math.max(0, mGroupIndicator.getIntrinsicWidth());
        }
        mChildIndicatorLeft = a.getDimensionPixelSize(at(Attrs.childIndicatorLeft), CHILD_INDICATOR_INHERIT);
        mChildIndicatorRight = a.getDimensionPixelSize(at(Attrs.childIndicatorRight), CHILD_INDICATOR_INHERIT);
        mChildDivider = a.getDrawable(at(Attrs.childDivider));
        a.recycle();
    }

    private static int at(int attr) {
        return Arrays.binarySearch(ATTRS, attr);
    }

    // ---------------------------------------------------------------- adapter

    /** ExpandableListView takes an ExpandableListAdapter; a plain ListAdapter is refused, as on Android. */
    @Override
    public void setAdapter(ListAdapter adapter) {
        if (adapter != null && adapter == mConnector) {
            super.setAdapter(adapter);  // ListView re-wrapping the connector for a header or footer
            return;
        }
        throw new RuntimeException("For ExpandableListView, use setAdapter(ExpandableListAdapter) instead of "
                + "setAdapter(ListAdapter)");
    }

    public void setAdapter(ExpandableListAdapter adapter) {
        if (mConnector != null) mConnector.detach();
        mExpandableAdapter = adapter;
        mConnector = adapter == null ? null : new Connector(adapter);
        super.setAdapter(mConnector);
    }

    public ExpandableListAdapter getExpandableListAdapter() {
        return mExpandableAdapter;
    }

    // ---------------------------------------------------------------- clicks

    private boolean isHeaderOrFooterPosition(int flatListPosition) {
        int footerStart = mItemCount - getFooterViewsCount();
        return flatListPosition < getHeaderViewsCount() || flatListPosition >= footerStart;
    }

    @Override
    public boolean performItemClick(View v, int position, long id) {
        if (mConnector == null || isHeaderOrFooterPosition(position)) {
            return super.performItemClick(v, position, id);
        }
        return handleItemClick(v, position - getHeaderViewsCount());
    }

    private boolean handleItemClick(View v, int connectorPosition) {
        long packed = mConnector.packedAt(connectorPosition);
        int group = getPackedPositionGroup(packed);
        if (getPackedPositionType(packed) == PACKED_POSITION_TYPE_GROUP) {
            long id = mExpandableAdapter.getGroupId(group);
            if (mOnGroupClickListener != null && mOnGroupClickListener.onGroupClick(this, v, group, id)) {
                return true;
            }
            playSoundEffect(0);
            if (mConnector.isExpanded(group)) {
                mConnector.collapse(group);
                if (mOnGroupCollapseListener != null) mOnGroupCollapseListener.onGroupCollapse(group);
            } else {
                mConnector.expand(group);
                if (mOnGroupExpandListener != null) mOnGroupExpandListener.onGroupExpand(group);
                revealChildren(group);
            }
            return true;
        }
        int child = getPackedPositionChild(packed);
        if (mOnChildClickListener != null) {
            playSoundEffect(0);
            return mOnChildClickListener.onChildClick(this, v, group, child,
                    mExpandableAdapter.getChildId(group, child));
        }
        return false;
    }

    /**
     * After an expand, scrolls so the group's last child shows, without scrolling the group
     * itself off the top (Android's smoothScrollToPosition with a bound).
     */
    private void revealChildren(int group) {
        int groupFlat = mConnector.flatOfGroup(group) + getHeaderViewsCount();
        int index = groupFlat - mFirstPosition;
        if (index < 0 || index >= getChildCount()) return;
        int groupTop = getChildAt(index).getTop();
        int bottom = groupTop;
        int last = groupFlat + mExpandableAdapter.getChildrenCount(group);
        for (int p = groupFlat; p <= last && p < mItemCount; p++) {
            bottom += itemHeight(p) + (p < last ? itemGap() : 0);
        }
        int overflow = bottom - (getHeight() - mPaddingBottom);
        if (overflow <= 0) return;
        scrollListBy(Math.min(overflow, Math.max(0, groupTop - mPaddingTop)));
    }

    public boolean expandGroup(int groupPos) {
        return expandGroup(groupPos, false);
    }

    /** Expands a group (animate is accepted; rows appear at once). */
    public boolean expandGroup(int groupPos, boolean animate) {
        if (mConnector == null) return false;
        boolean changed = mConnector.expand(groupPos);
        if (mOnGroupExpandListener != null) mOnGroupExpandListener.onGroupExpand(groupPos);
        if (animate) revealChildren(groupPos);
        return changed;
    }

    public boolean collapseGroup(int groupPos) {
        if (mConnector == null) return false;
        boolean changed = mConnector.collapse(groupPos);
        if (mOnGroupCollapseListener != null) mOnGroupCollapseListener.onGroupCollapse(groupPos);
        return changed;
    }

    public boolean isGroupExpanded(int groupPosition) {
        return mConnector != null && mConnector.isExpanded(groupPosition);
    }

    public void setOnGroupClickListener(OnGroupClickListener onGroupClickListener) { mOnGroupClickListener = onGroupClickListener; }
    public void setOnChildClickListener(OnChildClickListener onChildClickListener) { mOnChildClickListener = onChildClickListener; }
    public void setOnGroupCollapseListener(OnGroupCollapseListener onGroupCollapseListener) { mOnGroupCollapseListener = onGroupCollapseListener; }
    public void setOnGroupExpandListener(OnGroupExpandListener onGroupExpandListener) { mOnGroupExpandListener = onGroupExpandListener; }

    // ---------------------------------------------------------------- positions

    /** The packed position at a flat list position (headers and footers are PACKED_POSITION_VALUE_NULL). */
    public long getExpandableListPosition(int flatListPosition) {
        if (mConnector == null || flatListPosition < 0 || isHeaderOrFooterPosition(flatListPosition)) {
            return PACKED_POSITION_VALUE_NULL;
        }
        return mConnector.packedAt(flatListPosition - getHeaderViewsCount());
    }

    /** The flat list position of a packed position, or -1 when it is not shown (a collapsed group's child). */
    public int getFlatListPosition(long packedPosition) {
        if (mConnector == null || packedPosition == PACKED_POSITION_VALUE_NULL) return -1;
        int flat = mConnector.flatOf(packedPosition);
        return flat < 0 ? -1 : flat + getHeaderViewsCount();
    }

    public long getSelectedPosition() {
        return getExpandableListPosition(getSelectedItemPosition());
    }

    public long getSelectedId() {
        long packed = getSelectedPosition();
        if (packed == PACKED_POSITION_VALUE_NULL || mExpandableAdapter == null) return -1;
        int group = getPackedPositionGroup(packed);
        return getPackedPositionType(packed) == PACKED_POSITION_TYPE_GROUP ? mExpandableAdapter.getGroupId(group)
                : mExpandableAdapter.getChildId(group, getPackedPositionChild(packed));
    }

    public void setSelectedGroup(int groupPosition) {
        int flat = getFlatListPosition(getPackedPositionForGroup(groupPosition));
        if (flat >= 0) super.setSelection(flat);
    }

    /** Scrolls a child to the top, expanding its group first when shouldExpandGroup; false when it is hidden. */
    public boolean setSelectedChild(int groupPosition, int childPosition, boolean shouldExpandGroup) {
        if (mConnector == null) return false;
        long packed = getPackedPositionForChild(groupPosition, childPosition);
        int flat = getFlatListPosition(packed);
        if (flat < 0) {
            if (!shouldExpandGroup) return false;
            expandGroup(groupPosition);
            flat = getFlatListPosition(packed);
            if (flat < 0) return false;
        }
        super.setSelection(flat);
        return true;
    }

    public static int getPackedPositionType(long packedPosition) {
        if (packedPosition == PACKED_POSITION_VALUE_NULL) return PACKED_POSITION_TYPE_NULL;
        return (packedPosition & PACKED_POSITION_MASK_TYPE) == PACKED_POSITION_MASK_TYPE
                ? PACKED_POSITION_TYPE_CHILD : PACKED_POSITION_TYPE_GROUP;
    }

    public static int getPackedPositionGroup(long packedPosition) {
        if (packedPosition == PACKED_POSITION_VALUE_NULL) return -1;
        return (int) ((packedPosition & PACKED_POSITION_MASK_GROUP) >> PACKED_POSITION_SHIFT_GROUP);
    }

    public static int getPackedPositionChild(long packedPosition) {
        if (packedPosition == PACKED_POSITION_VALUE_NULL) return -1;
        if ((packedPosition & PACKED_POSITION_MASK_TYPE) != PACKED_POSITION_MASK_TYPE) return -1;
        return (int) (packedPosition & PACKED_POSITION_MASK_CHILD);
    }

    public static long getPackedPositionForChild(int groupPosition, int childPosition) {
        return (((long) PACKED_POSITION_TYPE_CHILD) << PACKED_POSITION_SHIFT_TYPE)
                | ((((long) groupPosition) & PACKED_POSITION_INT_MASK_GROUP) << PACKED_POSITION_SHIFT_GROUP)
                | (((long) childPosition) & PACKED_POSITION_INT_MASK_CHILD);
    }

    public static long getPackedPositionForGroup(int groupPosition) {
        return (((long) groupPosition) & PACKED_POSITION_INT_MASK_GROUP) << PACKED_POSITION_SHIFT_GROUP;
    }

    // ---------------------------------------------------------------- context menu

    /** A group's or child's long press gets an ExpandableListContextMenuInfo (headers keep the list's). */
    @Override
    protected ContextMenu.ContextMenuInfo getContextMenuInfo() {
        ContextMenu.ContextMenuInfo info = super.getContextMenuInfo();
        if (!(info instanceof AdapterContextMenuInfo) || mConnector == null) return info;
        AdapterContextMenuInfo item = (AdapterContextMenuInfo) info;
        if (isHeaderOrFooterPosition(item.position)) return info;
        long packed = getExpandableListPosition(item.position);
        int group = getPackedPositionGroup(packed);
        long id = getPackedPositionType(packed) == PACKED_POSITION_TYPE_CHILD
                ? mExpandableAdapter.getChildId(group, getPackedPositionChild(packed))
                : mExpandableAdapter.getGroupId(group);
        return new ExpandableListContextMenuInfo(item.targetView, packed, id);
    }

    // ---------------------------------------------------------------- indicators

    public void setGroupIndicator(Drawable groupIndicator) {
        mGroupIndicator = groupIndicator;
        if (mIndicatorRight == 0 && mGroupIndicator != null) {
            mIndicatorRight = mIndicatorLeft + Math.max(0, mGroupIndicator.getIntrinsicWidth());
        }
        invalidate();
    }

    public void setChildIndicator(Drawable childIndicator) { mChildIndicator = childIndicator; invalidate(); }
    public void setChildDivider(Drawable childDivider) { mChildDivider = childDivider; }

    public void setIndicatorBounds(int left, int right) {
        mIndicatorLeft = left;
        mIndicatorRight = right;
        invalidate();
    }

    public void setIndicatorBoundsRelative(int start, int end) { setIndicatorBounds(start, end); }

    public void setChildIndicatorBounds(int left, int right) {
        mChildIndicatorLeft = left;
        mChildIndicatorRight = right;
        invalidate();
    }

    public void setChildIndicatorBoundsRelative(int start, int end) { setChildIndicatorBounds(start, end); }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (mConnector == null || (mGroupIndicator == null && mChildIndicator == null)) return;
        int headers = getHeaderViewsCount();
        int count = mConnector.getCount();
        int n = getChildCount();
        for (int i = 0; i < n; i++) {
            int p = mFirstPosition + i - headers;
            if (p < 0) continue;
            if (p >= count) break;
            View item = getChildAt(i);
            long packed = mConnector.packedAt(p);
            int group = getPackedPositionGroup(packed);
            boolean isGroup = getPackedPositionType(packed) == PACKED_POSITION_TYPE_GROUP;
            int left = isGroup || mChildIndicatorLeft == CHILD_INDICATOR_INHERIT ? mIndicatorLeft : mChildIndicatorLeft;
            int right = isGroup || mChildIndicatorRight == CHILD_INDICATOR_INHERIT ? mIndicatorRight : mChildIndicatorRight;
            if (left == right) continue;
            Drawable indicator;
            if (isGroup) {
                indicator = mGroupIndicator;
                if (indicator != null && indicator.isStateful()) {
                    boolean expanded = mConnector.isExpanded(group);
                    boolean empty = !expanded || mExpandableAdapter.getChildrenCount(group) == 0;
                    indicator.setState(GROUP_STATE_SETS[(expanded ? 1 : 0) | (empty ? 2 : 0)]);
                }
            } else {
                indicator = mChildIndicator;
                if (indicator != null && indicator.isStateful()) {
                    boolean last = getPackedPositionChild(packed) == mExpandableAdapter.getChildrenCount(group) - 1;
                    indicator.setState(last ? CHILD_LAST_STATE_SET : EMPTY_STATE_SET);
                }
            }
            if (indicator == null) continue;
            indicator.setBounds(mPaddingLeft + left, item.getTop(), mPaddingLeft + right, item.getBottom());
            indicator.draw(canvas);
        }
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return ExpandableListView.class.getName();
    }

    /**
     * Flattens an ExpandableListAdapter into a ListAdapter: each group row, followed by its
     * children while it is expanded. Expanded groups are kept by position, and followed by
     * id across data changes when the adapter has stable ids.
     */
    private final class Connector extends BaseAdapter {
        private final ExpandableListAdapter mSource;
        private final List<long[]> mExpanded = new ArrayList<>();  // {groupPosition, groupId}, by position
        private int[] mGroupFlat;  // flat position of each group's row; null when stale
        private int mCount;
        private final DataSetObserver mObserver = new DataSetObserver() {
            @Override
            public void onChanged() {
                refreshExpanded();
                notifyDataSetChanged();
            }

            @Override
            public void onInvalidated() {
                refreshExpanded();
                notifyDataSetInvalidated();
            }
        };

        Connector(ExpandableListAdapter adapter) {
            mSource = adapter;
            adapter.registerDataSetObserver(mObserver);
        }

        void detach() {
            mSource.unregisterDataSetObserver(mObserver);
        }

        /** Drops expanded groups that are gone; with stable ids, follows each group to its new position. */
        private void refreshExpanded() {
            int groups = mSource.getGroupCount();
            List<long[]> kept = new ArrayList<>();
            for (long[] e : mExpanded) {
                int pos = (int) e[0];
                if (mSource.hasStableIds() && (pos >= groups || mSource.getGroupId(pos) != e[1])) {
                    pos = -1;
                    for (int g = 0; g < groups; g++) {
                        if (mSource.getGroupId(g) == e[1]) {
                            pos = g;
                            break;
                        }
                    }
                }
                if (pos >= 0 && pos < groups) kept.add(new long[] {pos, mSource.getGroupId(pos)});
            }
            kept.sort((x, y) -> Long.compare(x[0], y[0]));
            mExpanded.clear();
            mExpanded.addAll(kept);
            mGroupFlat = null;
        }

        private int expandedIndex(int group) {
            for (int i = 0; i < mExpanded.size(); i++) {
                if (mExpanded.get(i)[0] == group) return i;
            }
            return -1;
        }

        boolean isExpanded(int group) {
            return expandedIndex(group) >= 0;
        }

        boolean expand(int group) {
            if (group < 0 || group >= mSource.getGroupCount() || isExpanded(group)) return false;
            int at = 0;
            while (at < mExpanded.size() && mExpanded.get(at)[0] < group) at++;
            mExpanded.add(at, new long[] {group, mSource.getGroupId(group)});
            mSource.onGroupExpanded(group);
            mGroupFlat = null;
            notifyDataSetChanged();
            return true;
        }

        boolean collapse(int group) {
            int i = expandedIndex(group);
            if (i < 0) return false;
            mExpanded.remove(i);
            mSource.onGroupCollapsed(group);
            mGroupFlat = null;
            notifyDataSetChanged();
            return true;
        }

        private int[] groupFlat() {
            if (mGroupFlat != null) return mGroupFlat;
            int groups = mSource.getGroupCount();
            int[] flat = new int[groups];
            int p = 0;
            int e = 0;
            for (int g = 0; g < groups; g++) {
                flat[g] = p++;
                if (e < mExpanded.size() && mExpanded.get(e)[0] == g) {
                    p += mSource.getChildrenCount(g);
                    e++;
                }
            }
            mGroupFlat = flat;
            mCount = p;
            return flat;
        }

        int flatOfGroup(int group) {
            int[] flat = groupFlat();
            return group >= 0 && group < flat.length ? flat[group] : -1;
        }

        int flatOf(long packed) {
            int group = getPackedPositionGroup(packed);
            int g = flatOfGroup(group);
            if (g < 0 || getPackedPositionType(packed) == PACKED_POSITION_TYPE_GROUP) return g;
            int child = getPackedPositionChild(packed);
            if (!isExpanded(group) || child < 0 || child >= mSource.getChildrenCount(group)) return -1;
            return g + 1 + child;
        }

        /** The packed position of the row at a flat position. */
        long packedAt(int flatPosition) {
            int[] flat = groupFlat();
            int i = Arrays.binarySearch(flat, flatPosition);
            if (i >= 0) return getPackedPositionForGroup(i);
            int group = -i - 2;  // the group whose row comes before
            return getPackedPositionForChild(group, flatPosition - flat[group] - 1);
        }

        @Override
        public int getCount() {
            groupFlat();
            return mCount;
        }

        @Override
        public Object getItem(int position) {
            long packed = packedAt(position);
            int group = getPackedPositionGroup(packed);
            return getPackedPositionType(packed) == PACKED_POSITION_TYPE_GROUP ? mSource.getGroup(group)
                    : mSource.getChild(group, getPackedPositionChild(packed));
        }

        @Override
        public long getItemId(int position) {
            long packed = packedAt(position);
            int group = getPackedPositionGroup(packed);
            long groupId = mSource.getGroupId(group);
            if (getPackedPositionType(packed) == PACKED_POSITION_TYPE_GROUP) return mSource.getCombinedGroupId(groupId);
            return mSource.getCombinedChildId(groupId, mSource.getChildId(group, getPackedPositionChild(packed)));
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            long packed = packedAt(position);
            int group = getPackedPositionGroup(packed);
            if (getPackedPositionType(packed) == PACKED_POSITION_TYPE_GROUP) {
                return mSource.getGroupView(group, isExpanded(group), convertView, parent);
            }
            int child = getPackedPositionChild(packed);
            boolean last = child == mSource.getChildrenCount(group) - 1;
            return mSource.getChildView(group, child, last, convertView, parent);
        }

        @Override
        public int getItemViewType(int position) {
            long packed = packedAt(position);
            int group = getPackedPositionGroup(packed);
            boolean isGroup = getPackedPositionType(packed) == PACKED_POSITION_TYPE_GROUP;
            if (mSource instanceof HeterogeneousExpandableList) {
                HeterogeneousExpandableList h = (HeterogeneousExpandableList) mSource;
                return isGroup ? h.getGroupType(group)
                        : h.getGroupTypeCount() + h.getChildType(group, getPackedPositionChild(packed));
            }
            return isGroup ? 0 : 1;
        }

        @Override
        public int getViewTypeCount() {
            if (mSource instanceof HeterogeneousExpandableList) {
                HeterogeneousExpandableList h = (HeterogeneousExpandableList) mSource;
                return h.getGroupTypeCount() + h.getChildTypeCount();
            }
            return 2;
        }

        @Override
        public boolean isEnabled(int position) {
            long packed = packedAt(position);
            if (getPackedPositionType(packed) == PACKED_POSITION_TYPE_GROUP) return true;
            return mSource.isChildSelectable(getPackedPositionGroup(packed), getPackedPositionChild(packed));
        }

        @Override public boolean areAllItemsEnabled() { return mSource.areAllItemsEnabled(); }
        @Override public boolean hasStableIds() { return mSource.hasStableIds(); }
        @Override public boolean isEmpty() { return mSource.isEmpty(); }
    }
}
