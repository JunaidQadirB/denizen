package android.app;

import android.os.Bundle;
import android.view.ContextMenu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ExpandableListAdapter;
import android.widget.ExpandableListView;

/**
 * An Activity that shows one expandable list. Its content must hold an
 * ExpandableListView with the id android.R.id.list (and may hold android.R.id.empty);
 * without setContentView it gets a full-window one of its own. Child clicks and group
 * expand/collapse come to the activity's listener methods.
 */
public class ExpandableListActivity extends Activity implements View.OnCreateContextMenuListener,
        ExpandableListView.OnChildClickListener, ExpandableListView.OnGroupCollapseListener,
        ExpandableListView.OnGroupExpandListener {
    ExpandableListAdapter mAdapter;
    ExpandableListView mList;
    boolean mFinishedStart;

    /** No items by default; override to fill a long-pressed row's menu. */
    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {}

    @Override
    public boolean onChildClick(ExpandableListView parent, View v, int groupPosition, int childPosition, long id) {
        return false;
    }

    @Override public void onGroupCollapse(int groupPosition) {}
    @Override public void onGroupExpand(int groupPosition) {}

    @Override
    protected void onRestoreInstanceState(Bundle state) {
        ensureList();
        super.onRestoreInstanceState(state);
    }

    /** Finds the list (and empty view) in the new content and hooks up its listeners. */
    @Override
    public void onContentChanged() {
        super.onContentChanged();
        View emptyView = findViewById(ListActivity.ID_EMPTY);
        View list = findViewById(ListActivity.ID_LIST);
        if (!(list instanceof ExpandableListView)) {
            throw new RuntimeException("Your content must have a ExpandableListView whose id attribute is "
                    + "'android.R.id.list'");
        }
        mList = (ExpandableListView) list;
        if (emptyView != null) mList.setEmptyView(emptyView);
        mList.setOnChildClickListener(this);
        mList.setOnGroupExpandListener(this);
        mList.setOnGroupCollapseListener(this);
        if (mFinishedStart) setListAdapter(mAdapter);
        mFinishedStart = true;
    }

    public void setListAdapter(ExpandableListAdapter adapter) {
        synchronized (this) {
            ensureList();
            mAdapter = adapter;
            mList.setAdapter(adapter);
        }
    }

    public ExpandableListView getExpandableListView() {
        ensureList();
        return mList;
    }

    public ExpandableListAdapter getExpandableListAdapter() {
        return mAdapter;
    }

    private void ensureList() {
        if (mList != null) return;
        ExpandableListView list = new ExpandableListView(this);
        list.setId(ListActivity.ID_LIST);
        setContentView(list, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public long getSelectedId() {
        return mList.getSelectedId();
    }

    public long getSelectedPosition() {
        return mList.getSelectedPosition();
    }

    public boolean setSelectedChild(int groupPosition, int childPosition, boolean shouldExpandGroup) {
        return mList.setSelectedChild(groupPosition, childPosition, shouldExpandGroup);
    }

    public void setSelectedGroup(int groupPosition) {
        mList.setSelectedGroup(groupPosition);
    }
}
