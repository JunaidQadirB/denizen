package android.view.inputmethod;

import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;

/**
 * The editor side of a soft keyboard connection (no soft keyboard runs here). The methods past
 * the first seven are Android's too, with defaults, so wrappers and editors can call them.
 */
public interface InputConnection {
    int GET_TEXT_WITH_STYLES = 0x0001;
    int GET_EXTRACTED_TEXT_MONITOR = 0x0001;
    int INPUT_CONTENT_GRANT_READ_URI_PERMISSION = 0x00000001;
    int CURSOR_UPDATE_IMMEDIATE = 1;
    int CURSOR_UPDATE_MONITOR = 1 << 1;

    CharSequence getTextBeforeCursor(int n, int flags);
    CharSequence getTextAfterCursor(int n, int flags);
    boolean commitText(CharSequence text, int newCursorPosition);
    boolean deleteSurroundingText(int beforeLength, int afterLength);
    boolean finishComposingText();
    boolean sendKeyEvent(KeyEvent event);
    boolean performEditorAction(int editorAction);

    default CharSequence getSelectedText(int flags) { return null; }
    default int getCursorCapsMode(int reqModes) { return 0; }
    default ExtractedText getExtractedText(ExtractedTextRequest request, int flags) { return null; }
    default boolean deleteSurroundingTextInCodePoints(int beforeLength, int afterLength) {
        return deleteSurroundingText(beforeLength, afterLength);
    }
    default boolean setComposingText(CharSequence text, int newCursorPosition) { return commitText(text, newCursorPosition); }
    default boolean setComposingRegion(int start, int end) { return false; }
    default boolean commitCompletion(CompletionInfo text) { return commitText(text.getText(), 1); }
    default boolean commitCorrection(CorrectionInfo correctionInfo) { return false; }
    default boolean setSelection(int start, int end) { return false; }
    default boolean performContextMenuAction(int id) { return false; }
    default boolean beginBatchEdit() { return false; }
    default boolean endBatchEdit() { return false; }
    default boolean clearMetaKeyStates(int states) { return false; }
    default boolean reportFullscreenMode(boolean enabled) { return false; }
    default boolean performPrivateCommand(String action, Bundle data) { return false; }
    default boolean requestCursorUpdates(int cursorUpdateMode) { return false; }
    default Handler getHandler() { return null; }
    default void closeConnection() {}
    default boolean commitContent(InputContentInfo inputContentInfo, int flags, Bundle opts) { return false; }
}
