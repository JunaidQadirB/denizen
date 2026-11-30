package android.widget;

/** An adapter whose data a Filter can narrow (AutoCompleteTextView needs one). */
public interface Filterable {
    Filter getFilter();
}
