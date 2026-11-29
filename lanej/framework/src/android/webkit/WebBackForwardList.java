package android.webkit;

import java.util.ArrayList;
import java.util.List;

/** A copy of a WebView's history: back items, the current one, then forward items. */
public class WebBackForwardList implements Cloneable {
    private final List<WebHistoryItem> mItems;
    private final int mCurrentIndex;

    /** @hide */
    public WebBackForwardList(List<WebHistoryItem> items, int currentIndex) {
        mItems = new ArrayList<>(items);
        mCurrentIndex = currentIndex;
    }

    public WebHistoryItem getCurrentItem() {
        return mCurrentIndex >= 0 && mCurrentIndex < mItems.size() ? mItems.get(mCurrentIndex) : null;
    }

    public int getCurrentIndex() { return mCurrentIndex; }
    public WebHistoryItem getItemAtIndex(int index) { return index >= 0 && index < mItems.size() ? mItems.get(index) : null; }
    public int getSize() { return mItems.size(); }

    @Override
    protected WebBackForwardList clone() { return new WebBackForwardList(mItems, mCurrentIndex); }
}
