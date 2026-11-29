package android.view;

import android.os.Bundle;
import android.util.Pair;
import android.view.autofill.AutofillId;
import android.view.autofill.AutofillValue;
import java.util.List;

/**
 * A view's description for assistants and autofill providers. The system fills one in on
 * Android; nothing asks for one here, so apps only meet the type.
 */
public abstract class ViewStructure {
    public ViewStructure() {}

    public abstract void setId(int id, String packageName, String typeName, String entryName);
    public abstract void setDimens(int left, int top, int scrollX, int scrollY, int width, int height);
    public abstract void setVisibility(int visibility);
    public abstract void setEnabled(boolean state);
    public abstract void setClickable(boolean state);
    public abstract void setLongClickable(boolean state);
    public abstract void setFocusable(boolean state);
    public abstract void setFocused(boolean state);
    public abstract void setSelected(boolean state);
    public abstract void setCheckable(boolean state);
    public abstract void setChecked(boolean state);
    public abstract void setClassName(String className);
    public abstract void setContentDescription(CharSequence contentDescription);
    public abstract void setText(CharSequence text);
    public abstract void setTextStyle(float size, int fgColor, int bgColor, int style);
    public abstract void setHint(CharSequence hint);
    public abstract Bundle getExtras();
    public abstract void setChildCount(int num);
    public abstract int addChildCount(int num);
    public abstract ViewStructure newChild(int index);
    public abstract void setAutofillId(AutofillId id);
    public abstract void setAutofillId(AutofillId parentId, int virtualId);
    public abstract void setAutofillType(int type);
    public abstract void setAutofillHints(String[] hint);
    public abstract void setAutofillValue(AutofillValue value);
    public abstract void setInputType(int inputType);
    public abstract void setDataIsSensitive(boolean sensitive);
    public void setMaxTextLength(int maxLength) {}

    /** An HTML element's tag and attributes, for web content. */
    public abstract static class HtmlInfo {
        public HtmlInfo() {}

        public abstract String getTag();

        public abstract List<Pair<String, String>> getAttributes();
    }
}
