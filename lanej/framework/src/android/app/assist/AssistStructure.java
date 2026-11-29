package android.app.assist;

import android.view.ViewStructure;
import android.view.autofill.AutofillId;
import android.view.autofill.AutofillValue;
import java.util.ArrayList;
import java.util.List;

/** A snapshot of a screen's views, as assistants and autofill providers read it. */
public class AssistStructure {
    private final List<WindowNode> mWindows = new ArrayList<>();

    /** @hide */
    public AssistStructure() {}

    public int getWindowNodeCount() { return mWindows.size(); }
    public WindowNode getWindowNodeAt(int index) { return mWindows.get(index); }

    public static class WindowNode {
        private final CharSequence mTitle;
        private final ViewNode mRoot;

        /** @hide */
        public WindowNode(CharSequence title, ViewNode root) {
            mTitle = title;
            mRoot = root;
        }

        public CharSequence getTitle() { return mTitle; }
        public ViewNode getRootViewNode() { return mRoot; }
    }

    public static class ViewNode {
        private final List<ViewNode> mChildren = new ArrayList<>();

        /** @hide */
        public ViewNode() {}

        public int getChildCount() { return mChildren.size(); }
        public ViewNode getChildAt(int index) { return mChildren.get(index); }
        public AutofillId getAutofillId() { return null; }
        public AutofillValue getAutofillValue() { return null; }
        public String[] getAutofillHints() { return null; }
        public CharSequence[] getAutofillOptions() { return null; }
        public ViewStructure.HtmlInfo getHtmlInfo() { return null; }
        public boolean isFocused() { return false; }
        public int getInputType() { return 0; }
        public String getClassName() { return null; }
        public String getHint() { return null; }
        public CharSequence getText() { return null; }
        public String getIdEntry() { return null; }
        public String getIdPackage() { return null; }
        public String getWebDomain() { return null; }
        public String getWebScheme() { return null; }
    }
}
