package android.widget;

import android.content.Context;
import android.content.Intent;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.List;

/**
 * A tabbed container: a TabWidget (android:id/tabs) of indicators and a
 * FrameLayout (android:id/tabcontent) whose child for the current tab is
 * shown while the other tabs' contents are GONE. Call setup() after
 * inflating, then addTab for each TabSpec. Content comes from a view id under
 * tabcontent or from a TabContentFactory; activity (Intent) content needs
 * LocalActivityManager, which this runtime does not have.
 */
public class TabHost extends FrameLayout {
    private static final int TABS_ID = 0x01020013;        // android.R.id.tabs
    private static final int TABCONTENT_ID = 0x01020011;  // android.R.id.tabcontent

    /** Told when the current tab changes. */
    public interface OnTabChangeListener {
        void onTabChanged(String tabId);
    }

    /** Makes a tab's content on first selection. */
    public interface TabContentFactory {
        View createTabContent(String tag);
    }

    private interface IndicatorStrategy {
        View createIndicatorView();
    }

    private interface ContentStrategy {
        View getContentView();
        void tabClosed();
    }

    private TabWidget mTabWidget;
    private FrameLayout mTabContent;
    private final List<TabSpec> mTabSpecs = new ArrayList<>(2);
    protected int mCurrentTab = -1;
    private View mCurrentView;
    private OnTabChangeListener mOnTabChangeListener;

    public TabHost(Context context) {
        super(context);
    }

    public TabHost(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public TabHost(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public TabHost(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public TabSpec newTabSpec(String tag) {
        if (tag == null) throw new IllegalArgumentException("tag must be non-null");
        return new TabSpec(tag);
    }

    /** Finds the TabWidget and the tab content; call before addTab. */
    public void setup() {
        mTabWidget = findViewById(TABS_ID);
        if (mTabWidget == null) {
            throw new RuntimeException(
                    "Your TabHost must have a TabWidget whose id attribute is 'android.R.id.tabs'");
        }
        mTabWidget.setTabSelectionListener((tabIndex, clicked) -> {
            setCurrentTab(tabIndex);
            if (clicked) mTabContent.requestFocus(View.FOCUS_FORWARD);
        });
        mTabContent = findViewById(TABCONTENT_ID);
        if (mTabContent == null) {
            throw new RuntimeException("Your TabHost must have a FrameLayout whose id attribute is "
                    + "'android.R.id.tabcontent'");
        }
    }

    public void addTab(TabSpec tabSpec) {
        if (tabSpec.mIndicatorStrategy == null) throw new IllegalArgumentException("you must specify a way to create the tab indicator.");
        if (tabSpec.mContentStrategy == null) throw new IllegalArgumentException("you must specify a way to create the tab content");
        View tabIndicator = tabSpec.mIndicatorStrategy.createIndicatorView();
        mTabWidget.addView(tabIndicator);
        mTabSpecs.add(tabSpec);
        if (mCurrentTab == -1) setCurrentTab(0);
    }

    public void clearAllTabs() {
        mTabWidget.removeAllViews();
        mTabContent.removeAllViews();
        mTabSpecs.clear();
        mCurrentTab = -1;
        mCurrentView = null;
        requestLayout();
        invalidate();
    }

    public TabWidget getTabWidget() { return mTabWidget; }
    public int getCurrentTab() { return mCurrentTab; }

    public String getCurrentTabTag() {
        return mCurrentTab >= 0 && mCurrentTab < mTabSpecs.size() ? mTabSpecs.get(mCurrentTab).getTag() : null;
    }

    public View getCurrentTabView() {
        return mCurrentTab >= 0 && mCurrentTab < mTabSpecs.size() ? mTabWidget.getChildTabViewAt(mCurrentTab) : null;
    }

    public View getCurrentView() { return mCurrentView; }

    public void setCurrentTabByTag(String tag) {
        for (int i = 0; i < mTabSpecs.size(); i++) {
            if (mTabSpecs.get(i).getTag().equals(tag)) {
                setCurrentTab(i);
                return;
            }
        }
    }

    public FrameLayout getTabContentView() { return mTabContent; }

    public void setCurrentTab(int index) {
        if (index < 0 || index >= mTabSpecs.size() || index == mCurrentTab) return;
        if (mCurrentTab != -1) mTabSpecs.get(mCurrentTab).mContentStrategy.tabClosed();
        mCurrentTab = index;
        TabSpec spec = mTabSpecs.get(index);
        mTabWidget.focusCurrentTab(mCurrentTab);
        mCurrentView = spec.mContentStrategy.getContentView();
        if (mCurrentView.getParent() == null) {
            mTabContent.addView(mCurrentView, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        if (!mTabWidget.hasFocus()) mCurrentView.requestFocus();
        if (mOnTabChangeListener != null) mOnTabChangeListener.onTabChanged(getCurrentTabTag());
    }

    public void setOnTabChangedListener(OnTabChangeListener l) { mOnTabChangeListener = l; }

    @Override
    public CharSequence getAccessibilityClassName() {
        return TabHost.class.getName();
    }

    /** A tab: its tag, its indicator and its content. */
    public class TabSpec {
        private final String mTag;
        private IndicatorStrategy mIndicatorStrategy;
        private ContentStrategy mContentStrategy;

        private TabSpec(String tag) {
            mTag = tag;
        }

        public TabSpec setIndicator(CharSequence label) {
            mIndicatorStrategy = () -> new TabIndicatorView(getContext(), label, null);
            return this;
        }

        public TabSpec setIndicator(CharSequence label, Drawable icon) {
            mIndicatorStrategy = () -> new TabIndicatorView(getContext(), label, icon);
            return this;
        }

        public TabSpec setIndicator(View view) {
            mIndicatorStrategy = () -> view;
            return this;
        }

        /** Content is the view with this id under android:id/tabcontent. */
        public TabSpec setContent(int viewId) {
            mContentStrategy = new ViewIdContentStrategy(viewId);
            return this;
        }

        public TabSpec setContent(TabContentFactory contentFactory) {
            mContentStrategy = new FactoryContentStrategy(mTag, contentFactory);
            return this;
        }

        /** A whole activity as the content, through the LocalActivityManager given to setup. */
        public TabSpec setContent(Intent intent) {
            if (mLocalActivityManager == null) {
                throw new IllegalStateException("Did you forget to call 'public void setup(LocalActivityManager activityGroup)'?");
            }
            mContentStrategy = new IntentContentStrategy(mTag, intent);
            return this;
        }

        public String getTag() { return mTag; }
    }

    private android.app.LocalActivityManager mLocalActivityManager;

    /** setup(), plus the LocalActivityManager that runs tabs whose content is an activity. */
    public void setup(android.app.LocalActivityManager activityGroup) {
        setup();
        mLocalActivityManager = activityGroup;
    }

    private final class IntentContentStrategy implements ContentStrategy {
        private final String mTag;
        private final Intent mIntent;
        private View mLaunchedView;

        IntentContentStrategy(String tag, Intent intent) {
            mTag = tag;
            mIntent = intent;
        }

        @Override
        public View getContentView() {
            android.view.Window w = mLocalActivityManager.startActivity(mTag, mIntent);
            View wd = w != null ? w.getDecorView() : null;
            if (mLaunchedView != wd && mLaunchedView != null && mLaunchedView.getParent() != null) {
                mTabContent.removeView(mLaunchedView);
            }
            mLaunchedView = wd;
            if (mLaunchedView != null) {
                mLaunchedView.setVisibility(View.VISIBLE);
                mLaunchedView.setFocusableInTouchMode(true);
            }
            return mLaunchedView;
        }

        @Override
        public void tabClosed() {
            if (mLaunchedView != null) mLaunchedView.setVisibility(View.GONE);
        }
    }

    private final class ViewIdContentStrategy implements ContentStrategy {
        private final View mView;

        ViewIdContentStrategy(int viewId) {
            mView = mTabContent.findViewById(viewId);
            if (mView == null) {
                throw new RuntimeException("Could not create tab content because could not find view with id " + viewId);
            }
            mView.setVisibility(View.GONE);
        }

        @Override
        public View getContentView() {
            mView.setVisibility(View.VISIBLE);
            return mView;
        }

        @Override
        public void tabClosed() {
            mView.setVisibility(View.GONE);
        }
    }

    private final class FactoryContentStrategy implements ContentStrategy {
        private final String mTag;
        private final TabContentFactory mFactory;
        private View mContent;

        FactoryContentStrategy(String tag, TabContentFactory factory) {
            mTag = tag;
            mFactory = factory;
        }

        @Override
        public View getContentView() {
            if (mContent == null) mContent = mFactory.createTabContent(mTag);
            mContent.setVisibility(View.VISIBLE);
            return mContent;
        }

        @Override
        public void tabClosed() {
            mContent.setVisibility(View.GONE);
        }
    }

    /**
     * The indicator for a label (and icon) tab, after Material's: the label in
     * caps, centred, and an accent bar along the bottom while selected.
     */
    private static final class TabIndicatorView extends TextView {
        private static final int[] THEME_ATTRS = sorted(Attrs.colorAccent, Attrs.textColorPrimary,
                Attrs.textColorSecondary, Attrs.selectableItemBackground);
        private final Paint mBarPaint = new Paint();
        private final int mSelectedColor;
        private final int mUnselectedColor;
        private final int mBarHeight;

        TabIndicatorView(Context context, CharSequence label, Drawable icon) {
            super(context);
            TypedArray t = context.getTheme().obtainStyledAttributes(THEME_ATTRS);
            int accent = t.getColorAttr(Attrs.colorAccent, 0xFF009688);
            mSelectedColor = t.getColorAttr(Attrs.textColorPrimary, 0xDE000000);
            mUnselectedColor = t.getColorAttr(Attrs.textColorSecondary, 0x8A000000);
            Drawable background = t.getDrawableAttr(Attrs.selectableItemBackground);
            t.recycle();
            float density = context.getResources().getDisplayMetrics().density;
            mBarHeight = Math.max(1, Math.round(2 * density));
            mBarPaint.setColor(accent);
            setBackground(background);
            setText(label);
            setAllCaps(true);
            setSingleLine(true);
            setEllipsize(android.text.TextUtils.TruncateAt.END);
            setGravity(Gravity.CENTER);
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            setMinimumHeight(Math.round(48 * density));
            int pad = Math.round(12 * density);
            setPadding(pad, 0, pad, 0);
            if (icon != null) {
                setCompoundDrawablesWithIntrinsicBounds(null, icon, null, null);
            }
            setTextColor(mUnselectedColor);
        }

        @Override
        public void setSelected(boolean selected) {
            super.setSelected(selected);
            setTextColor(selected ? mSelectedColor : mUnselectedColor);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (isSelected()) canvas.drawRect(0, getHeight() - mBarHeight, getWidth(), getHeight(), mBarPaint);
        }
    }
}
