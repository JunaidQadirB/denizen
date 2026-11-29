package android.widget;

/** An Adapter for a ListView: some items may be disabled (not clickable). */
public interface ListAdapter extends Adapter {
    boolean areAllItemsEnabled();
    boolean isEnabled(int position);
}
