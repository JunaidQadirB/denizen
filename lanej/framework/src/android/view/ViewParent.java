package android.view;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityEvent;

/** What a View knows about its parent. ViewGroup and ViewRootImpl implement it. */
public interface ViewParent {
    ViewParent getParent();
    void requestLayout();
    void invalidateChild(View child);
    void requestDisallowInterceptTouchEvent(boolean disallowIntercept);

    default boolean isLayoutRequested() { return false; }
    default void requestChildFocus(View child, View focused) {}
    default void clearChildFocus(View child) {}
    default View focusSearch(View v, int direction) { return null; }
    default void focusableViewAvailable(View v) {}
    default boolean getChildVisibleRect(View child, Rect r, android.graphics.Point offset) { return true; }
    default boolean requestChildRectangleOnScreen(View child, Rect rectangle, boolean immediate) { return false; }
    default void childDrawableStateChanged(View child) {}
    default void recomputeViewAttributes(View child) {}
    default void requestTransparentRegion(View child) {}
    default void requestFitSystemWindows() {}
    default boolean showContextMenuForChild(View originalView) { return false; }
    default boolean showContextMenuForChild(View originalView, float x, float y) { return false; }
    default void createContextMenu(ContextMenu menu) {}
    default ActionMode startActionModeForChild(View originalView, ActionMode.Callback callback) { return null; }
    default ActionMode startActionModeForChild(View originalView, ActionMode.Callback callback, int type) { return null; }
    default ViewParent invalidateChildInParent(int[] location, Rect r) { return null; }
    default void onDescendantInvalidated(View child, View target) {}
    default ViewParent getParentForAccessibility() { return getParent(); }
    default boolean requestSendAccessibilityEvent(View child, AccessibilityEvent event) { return false; }
    default void notifySubtreeAccessibilityStateChanged(View child, View source, int changeType) {}
    default void childHasTransientStateChanged(View child, boolean hasTransientState) {}
    default int getLayoutDirection() { return View.LAYOUT_DIRECTION_LTR; }
    default int getTextDirection() { return 0; }
    default int getTextAlignment() { return 0; }
    default boolean canResolveLayoutDirection() { return true; }
    default boolean isLayoutDirectionResolved() { return true; }
    default boolean isTextDirectionResolved() { return true; }
    default boolean isTextAlignmentResolved() { return true; }
    default void bringChildToFront(View child) {}
    default boolean onStartNestedScroll(View child, View target, int nestedScrollAxes) { return false; }
    default void onNestedScrollAccepted(View child, View target, int nestedScrollAxes) {}
    default void onStopNestedScroll(View target) {}
    default void onNestedScroll(View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed) {}
    default void onNestedPreScroll(View target, int dx, int dy, int[] consumed) {}
    default boolean onNestedFling(View target, float velocityX, float velocityY, boolean consumed) { return false; }
    default boolean onNestedPreFling(View target, float velocityX, float velocityY) { return false; }
    default boolean onNestedPrePerformAccessibilityAction(View target, int action, android.os.Bundle arguments) { return false; }
}
