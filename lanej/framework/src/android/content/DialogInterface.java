package android.content;

/** A dialog: something that can be cancelled and dismissed. */
public interface DialogInterface {
    int BUTTON_POSITIVE = -1;
    int BUTTON_NEGATIVE = -2;
    int BUTTON_NEUTRAL = -3;
    @Deprecated int BUTTON1 = BUTTON_POSITIVE;
    @Deprecated int BUTTON2 = BUTTON_NEGATIVE;
    @Deprecated int BUTTON3 = BUTTON_NEUTRAL;

    void cancel();
    void dismiss();

    /** Told when the dialog is cancelled. */
    interface OnCancelListener { void onCancel(DialogInterface dialog); }
    /** Told when the dialog is dismissed. */
    interface OnDismissListener { void onDismiss(DialogInterface dialog); }
    /** Told when the dialog is shown. */
    interface OnShowListener { void onShow(DialogInterface dialog); }
    /** Told when a dialog button or list item is clicked. */
    interface OnClickListener { void onClick(DialogInterface dialog, int which); }
    /** Told when a multiple-choice item changes. */
    interface OnMultiChoiceClickListener { void onClick(DialogInterface dialog, int which, boolean isChecked); }
    /** Told about keys while the dialog is focused. */
    interface OnKeyListener { boolean onKey(DialogInterface dialog, int keyCode, android.view.KeyEvent event); }
}
