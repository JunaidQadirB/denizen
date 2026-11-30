package android.view.accessibility;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * A node of the accessibility tree. No accessibility service runs here, so
 * nodes are built when a view asks for one and dropped; setters record values.
 */
public class AccessibilityNodeInfo {
    public static final int ACTION_FOCUS = 0x00000001;
    public static final int ACTION_CLEAR_FOCUS = 0x00000002;
    public static final int ACTION_SELECT = 0x00000004;
    public static final int ACTION_CLEAR_SELECTION = 0x00000008;
    public static final int ACTION_CLICK = 0x00000010;
    public static final int ACTION_LONG_CLICK = 0x00000020;
    public static final int ACTION_ACCESSIBILITY_FOCUS = 0x00000040;
    public static final int ACTION_CLEAR_ACCESSIBILITY_FOCUS = 0x00000080;
    public static final int ACTION_SCROLL_FORWARD = 0x00001000;
    public static final int ACTION_SCROLL_BACKWARD = 0x00002000;
    public static final int ACTION_COPY = 0x00004000;
    public static final int ACTION_PASTE = 0x00008000;
    public static final int ACTION_CUT = 0x00010000;
    public static final int ACTION_SET_SELECTION = 0x00020000;
    public static final int ACTION_EXPAND = 0x00040000;
    public static final int ACTION_COLLAPSE = 0x00080000;
    public static final int ACTION_DISMISS = 0x00100000;
    public static final int ACTION_SET_TEXT = 0x00200000;
    public static final int FOCUS_INPUT = 1;
    public static final int FOCUS_ACCESSIBILITY = 2;

    /** An action a node supports. */
    public static final class AccessibilityAction {
        public static final AccessibilityAction ACTION_CLICK = new AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null);
        public static final AccessibilityAction ACTION_LONG_CLICK = new AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, null);
        public static final AccessibilityAction ACTION_SCROLL_FORWARD = new AccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null);
        public static final AccessibilityAction ACTION_SCROLL_BACKWARD = new AccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, null);
        // The rest of the standard set: AndroidX's AccessibilityActionCompat reads every one
        // when it loads. Bit actions use the ACTION_* masks; the others android.R.id values.
        public static final AccessibilityAction ACTION_FOCUS = new AccessibilityAction(AccessibilityNodeInfo.ACTION_FOCUS, null);
        public static final AccessibilityAction ACTION_CLEAR_FOCUS = new AccessibilityAction(AccessibilityNodeInfo.ACTION_CLEAR_FOCUS, null);
        public static final AccessibilityAction ACTION_SELECT = new AccessibilityAction(AccessibilityNodeInfo.ACTION_SELECT, null);
        public static final AccessibilityAction ACTION_CLEAR_SELECTION = new AccessibilityAction(AccessibilityNodeInfo.ACTION_CLEAR_SELECTION, null);
        public static final AccessibilityAction ACTION_ACCESSIBILITY_FOCUS = new AccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
        public static final AccessibilityAction ACTION_CLEAR_ACCESSIBILITY_FOCUS = new AccessibilityAction(AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS, null);
        public static final AccessibilityAction ACTION_NEXT_AT_MOVEMENT_GRANULARITY = new AccessibilityAction(0x00000100, null);
        public static final AccessibilityAction ACTION_PREVIOUS_AT_MOVEMENT_GRANULARITY = new AccessibilityAction(0x00000200, null);
        public static final AccessibilityAction ACTION_NEXT_HTML_ELEMENT = new AccessibilityAction(0x00000400, null);
        public static final AccessibilityAction ACTION_PREVIOUS_HTML_ELEMENT = new AccessibilityAction(0x00000800, null);
        public static final AccessibilityAction ACTION_COPY = new AccessibilityAction(AccessibilityNodeInfo.ACTION_COPY, null);
        public static final AccessibilityAction ACTION_PASTE = new AccessibilityAction(AccessibilityNodeInfo.ACTION_PASTE, null);
        public static final AccessibilityAction ACTION_CUT = new AccessibilityAction(AccessibilityNodeInfo.ACTION_CUT, null);
        public static final AccessibilityAction ACTION_SET_SELECTION = new AccessibilityAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, null);
        public static final AccessibilityAction ACTION_EXPAND = new AccessibilityAction(AccessibilityNodeInfo.ACTION_EXPAND, null);
        public static final AccessibilityAction ACTION_COLLAPSE = new AccessibilityAction(AccessibilityNodeInfo.ACTION_COLLAPSE, null);
        public static final AccessibilityAction ACTION_DISMISS = new AccessibilityAction(AccessibilityNodeInfo.ACTION_DISMISS, null);
        public static final AccessibilityAction ACTION_SET_TEXT = new AccessibilityAction(AccessibilityNodeInfo.ACTION_SET_TEXT, null);
        public static final AccessibilityAction ACTION_SHOW_ON_SCREEN = new AccessibilityAction(0x01020036, null);
        public static final AccessibilityAction ACTION_SCROLL_TO_POSITION = new AccessibilityAction(0x01020037, null);
        public static final AccessibilityAction ACTION_SCROLL_UP = new AccessibilityAction(0x01020038, null);
        public static final AccessibilityAction ACTION_SCROLL_LEFT = new AccessibilityAction(0x01020039, null);
        public static final AccessibilityAction ACTION_SCROLL_DOWN = new AccessibilityAction(0x0102003a, null);
        public static final AccessibilityAction ACTION_SCROLL_RIGHT = new AccessibilityAction(0x0102003b, null);
        public static final AccessibilityAction ACTION_CONTEXT_CLICK = new AccessibilityAction(0x0102003c, null);
        public static final AccessibilityAction ACTION_SET_PROGRESS = new AccessibilityAction(0x0102003d, null);
        public static final AccessibilityAction ACTION_MOVE_WINDOW = new AccessibilityAction(0x01020042, null);
        public static final AccessibilityAction ACTION_SHOW_TOOLTIP = new AccessibilityAction(0x01020044, null);
        public static final AccessibilityAction ACTION_HIDE_TOOLTIP = new AccessibilityAction(0x01020045, null);
        public static final AccessibilityAction ACTION_PAGE_UP = new AccessibilityAction(0x01020046, null);
        public static final AccessibilityAction ACTION_PAGE_DOWN = new AccessibilityAction(0x01020047, null);
        public static final AccessibilityAction ACTION_PAGE_LEFT = new AccessibilityAction(0x01020048, null);
        public static final AccessibilityAction ACTION_PAGE_RIGHT = new AccessibilityAction(0x01020049, null);
        public static final AccessibilityAction ACTION_PRESS_AND_HOLD = new AccessibilityAction(0x0102004a, null);
        public static final AccessibilityAction ACTION_IME_ENTER = new AccessibilityAction(0x01020054, null);
        public static final AccessibilityAction ACTION_DRAG_START = new AccessibilityAction(0x01020055, null);
        public static final AccessibilityAction ACTION_DRAG_DROP = new AccessibilityAction(0x01020056, null);
        public static final AccessibilityAction ACTION_DRAG_CANCEL = new AccessibilityAction(0x01020057, null);
        public static final AccessibilityAction ACTION_SHOW_TEXT_SUGGESTIONS = new AccessibilityAction(0x01020058, null);
        public static final AccessibilityAction ACTION_SCROLL_IN_DIRECTION = new AccessibilityAction(0x0102005e, null);
        private final int mId;
        private final CharSequence mLabel;

        public AccessibilityAction(int actionId, CharSequence label) {
            mId = actionId;
            mLabel = label;
        }

        public int getId() { return mId; }
        public CharSequence getLabel() { return mLabel; }
    }

    /** Collection shape (lists, grids). */
    public static final class CollectionInfo {
        public static final int SELECTION_MODE_NONE = 0;
        public static CollectionInfo obtain(int rowCount, int columnCount, boolean hierarchical) { return new CollectionInfo(); }
        public static CollectionInfo obtain(int rowCount, int columnCount, boolean hierarchical, int selectionMode) { return new CollectionInfo(); }
    }

    /** A collection item's position. */
    public static final class CollectionItemInfo {
        public static CollectionItemInfo obtain(int rowIndex, int rowSpan, int columnIndex, int columnSpan, boolean heading) { return new CollectionItemInfo(); }
        public static CollectionItemInfo obtain(int rowIndex, int rowSpan, int columnIndex, int columnSpan, boolean heading, boolean selected) { return new CollectionItemInfo(); }
    }

    /** A range (progress bars, sliders). */
    public static final class RangeInfo {
        public static RangeInfo obtain(int type, float min, float max, float current) { return new RangeInfo(); }
    }

    private CharSequence mText;
    private CharSequence mClassName;
    private CharSequence mContentDescription;
    private CharSequence mPackageName;
    private final List<AccessibilityAction> mActions = new ArrayList<>();
    private final Bundle mExtras = new Bundle();
    private boolean mClickable;
    private boolean mEnabled = true;
    private boolean mFocusable;
    private boolean mCheckable;
    private boolean mChecked;
    private boolean mSelected;
    private boolean mScrollable;
    private boolean mVisible = true;

    AccessibilityNodeInfo() {}

    public static AccessibilityNodeInfo obtain() { return new AccessibilityNodeInfo(); }
    public static AccessibilityNodeInfo obtain(View source) { return new AccessibilityNodeInfo(); }
    public static AccessibilityNodeInfo obtain(View root, int virtualDescendantId) { return new AccessibilityNodeInfo(); }
    public static AccessibilityNodeInfo obtain(AccessibilityNodeInfo info) { return new AccessibilityNodeInfo(); }

    public void setSource(View source) {}
    public void setSource(View root, int virtualDescendantId) {}
    public void setParent(View parent) {}
    public void setParent(View root, int virtualDescendantId) {}
    public void addChild(View child) {}
    public void addChild(View root, int virtualDescendantId) {}
    public int getChildCount() { return 0; }
    public void addAction(int action) { mActions.add(new AccessibilityAction(action, null)); }
    public void addAction(AccessibilityAction action) { mActions.add(action); }
    public boolean removeAction(AccessibilityAction action) { return mActions.remove(action); }
    public List<AccessibilityAction> getActionList() { return mActions; }
    public int getActions() { int a = 0; for (AccessibilityAction x : mActions) a |= x.getId(); return a; }
    public boolean performAction(int action) { return false; }
    public boolean performAction(int action, Bundle arguments) { return false; }
    public void getBoundsInParent(Rect outBounds) { outBounds.setEmpty(); }
    public void setBoundsInParent(Rect bounds) {}
    public void getBoundsInScreen(Rect outBounds) { outBounds.setEmpty(); }
    public void setBoundsInScreen(Rect bounds) {}
    public CharSequence getText() { return mText; }
    public void setText(CharSequence text) { mText = text; }
    public CharSequence getClassName() { return mClassName; }
    public void setClassName(CharSequence className) { mClassName = className; }
    public CharSequence getContentDescription() { return mContentDescription; }
    public void setContentDescription(CharSequence contentDescription) { mContentDescription = contentDescription; }
    public CharSequence getPackageName() { return mPackageName; }
    public void setPackageName(CharSequence packageName) { mPackageName = packageName; }
    public Bundle getExtras() { return mExtras; }
    public boolean isClickable() { return mClickable; }
    public void setClickable(boolean clickable) { mClickable = clickable; }
    public boolean isLongClickable() { return false; }
    public void setLongClickable(boolean longClickable) {}
    public boolean isEnabled() { return mEnabled; }
    public void setEnabled(boolean enabled) { mEnabled = enabled; }
    public boolean isFocusable() { return mFocusable; }
    public void setFocusable(boolean focusable) { mFocusable = focusable; }
    public boolean isFocused() { return false; }
    public void setFocused(boolean focused) {}
    public boolean isCheckable() { return mCheckable; }
    public void setCheckable(boolean checkable) { mCheckable = checkable; }
    public boolean isChecked() { return mChecked; }
    public void setChecked(boolean checked) { mChecked = checked; }
    public boolean isSelected() { return mSelected; }
    public void setSelected(boolean selected) { mSelected = selected; }
    public boolean isScrollable() { return mScrollable; }
    public void setScrollable(boolean scrollable) { mScrollable = scrollable; }
    public boolean isVisibleToUser() { return mVisible; }
    public void setVisibleToUser(boolean visibleToUser) { mVisible = visibleToUser; }
    public boolean isPassword() { return false; }
    public void setPassword(boolean password) {}
    public boolean isAccessibilityFocused() { return false; }
    public void setAccessibilityFocused(boolean focused) {}
    public void setEditable(boolean editable) {}
    public boolean isEditable() { return false; }
    public void setHeading(boolean isHeading) {}
    public void setScreenReaderFocusable(boolean focusable) {}
    public void setPaneTitle(CharSequence paneTitle) {}
    public void setTooltipText(CharSequence tooltipText) {}
    public void setHintText(CharSequence hintText) {}
    public void setShowingHintText(boolean showingHintText) {}
    public void setError(CharSequence error) {}
    public void setContentInvalid(boolean contentInvalid) {}
    public void setDismissable(boolean dismissable) {}
    public void setImportantForAccessibility(boolean important) {}
    public void setMovementGranularities(int granularities) {}
    public void setViewIdResourceName(String viewId) {}
    public void setLabelFor(View labeled) {}
    public void setLabeledBy(View label) {}
    public void setTraversalBefore(View view) {}
    public void setTraversalAfter(View view) {}
    public void setCollectionInfo(CollectionInfo collectionInfo) {}
    public void setCollectionItemInfo(CollectionItemInfo collectionItemInfo) {}
    public void setRangeInfo(RangeInfo rangeInfo) {}
    public void setInputType(int inputType) {}
    public void setMaxTextLength(int max) {}
    public void setTextSelection(int start, int end) {}
    public void setLiveRegion(int mode) {}
    public void setMultiLine(boolean multiLine) {}
    public void setCanOpenPopup(boolean opensPopup) {}
    public void setContextClickable(boolean contextClickable) {}
    public void setDrawingOrder(int drawingOrderInParent) {}
    public void recycle() {}
}
