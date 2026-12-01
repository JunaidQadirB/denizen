package android.widget;

/** An ExpandableListAdapter whose groups or children come in several view types. */
public interface HeterogeneousExpandableList {
    int getGroupType(int groupPosition);
    int getChildType(int groupPosition, int childPosition);
    int getGroupTypeCount();
    int getChildTypeCount();
}
