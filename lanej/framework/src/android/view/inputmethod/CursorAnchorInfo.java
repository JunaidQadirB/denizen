package android.view.inputmethod;

import android.graphics.Matrix;
import android.graphics.RectF;

/**
 * Where an editor's cursor and composing text sit on screen, for placing the keyboard's
 * candidate window. Compose's text fields report one on every change.
 */
public final class CursorAnchorInfo {
    public static final int FLAG_HAS_VISIBLE_REGION = 0x01;
    public static final int FLAG_HAS_INVISIBLE_REGION = 0x02;
    public static final int FLAG_IS_RTL = 0x04;

    private final int mSelectionStart, mSelectionEnd, mComposingTextStart;
    private final CharSequence mComposingText;
    private final int mInsertionMarkerFlags;
    private final float mInsertionMarkerHorizontal, mInsertionMarkerTop, mInsertionMarkerBaseline, mInsertionMarkerBottom;
    private final Matrix mMatrix;
    private final android.util.SparseArray<RectF> mCharacterBounds;
    private final android.util.SparseIntArray mCharacterFlags;
    private final EditorBoundsInfo mEditorBoundsInfo;

    private CursorAnchorInfo(Builder b) {
        mSelectionStart = b.mSelectionStart;
        mSelectionEnd = b.mSelectionEnd;
        mComposingTextStart = b.mComposingTextStart;
        mComposingText = b.mComposingText;
        mInsertionMarkerFlags = b.mInsertionMarkerFlags;
        mInsertionMarkerHorizontal = b.mInsertionMarkerHorizontal;
        mInsertionMarkerTop = b.mInsertionMarkerTop;
        mInsertionMarkerBaseline = b.mInsertionMarkerBaseline;
        mInsertionMarkerBottom = b.mInsertionMarkerBottom;
        mMatrix = new Matrix(b.mMatrix);
        mCharacterBounds = b.mCharacterBounds.clone();
        mCharacterFlags = b.mCharacterFlags.clone();
        mEditorBoundsInfo = b.mEditorBoundsInfo;
    }

    public int getSelectionStart() { return mSelectionStart; }
    public int getSelectionEnd() { return mSelectionEnd; }
    public int getComposingTextStart() { return mComposingTextStart; }
    public CharSequence getComposingText() { return mComposingText; }
    public int getInsertionMarkerFlags() { return mInsertionMarkerFlags; }
    public float getInsertionMarkerHorizontal() { return mInsertionMarkerHorizontal; }
    public float getInsertionMarkerTop() { return mInsertionMarkerTop; }
    public float getInsertionMarkerBaseline() { return mInsertionMarkerBaseline; }
    public float getInsertionMarkerBottom() { return mInsertionMarkerBottom; }
    public Matrix getMatrix() { return new Matrix(mMatrix); }
    public RectF getCharacterBounds(int index) {
        RectF r = mCharacterBounds.get(index);
        return r == null ? null : new RectF(r);
    }
    public int getCharacterBoundsFlags(int index) { return mCharacterFlags.get(index, 0); }
    public EditorBoundsInfo getEditorBoundsInfo() { return mEditorBoundsInfo; }

    public static final class Builder {
        int mSelectionStart = -1, mSelectionEnd = -1, mComposingTextStart = -1;
        CharSequence mComposingText;
        int mInsertionMarkerFlags;
        float mInsertionMarkerHorizontal = Float.NaN, mInsertionMarkerTop = Float.NaN;
        float mInsertionMarkerBaseline = Float.NaN, mInsertionMarkerBottom = Float.NaN;
        final Matrix mMatrix = new Matrix();
        final android.util.SparseArray<RectF> mCharacterBounds = new android.util.SparseArray<>();
        final android.util.SparseIntArray mCharacterFlags = new android.util.SparseIntArray();
        EditorBoundsInfo mEditorBoundsInfo;

        public Builder() {}

        public Builder setSelectionRange(int start, int end) {
            mSelectionStart = start;
            mSelectionEnd = end;
            return this;
        }
        public Builder setComposingText(int start, CharSequence text) {
            mComposingTextStart = start;
            mComposingText = text;
            return this;
        }
        public Builder setInsertionMarkerLocation(float horizontal, float top, float baseline, float bottom, int flags) {
            mInsertionMarkerHorizontal = horizontal;
            mInsertionMarkerTop = top;
            mInsertionMarkerBaseline = baseline;
            mInsertionMarkerBottom = bottom;
            mInsertionMarkerFlags = flags;
            return this;
        }
        public Builder addCharacterBounds(int index, float left, float top, float right, float bottom, int flags) {
            mCharacterBounds.put(index, new RectF(left, top, right, bottom));
            mCharacterFlags.put(index, flags);
            return this;
        }
        public Builder setMatrix(Matrix matrix) {
            mMatrix.set(matrix == null ? new Matrix() : matrix);
            return this;
        }
        public Builder setEditorBoundsInfo(EditorBoundsInfo info) {
            mEditorBoundsInfo = info;
            return this;
        }
        public Builder setTextAppearanceInfo(Object info) { return this; }
        public Builder addVisibleLineBounds(float left, float top, float right, float bottom) { return this; }
        public Builder clearVisibleLineBounds() { return this; }
        public CursorAnchorInfo build() { return new CursorAnchorInfo(this); }
        public void reset() {
            mSelectionStart = mSelectionEnd = mComposingTextStart = -1;
            mComposingText = null;
            mInsertionMarkerFlags = 0;
            mInsertionMarkerHorizontal = mInsertionMarkerTop = mInsertionMarkerBaseline = mInsertionMarkerBottom = Float.NaN;
            mMatrix.reset();
            mCharacterBounds.clear();
            mCharacterFlags.clear();
            mEditorBoundsInfo = null;
        }
    }
}
