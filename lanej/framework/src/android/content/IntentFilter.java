package android.content;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** The actions and categories a receiver wants. Data types and schemes are recorded only. */
public class IntentFilter {
    public static final int SYSTEM_HIGH_PRIORITY = 1000;
    public static final int SYSTEM_LOW_PRIORITY = -1000;

    private final List<String> mActions = new ArrayList<>();
    private final List<String> mCategories = new ArrayList<>();
    private final List<String> mSchemes = new ArrayList<>();
    private int mPriority;

    public IntentFilter() {}

    public IntentFilter(String action) {
        addAction(action);
    }

    public IntentFilter(IntentFilter o) {
        mActions.addAll(o.mActions);
        mCategories.addAll(o.mCategories);
        mSchemes.addAll(o.mSchemes);
        mPriority = o.mPriority;
    }

    public final void addAction(String action) { if (!mActions.contains(action)) mActions.add(action); }
    public final int countActions() { return mActions.size(); }
    public final String getAction(int index) { return mActions.get(index); }
    public final boolean hasAction(String action) { return action != null && mActions.contains(action); }
    public final boolean matchAction(String action) { return hasAction(action); }
    public final Iterator<String> actionsIterator() { return mActions.iterator(); }
    public final void addCategory(String category) { if (!mCategories.contains(category)) mCategories.add(category); }
    public final boolean hasCategory(String category) { return mCategories.contains(category); }
    public final int countCategories() { return mCategories.size(); }
    public final void addDataScheme(String scheme) { mSchemes.add(scheme); }
    public final void addDataType(String type) {}
    public final void setPriority(int priority) { mPriority = priority; }
    public final int getPriority() { return mPriority; }

    /** Matches on the action (and categories, when the Intent has any). */
    public boolean matches(Intent intent) {
        if (!hasAction(intent.getAction())) return false;
        if (intent.getCategories() != null) {
            for (String c : intent.getCategories()) if (!hasCategory(c)) return false;
        }
        return true;
    }
}
