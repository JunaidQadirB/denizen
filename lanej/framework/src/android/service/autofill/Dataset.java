package android.service.autofill;

import android.content.IntentSender;
import android.view.autofill.AutofillId;
import android.view.autofill.AutofillValue;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.List;

/** Values a provider offers for some fields. */
public final class Dataset {
    private final List<AutofillId> mIds;
    private final List<AutofillValue> mValues;

    private Dataset(Builder b) {
        mIds = new ArrayList<>(b.mIds);
        mValues = new ArrayList<>(b.mValues);
    }

    /** @hide */
    public List<AutofillId> getFieldIds() { return mIds; }

    /** @hide */
    public List<AutofillValue> getFieldValues() { return mValues; }

    public static final class Builder {
        private final List<AutofillId> mIds = new ArrayList<>();
        private final List<AutofillValue> mValues = new ArrayList<>();

        public Builder() {}

        public Builder(RemoteViews presentation) {}

        public Builder setValue(AutofillId id, AutofillValue value) {
            mIds.add(id);
            mValues.add(value);
            return this;
        }

        public Builder setValue(AutofillId id, AutofillValue value, RemoteViews presentation) { return setValue(id, value); }
        public Builder setAuthentication(IntentSender authentication) { return this; }
        public Builder setInlinePresentation(InlinePresentation inlinePresentation) { return this; }
        public Builder setId(String id) { return this; }

        public Dataset build() {
            if (mIds.isEmpty()) throw new IllegalStateException("at least one value must be set");
            return new Dataset(this);
        }
    }
}
