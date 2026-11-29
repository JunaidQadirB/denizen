package android.database;

/** Told when a data set (an adapter's) changes. */
public abstract class DataSetObserver {
    public void onChanged() {}
    public void onInvalidated() {}
}
