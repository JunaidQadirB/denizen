package android.view.accessibility;

import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** What an accessibility event says about its source. Built and dropped here (no services run). */
public class AccessibilityRecord {
    private final List<CharSequence> mText = new ArrayList<>();
    private CharSequence mClassName;
    private CharSequence mContentDescription;
    private CharSequence mBeforeText;
    private boolean mChecked;
    private boolean mEnabled = true;
    private boolean mPassword;
    private boolean mFullScreen;
    private boolean mScrollable;
    private int mItemCount = -1;
    private int mCurrentItemIndex = -1;
    private int mFromIndex = -1;
    private int mToIndex = -1;
    private int mScrollX;
    private int mScrollY;
    private int mMaxScrollX;
    private int mMaxScrollY;
    private int mAddedCount = -1;
    private int mRemovedCount = -1;
    private android.os.Parcelable mParcelableData;

    AccessibilityRecord() {}

    public static AccessibilityRecord obtain() { return new AccessibilityRecord(); }
    public static AccessibilityRecord obtain(AccessibilityRecord record) { return new AccessibilityRecord(); }

    public void setSource(View source) {}
    public void setSource(View root, int virtualDescendantId) {}
    public AccessibilityNodeInfo getSource() { return null; }
    public int getWindowId() { return -1; }
    public boolean isChecked() { return mChecked; }
    public void setChecked(boolean isChecked) { mChecked = isChecked; }
    public boolean isEnabled() { return mEnabled; }
    public void setEnabled(boolean isEnabled) { mEnabled = isEnabled; }
    public boolean isPassword() { return mPassword; }
    public void setPassword(boolean isPassword) { mPassword = isPassword; }
    public boolean isFullScreen() { return mFullScreen; }
    public void setFullScreen(boolean isFullScreen) { mFullScreen = isFullScreen; }
    public boolean isScrollable() { return mScrollable; }
    public void setScrollable(boolean scrollable) { mScrollable = scrollable; }
    public int getItemCount() { return mItemCount; }
    public void setItemCount(int itemCount) { mItemCount = itemCount; }
    public int getCurrentItemIndex() { return mCurrentItemIndex; }
    public void setCurrentItemIndex(int currentItemIndex) { mCurrentItemIndex = currentItemIndex; }
    public int getFromIndex() { return mFromIndex; }
    public void setFromIndex(int fromIndex) { mFromIndex = fromIndex; }
    public int getToIndex() { return mToIndex; }
    public void setToIndex(int toIndex) { mToIndex = toIndex; }
    public int getScrollX() { return mScrollX; }
    public void setScrollX(int scrollX) { mScrollX = scrollX; }
    public int getScrollY() { return mScrollY; }
    public void setScrollY(int scrollY) { mScrollY = scrollY; }
    public int getScrollDeltaX() { return 0; }
    public void setScrollDeltaX(int scrollDeltaX) {}
    public int getScrollDeltaY() { return 0; }
    public void setScrollDeltaY(int scrollDeltaY) {}
    public int getMaxScrollX() { return mMaxScrollX; }
    public void setMaxScrollX(int maxScrollX) { mMaxScrollX = maxScrollX; }
    public int getMaxScrollY() { return mMaxScrollY; }
    public void setMaxScrollY(int maxScrollY) { mMaxScrollY = maxScrollY; }
    public int getAddedCount() { return mAddedCount; }
    public void setAddedCount(int addedCount) { mAddedCount = addedCount; }
    public int getRemovedCount() { return mRemovedCount; }
    public void setRemovedCount(int removedCount) { mRemovedCount = removedCount; }
    public CharSequence getClassName() { return mClassName; }
    public void setClassName(CharSequence className) { mClassName = className; }
    public List<CharSequence> getText() { return mText; }
    public CharSequence getBeforeText() { return mBeforeText; }
    public void setBeforeText(CharSequence beforeText) { mBeforeText = beforeText; }
    public CharSequence getContentDescription() { return mContentDescription; }
    public void setContentDescription(CharSequence contentDescription) { mContentDescription = contentDescription; }
    public android.os.Parcelable getParcelableData() { return mParcelableData; }
    public void setParcelableData(android.os.Parcelable parcelableData) { mParcelableData = parcelableData; }
    public void recycle() {}
}
