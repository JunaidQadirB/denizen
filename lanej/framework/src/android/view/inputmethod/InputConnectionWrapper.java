package android.view.inputmethod;

import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;

/** An InputConnection that passes every call to another one. */
public class InputConnectionWrapper implements InputConnection {
    private InputConnection mTarget;

    public InputConnectionWrapper(InputConnection target, boolean mutable) { mTarget = target; }

    public void setTarget(InputConnection target) { mTarget = target; }

    @Override public CharSequence getTextBeforeCursor(int n, int flags) { return mTarget.getTextBeforeCursor(n, flags); }
    @Override public CharSequence getTextAfterCursor(int n, int flags) { return mTarget.getTextAfterCursor(n, flags); }
    @Override public boolean commitText(CharSequence text, int newCursorPosition) { return mTarget.commitText(text, newCursorPosition); }
    @Override public boolean deleteSurroundingText(int beforeLength, int afterLength) { return mTarget.deleteSurroundingText(beforeLength, afterLength); }
    @Override public boolean finishComposingText() { return mTarget.finishComposingText(); }
    @Override public boolean sendKeyEvent(KeyEvent event) { return mTarget.sendKeyEvent(event); }
    @Override public boolean performEditorAction(int editorAction) { return mTarget.performEditorAction(editorAction); }
    @Override public CharSequence getSelectedText(int flags) { return mTarget.getSelectedText(flags); }
    @Override public int getCursorCapsMode(int reqModes) { return mTarget.getCursorCapsMode(reqModes); }
    @Override public ExtractedText getExtractedText(ExtractedTextRequest request, int flags) { return mTarget.getExtractedText(request, flags); }
    @Override public boolean deleteSurroundingTextInCodePoints(int beforeLength, int afterLength) { return mTarget.deleteSurroundingTextInCodePoints(beforeLength, afterLength); }
    @Override public boolean setComposingText(CharSequence text, int newCursorPosition) { return mTarget.setComposingText(text, newCursorPosition); }
    @Override public boolean setComposingRegion(int start, int end) { return mTarget.setComposingRegion(start, end); }
    @Override public boolean commitCompletion(CompletionInfo text) { return mTarget.commitCompletion(text); }
    @Override public boolean commitCorrection(CorrectionInfo correctionInfo) { return mTarget.commitCorrection(correctionInfo); }
    @Override public boolean setSelection(int start, int end) { return mTarget.setSelection(start, end); }
    @Override public boolean performContextMenuAction(int id) { return mTarget.performContextMenuAction(id); }
    @Override public boolean beginBatchEdit() { return mTarget.beginBatchEdit(); }
    @Override public boolean endBatchEdit() { return mTarget.endBatchEdit(); }
    @Override public boolean clearMetaKeyStates(int states) { return mTarget.clearMetaKeyStates(states); }
    @Override public boolean reportFullscreenMode(boolean enabled) { return mTarget.reportFullscreenMode(enabled); }
    @Override public boolean performPrivateCommand(String action, Bundle data) { return mTarget.performPrivateCommand(action, data); }
    @Override public boolean requestCursorUpdates(int cursorUpdateMode) { return mTarget.requestCursorUpdates(cursorUpdateMode); }
    @Override public Handler getHandler() { return mTarget.getHandler(); }
    @Override public void closeConnection() { mTarget.closeConnection(); }
    @Override public boolean commitContent(InputContentInfo inputContentInfo, int flags, Bundle opts) { return mTarget.commitContent(inputContentInfo, flags, opts); }
}
