package android.view;

/** What a View knows about its parent. */
public interface ViewParent {
    ViewParent getParent();
    void requestLayout();
    void invalidateChild(View child);
    void requestDisallowInterceptTouchEvent(boolean disallowIntercept);
}
