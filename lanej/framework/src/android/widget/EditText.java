package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.text.Editable;
import android.util.AttributeSet;

/** An editable TextView styled by the theme's editTextStyle; see TextView for the editing model. */
public class EditText extends TextView {
    public EditText(Context context) {
        this(context, null);
    }

    public EditText(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.editTextStyle);
    }

    public EditText(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public EditText(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    @Override
    protected boolean getDefaultEditable() {
        return true;
    }

    @Override
    public Editable getText() {
        return (Editable) super.getText();
    }

    public void setSelection(int index) {
        setCursor(index);
    }

    /** Without a selection model the caret goes to stop. */
    public void setSelection(int start, int stop) {
        if (start < 0 || start > length()) {
            throw new IndexOutOfBoundsException("setSelection(" + start + ", " + stop + ")");
        }
        setCursor(stop);
    }

    public void selectAll() {
        setCursor(length());
    }

    public void extendSelection(int index) {
        setCursor(index);
    }
}
