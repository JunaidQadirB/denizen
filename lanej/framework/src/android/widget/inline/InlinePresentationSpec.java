package android.widget.inline;

import android.os.Bundle;
import android.util.Size;

/** The size range and style an inline suggestion is drawn in. */
public final class InlinePresentationSpec {
    private final Size mMinSize;
    private final Size mMaxSize;
    private final Bundle mStyle;

    InlinePresentationSpec(Size minSize, Size maxSize, Bundle style) {
        mMinSize = minSize;
        mMaxSize = maxSize;
        mStyle = style;
    }

    public Size getMinSize() { return mMinSize; }
    public Size getMaxSize() { return mMaxSize; }
    public Bundle getStyle() { return mStyle; }

    public static final class Builder {
        private final Size mMinSize;
        private final Size mMaxSize;
        private Bundle mStyle = new Bundle();

        public Builder(Size minSize, Size maxSize) {
            mMinSize = minSize;
            mMaxSize = maxSize;
        }

        public Builder setStyle(Bundle style) { mStyle = style; return this; }
        public InlinePresentationSpec build() { return new InlinePresentationSpec(mMinSize, mMaxSize, mStyle); }
    }
}
