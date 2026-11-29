package android.content.pm;

import android.app.Person;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.LocusId;
import android.graphics.drawable.Icon;
import android.os.PersistableBundle;
import java.util.Set;

/** A launcher shortcut. */
public final class ShortcutInfo {
    private final String mId;
    private final CharSequence mShortLabel;
    private final CharSequence mLongLabel;
    private final Intent[] mIntents;
    private final int mRank;

    private ShortcutInfo(Builder b) {
        mId = b.mId;
        mShortLabel = b.mShortLabel;
        mLongLabel = b.mLongLabel;
        mIntents = b.mIntents;
        mRank = b.mRank;
    }

    public String getId() { return mId; }
    public CharSequence getShortLabel() { return mShortLabel; }
    public CharSequence getLongLabel() { return mLongLabel; }
    public Intent getIntent() { return mIntents == null || mIntents.length == 0 ? null : mIntents[mIntents.length - 1]; }
    public Intent[] getIntents() { return mIntents; }
    public int getRank() { return mRank; }

    public static class Builder {
        private final String mId;
        private CharSequence mShortLabel;
        private CharSequence mLongLabel;
        private Intent[] mIntents;
        private int mRank;

        public Builder(Context context, String id) { mId = id; }

        public Builder setShortLabel(CharSequence label) { mShortLabel = label; return this; }
        public Builder setLongLabel(CharSequence label) { mLongLabel = label; return this; }
        public Builder setDisabledMessage(CharSequence message) { return this; }
        public Builder setIntent(Intent intent) { mIntents = new Intent[] {intent}; return this; }
        public Builder setIntents(Intent[] intents) { mIntents = intents; return this; }
        public Builder setIcon(Icon icon) { return this; }
        public Builder setActivity(ComponentName activity) { return this; }
        public Builder setCategories(Set<String> categories) { return this; }
        public Builder setExtras(PersistableBundle extras) { return this; }
        public Builder setRank(int rank) { mRank = rank; return this; }
        public Builder setLongLived(boolean longLived) { return this; }
        public Builder setPerson(Person person) { return this; }
        public Builder setPersons(Person[] persons) { return this; }
        public Builder setLocusId(LocusId locusId) { return this; }
        public Builder setExcludedFromSurfaces(int surfaces) { return this; }

        public ShortcutInfo build() {
            if (mShortLabel == null) throw new IllegalArgumentException("Shortcut must have a non-empty label");
            if (mIntents == null) throw new IllegalArgumentException("Shortcut must have an intent");
            return new ShortcutInfo(this);
        }
    }
}
