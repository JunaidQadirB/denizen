package android.view.inputmethod;

/** The editor side of a soft keyboard connection (no soft keyboard runs here). */
public interface InputConnection {
    CharSequence getTextBeforeCursor(int n, int flags);
    CharSequence getTextAfterCursor(int n, int flags);
    boolean commitText(CharSequence text, int newCursorPosition);
    boolean deleteSurroundingText(int beforeLength, int afterLength);
    boolean finishComposingText();
    boolean sendKeyEvent(android.view.KeyEvent event);
    boolean performEditorAction(int editorAction);
}
