package android.app;

import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ListAdapter;
import android.widget.ListView;

/**
 * An Activity showing one ListView (android.R.id.list), with an optional
 * empty view (android.R.id.empty). Its content is the app's own layout, or a
 * full-window list made on first use, as Android's list_content_simple.
 */
@Deprecated
public class ListActivity extends Activity {
    private static final int ID_LIST = 0x0102000a;   // android.R.id.list
    private static final int ID_EMPTY = 0x01020004;  // android.R.id.empty

    protected ListAdapter mAdapter;
    protected ListView mList;

    private final Handler mHandler = new Handler();
    private boolean mFinishedStart;

    private final Runnable mRequestFocus = () -> {
        if (mList != null) mList.requestFocus();
    };

    private final AdapterView.OnItemClickListener mOnClickListener =
            (parent, v, position, id) -> onListItemClick((ListView) parent, v, position, id);

    /** Called when an item of the list is clicked. */
    protected void onListItemClick(ListView l, View v, int position, long id) {}

    @Override
    protected void onRestoreInstanceState(Bundle state) {
        ensureList();
        super.onRestoreInstanceState(state);
    }

    @Override
    protected void onDestroy() {
        mHandler.removeCallbacks(mRequestFocus);
        super.onDestroy();
    }

    /** Finds the list (and empty view) in the new content; the content must have android.R.id.list. */
    @Override
    public void onContentChanged() {
        super.onContentChanged();
        View emptyView = findViewById(ID_EMPTY);
        View list = findViewById(ID_LIST);
        if (!(list instanceof ListView)) {
            throw new RuntimeException(
                    "Your content must have a ListView whose id attribute is 'android.R.id.list'");
        }
        mList = (ListView) list;
        if (emptyView != null) mList.setEmptyView(emptyView);
        mList.setOnItemClickListener(mOnClickListener);
        if (mFinishedStart) setListAdapter(mAdapter);
        mHandler.post(mRequestFocus);
        mFinishedStart = true;
    }

    public void setListAdapter(ListAdapter adapter) {
        synchronized (this) {
            ensureList();
            mAdapter = adapter;
            mList.setAdapter(adapter);
        }
    }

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
        setContentView(list, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }
}
