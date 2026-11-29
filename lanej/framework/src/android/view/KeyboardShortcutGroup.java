package android.view;

import java.util.ArrayList;
import java.util.List;

/** A titled group of keyboard shortcuts (the Meta+/ helper; nothing shows it here). */
public final class KeyboardShortcutGroup {
    private final CharSequence mLabel;
    private final List<KeyboardShortcutInfo> mItems;

    public KeyboardShortcutGroup(CharSequence label, List<KeyboardShortcutInfo> items) {
        mLabel = label;
        mItems = new ArrayList<>(items);
    }

    public KeyboardShortcutGroup(CharSequence label) {
        this(label, new ArrayList<>());
    }

    public List<KeyboardShortcutInfo> getItems() { return mItems; }
    public CharSequence getLabel() { return mLabel; }
    public void addItem(KeyboardShortcutInfo item) { mItems.add(item); }
}
