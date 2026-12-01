package android.app;

import android.os.Bundle;
import android.view.View;
import android.widget.TabHost;
import android.widget.TabWidget;

/**
 * An activity whose content is a TabHost (android:id/tabhost); tabs may hold views or whole
 * activities (TabSpec.setContent(Intent), through the LocalActivityManager).
 */
@Deprecated
public class TabActivity extends ActivityGroup {
    private static final int ID_TABHOST = 0x01020012;  // android.R.id.tabhost
    private TabHost mTabHost;
    private String mDefaultTab;
    private int mDefaultTabIndex = -1;

    public TabActivity() {}

    public void setDefaultTab(String tag) {
        mDefaultTab = tag;
        mDefaultTabIndex = -1;
    }

    public void setDefaultTab(int index) {
        mDefaultTab = null;
        mDefaultTabIndex = index;
    }

    @Override
    public void onContentChanged() {
        super.onContentChanged();
        mTabHost = findViewById(ID_TABHOST);
        if (mTabHost == null) {
            throw new RuntimeException("Your content must have a TabHost whose id attribute is 'android.R.id.tabhost'");
        }
        mTabHost.setup(getLocalActivityManager());
    }

    @Override
    protected void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        ensureTabHost();
        if (mTabHost.getCurrentTab() == -1) mTabHost.setCurrentTab(0);
    }

    @Override
    protected void onStart() {
        super.onStart();
        ensureTabHost();
        if (mDefaultTab != null) mTabHost.setCurrentTabByTag(mDefaultTab);
        else if (mDefaultTabIndex >= 0) mTabHost.setCurrentTab(mDefaultTabIndex);
    }

    /** No setContentView: the default layout, a TabHost holding a TabWidget and a tab content frame. */
    private void ensureTabHost() {
        if (mTabHost != null) return;
        TabHost host = new TabHost(this);
        host.setId(ID_TABHOST);
        android.widget.LinearLayout column = new android.widget.LinearLayout(this);
        column.setOrientation(android.widget.LinearLayout.VERTICAL);
        TabWidget tabs = new TabWidget(this);
        tabs.setId(0x01020013);  // android.R.id.tabs
        android.widget.FrameLayout content = new android.widget.FrameLayout(this);
        content.setId(0x01020011);  // android.R.id.tabcontent
        column.addView(tabs, new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(content, new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        host.addView(column, new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(host);
    }

    public TabHost getTabHost() {
        ensureTabHost();
        return mTabHost;
    }

    public TabWidget getTabWidget() { return getTabHost().getTabWidget(); }

    @Override
    protected void onChildTitleChanged(Activity childActivity, CharSequence title) {
        if (getLocalActivityManager().getCurrentActivity() == childActivity) setTitle(title);
    }
}
