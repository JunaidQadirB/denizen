package android.service.autofill;

import android.os.Bundle;
import android.view.autofill.AutofillId;
import java.util.ArrayList;
import java.util.List;

/** A provider's answer to a fill request. */
public final class FillResponse {
    private final List<Dataset> mDatasets;

    private FillResponse(Builder b) { mDatasets = new ArrayList<>(b.mDatasets); }

    /** @hide */
    public List<Dataset> getDatasets() { return mDatasets; }

    public static final class Builder {
        private final List<Dataset> mDatasets = new ArrayList<>();

        public Builder() {}

        public Builder addDataset(Dataset dataset) {
            if (dataset != null) mDatasets.add(dataset);
            return this;
        }

        public Builder setIgnoredIds(AutofillId... ids) { return this; }
        public Builder setClientState(Bundle clientState) { return this; }
        public FillResponse build() { return new FillResponse(this); }
    }
}
