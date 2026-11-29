package android.app.slice;

import android.app.PendingIntent;
import android.graphics.drawable.Icon;
import android.net.Uri;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Structured content another process draws (inline suggestions, launcher surfaces). */
public final class Slice {
    private final Uri mUri;
    private final SliceSpec mSpec;
    private final List<SliceItem> mItems;
    private final List<String> mHints;

    Slice(Uri uri, SliceSpec spec, List<SliceItem> items, List<String> hints) {
        mUri = uri;
        mSpec = spec;
        mItems = items;
        mHints = hints;
    }

    public Uri getUri() { return mUri; }
    public SliceSpec getSpec() { return mSpec; }
    public List<SliceItem> getItems() { return mItems; }
    public List<String> getHints() { return mHints; }

    public static class Builder {
        private final Uri mUri;
        private final SliceSpec mSpec;
        private final List<SliceItem> mItems = new ArrayList<>();
        private final List<String> mHints = new ArrayList<>();

        public Builder(Uri uri, SliceSpec spec) {
            mUri = uri;
            mSpec = spec;
        }

        public Builder(Builder parent) { this(parent.mUri, parent.mSpec); }

        public Builder addHints(List<String> hints) {
            mHints.addAll(hints);
            return this;
        }

        public Builder addText(CharSequence text, String subType, List<String> hints) {
            mItems.add(new SliceItem(text, SliceItem.FORMAT_TEXT, subType, hints));
            return this;
        }

        public Builder addIcon(Icon icon, String subType, List<String> hints) {
            mItems.add(new SliceItem(icon, SliceItem.FORMAT_IMAGE, subType, hints));
            return this;
        }

        public Builder addAction(PendingIntent action, Slice subSlice, String subType) {
            mItems.add(new SliceItem(subSlice, SliceItem.FORMAT_ACTION, subType, Collections.<String>emptyList()));
            return this;
        }

        public Builder addSubSlice(Slice slice, String subType) {
            mItems.add(new SliceItem(slice, SliceItem.FORMAT_SLICE, subType, slice.getHints()));
            return this;
        }

        public Slice build() { return new Slice(mUri, mSpec, new ArrayList<>(mItems), new ArrayList<>(mHints)); }
    }
}
