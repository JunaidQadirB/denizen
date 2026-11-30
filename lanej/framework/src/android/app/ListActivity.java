package android.app;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ListAdapter;
import android.widget.ListView;

/**
 * An Activity that shows one list. Its content must hold a ListView with the id
 * android.R.id.list (and may hold a view with android.R.id.empty, shown while the
 * list is empty); without setContentView it gets a full-window ListView of its own,
 * as Android's list_content_simple. Item clicks go to onListItemClick.
 */
public class ListActivity extends Activity {
    static final int ID_LIST = 0x0102000a;   // android.R.id.list
    static final int ID_EMPTY = 0x01020004;  // android.R.id.empty

    /** The adapter set with setListAdapter. */
    protected ListAdapter mAdapter;
    /** The content's android.R.id.list. */
    protected ListView mList;

    private boolean mFinishedStart;

    private final AdapterView.OnItemClickListener mOnClickListener =
            (parent, v, position, id) -> onListItemClick((ListView) parent, v, position, id);

    /** Called when an item in the list is clicked. */
    protected void onListItemClick(ListView l, View v, int position, long id) {}

    @Override
    protected void onRestoreInstanceState(Bundle state) {
        ensureList();
        super.onRestoreInstanceState(state);
    }

    /** Finds the list (and empty view) in the new content and hooks up clicks. */
    @Override
    public void onContentChanged() {
        super.onContentChanged();
        View emptyView = findViewById(ID_EMPTY);
        View list = findViewById(ID_LIST);
        if (!(list instanceof ListView)) {
            throw new RuntimeException("Your content must have a ListView whose id attribute is 'android.R.id.list'");
        }
        mList = (ListView) list;
        if (emptyView != null) mList.setEmptyView(emptyView);
        mList.setOnItemClickListener(mOnClickListener);
        if (mFinishedStart) setListAdapter(mAdapter);
        mFinishedStart = true;
    }

    /** Sets the list's adapter, making the default list first when there is no content yet. */
    public void setListAdapter(ListAdapter adapter) {
        synchronized (this) {
            ensureList();
            mAdapter = adapter;
            mList.setAdapter(adapter);
        }
    }

    /** Scrolls the list so position is at the top. */
    public void setSelection(int position) {
        mList.setSelection(position);
    }

    public int getSelectedItemPosition() {
        return mList.getSelectedItemPosition();
    }

    public long getSelectedItemId() {
        return mList.getSelectedItemId();
    }

    public ListView getListView() {
        ensureList();
        return mList;
    }

    public ListAdapter getListAdapter() {
        return mAdapter;
    }

    private void ensureList() {
        if (mList != null) return;
        ListView list = new ListView(this);
        list.setId(ID_LIST);
        list.setDrawSelectorOnTop(false);
        setContentView(list, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }
}
