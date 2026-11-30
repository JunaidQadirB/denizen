package android.view.inputmethod;

import android.graphics.RectF;

/** An editor's bounds and the area its handwriting input covers. */
public final class EditorBoundsInfo {
    private final RectF mEditorBounds, mHandwritingBounds;

    private EditorBoundsInfo(Builder b) {
        mEditorBounds = b.mEditorBounds;
        mHandwritingBounds = b.mHandwritingBounds;
    }

    public RectF getEditorBounds() { return mEditorBounds == null ? null : new RectF(mEditorBounds); }
    public RectF getHandwritingBounds() { return mHandwritingBounds == null ? null : new RectF(mHandwritingBounds); }

    public static final class Builder {
        RectF mEditorBounds, mHandwritingBounds;

        public Builder() {}
        public Builder setEditorBounds(RectF bounds) {
            mEditorBounds = bounds == null ? null : new RectF(bounds);
            return this;
        }
        public Builder setHandwritingBounds(RectF bounds) {
            mHandwritingBounds = bounds == null ? null : new RectF(bounds);
            return this;
        }
        public EditorBoundsInfo build() { return new EditorBoundsInfo(this); }
    }
}
