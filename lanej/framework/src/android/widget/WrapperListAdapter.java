package android.widget;

/** A ListAdapter that wraps another. */
public interface WrapperListAdapter extends ListAdapter {
    ListAdapter getWrappedAdapter();
}
