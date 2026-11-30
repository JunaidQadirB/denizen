package android.preference;

import android.app.Fragment;
import android.app.FragmentTransaction;
import android.app.ListActivity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.util.Xml;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * The deprecated settings screen. Two uses, as on a phone (always one pane
 * here):
 * <ul>
 * <li>Legacy: addPreferencesFromResource on the activity itself, bound to its
 * ListView (android.R.id.list), which may come from the app's own layout.
 * <li>Headers: onBuildHeaders fills a list of headers; a header with a
 * fragment shows that PreferenceFragment in place of the list (Back returns
 * to the headers), one with an intent starts it. EXTRA_SHOW_FRAGMENT starts
 * the activity on one fragment.
 * </ul>
 */
@Deprecated
public abstract class PreferenceActivity extends ListActivity implements
        PreferenceManager.OnPreferenceTreeClickListener,
        PreferenceFragment.OnPreferenceStartFragmentCallback {

    public static final String EXTRA_SHOW_FRAGMENT = ":android:show_fragment";
    public static final String EXTRA_SHOW_FRAGMENT_ARGUMENTS = ":android:show_fragment_args";
    public static final String EXTRA_SHOW_FRAGMENT_TITLE = ":android:show_fragment_title";
    public static final String EXTRA_SHOW_FRAGMENT_SHORT_TITLE = ":android:show_fragment_short_title";
    public static final String EXTRA_NO_HEADERS = ":android:no_headers";
    public static final long HEADER_ID_UNDEFINED = -1;

    private static final String HEADERS_TAG = ":android:headers";
    private static final String CUR_HEADER_TAG = ":android:cur_header";
    private static final String PREFERENCES_TAG = ":android:preferences";
    private static final int FIRST_REQUEST_CODE = 100;
    private static final int[] HEADER_ATTRS = View.sorted(Attrs.id, Attrs.title, Attrs.summary,
            Attrs.breadCrumbTitle, Attrs.breadCrumbShortTitle, Attrs.icon, Attrs.fragment);

    private final ArrayList<Header> mHeaders = new ArrayList<>();
    private FrameLayout mListFooter;
    private ViewGroup mPrefsContainer;
    private int mPrefsContainerId;
    private PreferenceManager mPreferenceManager;
    private Bundle mSavedInstanceState;
    private Header mCurHeader;
    private CharSequence mActivityTitle;
    private final Handler mHandler = new Handler();
    private boolean mBindPending;

    private final Runnable mBindPreferences = () -> {
        mBindPending = false;
        bindPreferences();
    };

    /** One entry of the headers list. */
    @Deprecated
    public static final class Header implements Parcelable {
        public long id = HEADER_ID_UNDEFINED;
        public int titleRes;
        public CharSequence title;
        public int summaryRes;
        public CharSequence summary;
        public int breadCrumbTitleRes;
        public CharSequence breadCrumbTitle;
        public int breadCrumbShortTitleRes;
        public CharSequence breadCrumbShortTitle;
        public int iconRes;
        public String fragment;
        public Bundle fragmentArguments;
        public Intent intent;
        public Bundle extras;

        public Header() {}

        public CharSequence getTitle(Resources res) {
            return titleRes != 0 ? res.getText(titleRes) : title;
        }

        public CharSequence getSummary(Resources res) {
            return summaryRes != 0 ? res.getText(summaryRes) : summary;
        }

        public CharSequence getBreadCrumbTitle(Resources res) {
            return breadCrumbTitleRes != 0 ? res.getText(breadCrumbTitleRes) : breadCrumbTitle;
        }

        public CharSequence getBreadCrumbShortTitle(Resources res) {
            return breadCrumbShortTitleRes != 0 ? res.getText(breadCrumbShortTitleRes) : breadCrumbShortTitle;
        }

        @Override
        public int describeContents() {
            return 0;
        }

        @Override
        public void writeToParcel(Parcel dest, int flags) {
            dest.writeLong(id);
            dest.writeInt(titleRes);
            TextUtils.writeToParcel(title, dest, flags);
            dest.writeInt(summaryRes);
            TextUtils.writeToParcel(summary, dest, flags);
            dest.writeInt(breadCrumbTitleRes);
            TextUtils.writeToParcel(breadCrumbTitle, dest, flags);
            dest.writeInt(breadCrumbShortTitleRes);
            TextUtils.writeToParcel(breadCrumbShortTitle, dest, flags);
            dest.writeInt(iconRes);
            dest.writeString(fragment);
            dest.writeBundle(fragmentArguments);
            dest.writeParcelable(intent, flags);
            dest.writeBundle(extras);
        }

        public void readFromParcel(Parcel in) {
            id = in.readLong();
            titleRes = in.readInt();
            title = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
            summaryRes = in.readInt();
            summary = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
            breadCrumbTitleRes = in.readInt();
            breadCrumbTitle = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
            breadCrumbShortTitleRes = in.readInt();
            breadCrumbShortTitle = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
            iconRes = in.readInt();
            fragment = in.readString();
            fragmentArguments = in.readBundle();
            intent = in.readParcelable(Intent.class.getClassLoader());
            extras = in.readBundle();
        }

        Header(Parcel in) {
            readFromParcel(in);
        }

        public static final Creator<Header> CREATOR = new Creator<Header>() {
            @Override
            public Header createFromParcel(Parcel source) {
                return new Header(source);
            }

            @Override
            public Header[] newArray(int size) {
                return new Header[size];
            }
        };
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildContent());
        mActivityTitle = getTitle();
        mPreferenceManager = new PreferenceManager(this, FIRST_REQUEST_CODE);
        mPreferenceManager.setOnPreferenceTreeClickListener(this);

        String initialFragment = getIntent().getStringExtra(EXTRA_SHOW_FRAGMENT);
        Bundle initialArguments = getIntent().getBundleExtra(EXTRA_SHOW_FRAGMENT_ARGUMENTS);
        int initialTitle = getIntent().getIntExtra(EXTRA_SHOW_FRAGMENT_TITLE, 0);
        int initialShortTitle = getIntent().getIntExtra(EXTRA_SHOW_FRAGMENT_SHORT_TITLE, 0);

        if (savedInstanceState != null) {
            ArrayList<Header> headers = savedInstanceState.getParcelableArrayList(HEADERS_TAG);
            if (headers != null) mHeaders.addAll(headers);
        } else if (!onIsHidingHeaders()) {
            onBuildHeaders(mHeaders);
        }

        if (initialFragment != null) {
            switchToHeaderInner(initialFragment, initialArguments);
            if (initialTitle != 0) {
                showBreadCrumbs(getText(initialTitle), initialShortTitle != 0 ? getText(initialShortTitle) : null);
            }
        } else if (!mHeaders.isEmpty()) {
            setListAdapter(new HeaderAdapter(this, mHeaders));
        }
    }

    /** preference_list_content: the list over a footer, and a frame that shows a fragment instead. */
    private View buildContent() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        ListView list = PreferenceViews.list(this);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        FrameLayout prefs = new FrameLayout(this);
        int prefsId = getResources().getIdentifier("prefs", "id", "android");
        mPrefsContainerId = prefsId != 0 ? prefsId : View.generateViewId();
        prefs.setId(mPrefsContainerId);
        prefs.setVisibility(View.GONE);
        root.addView(prefs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        mPrefsContainer = prefs;
        mListFooter = new FrameLayout(this);
        mListFooter.setVisibility(View.GONE);
        root.addView(mListFooter, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (mPreferenceManager != null) mPreferenceManager.dispatchActivityStop();
    }

    @Override
    protected void onDestroy() {
        mHandler.removeCallbacks(mBindPreferences);
        super.onDestroy();
        if (mPreferenceManager != null) mPreferenceManager.dispatchActivityDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (!mHeaders.isEmpty()) {
            outState.putParcelableArrayList(HEADERS_TAG, mHeaders);
            if (mCurHeader != null) {
                int index = mHeaders.indexOf(mCurHeader);
                if (index >= 0) outState.putInt(CUR_HEADER_TAG, index);
            }
        }
        if (mPreferenceManager != null) {
            PreferenceScreen screen = getPreferenceScreen();
            if (screen != null) {
                Bundle container = new Bundle();
                screen.saveHierarchyState(container);
                outState.putBundle(PREFERENCES_TAG, container);
            }
        }
    }

    @Override
    protected void onRestoreInstanceState(Bundle state) {
        if (mPreferenceManager != null) {
            Bundle container = state.getBundle(PREFERENCES_TAG);
            if (container != null) {
                PreferenceScreen screen = getPreferenceScreen();
                if (screen != null) {
                    screen.restoreHierarchyState(container);
                    mSavedInstanceState = state;
                    return;
                }
            }
        }
        // Only call this if we didn't save the instance state for later.
        super.onRestoreInstanceState(state);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (mPreferenceManager != null) mPreferenceManager.dispatchActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        if (mPreferenceManager != null) mPreferenceManager.dispatchNewIntent(intent);
    }

    @Override
    public void onContentChanged() {
        super.onContentChanged();
        if (mPreferenceManager != null) postBindPreferences();
    }

    /** From a fragment shown for a header, Back returns to the headers. */
    @Override
    public void onBackPressed() {
        if (mCurHeader != null && getIntent().getStringExtra(EXTRA_SHOW_FRAGMENT) == null) {
            Fragment shown = getFragmentManager().findFragmentById(mPrefsContainerId);
            if (shown != null) {
                FragmentTransaction t = getFragmentManager().beginTransaction();
                t.remove(shown);
                t.commitAllowingStateLoss();
            }
            mCurHeader = null;
            mPrefsContainer.setVisibility(View.GONE);
            getListView().setVisibility(View.VISIBLE);
            if (mActivityTitle != null) showBreadCrumbs(mActivityTitle, null);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onListItemClick(ListView l, View v, int position, long id) {
        super.onListItemClick(l, v, position, id);
        ListAdapter adapter = l.getAdapter();
        if (adapter instanceof HeaderAdapter) {
            onHeaderClick((Header) adapter.getItem(position), position);
        }
    }

    // ---------------------------------------------------------------- headers

    public boolean hasHeaders() {
        return getListView().getVisibility() == View.VISIBLE && !mHeaders.isEmpty();
    }

    /** @hide */
    public List<Header> getHeaders() {
        return mHeaders;
    }

    /** One pane, always: a Mac window here is phone-sized. */
    public boolean isMultiPane() {
        return false;
    }

    public boolean onIsMultiPane() {
        return false;
    }

    public boolean onIsHidingHeaders() {
        return getIntent().getBooleanExtra(EXTRA_NO_HEADERS, false);
    }

    public Header onGetInitialHeader() {
        for (Header h : mHeaders) {
            if (h.fragment != null) return h;
        }
        throw new IllegalStateException("Must have at least one header with a fragment");
    }

    public Header onGetNewHeader() {
        return null;
    }

    public void onBuildHeaders(List<Header> target) {}

    public void invalidateHeaders() {
        mHandler.post(() -> {
            mHeaders.clear();
            onBuildHeaders(mHeaders);
            ListAdapter adapter = getListAdapter();
            if (adapter instanceof BaseAdapter) {
                ((BaseAdapter) adapter).notifyDataSetChanged();
            } else if (!mHeaders.isEmpty() && mCurHeader == null && mPrefsContainer.getVisibility() != View.VISIBLE) {
                setListAdapter(new HeaderAdapter(this, mHeaders));
            }
        });
    }

    /** Reads &lt;preference-headers&gt; of &lt;header&gt; elements (each with optional &lt;extra&gt; and &lt;intent&gt;). */
    public void loadHeadersFromResource(int resid, List<Header> target) {
        XmlResourceParser parser = null;
        try {
            parser = getResources().getXml(resid);
            AttributeSet attrs = Xml.asAttributeSet(parser);
            int type;
            while ((type = parser.next()) != XmlPullParser.END_DOCUMENT && type != XmlPullParser.START_TAG) {
                // Find the root element.
            }
            if (!"preference-headers".equals(parser.getName())) {
                throw new RuntimeException("XML document must start with <preference-headers> tag; found "
                        + parser.getName() + " at " + parser.getPositionDescription());
            }
            int outerDepth = parser.getDepth();
            while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                    && (type != XmlPullParser.END_TAG || parser.getDepth() > outerDepth)) {
                if (type != XmlPullParser.START_TAG) continue;
                if ("header".equals(parser.getName())) {
                    target.add(readHeader(parser, attrs));
                } else {
                    PreferenceXml.skipCurrentTag(parser);
                }
            }
        } catch (XmlPullParserException | IOException e) {
            throw new RuntimeException("Error parsing headers", e);
        } finally {
            if (parser != null) parser.close();
        }
    }

    private Header readHeader(XmlResourceParser parser, AttributeSet attrs)
            throws XmlPullParserException, IOException {
        Header header = new Header();
        TypedArray a = obtainStyledAttributes(attrs, HEADER_ATTRS);
        header.id = a.getResourceIdAttr(Attrs.id, (int) HEADER_ID_UNDEFINED);
        TypedValue tv = a.peekValue(a.indexOfAttr(Attrs.title));
        if (tv != null && tv.type == TypedValue.TYPE_STRING) {
            if (tv.resourceId != 0) header.titleRes = tv.resourceId;
            else header.title = tv.string;
        }
        tv = a.peekValue(a.indexOfAttr(Attrs.summary));
        if (tv != null && tv.type == TypedValue.TYPE_STRING) {
            if (tv.resourceId != 0) header.summaryRes = tv.resourceId;
            else header.summary = tv.string;
        }
        tv = a.peekValue(a.indexOfAttr(Attrs.breadCrumbTitle));
        if (tv != null && tv.type == TypedValue.TYPE_STRING) {
            if (tv.resourceId != 0) header.breadCrumbTitleRes = tv.resourceId;
            else header.breadCrumbTitle = tv.string;
        }
        tv = a.peekValue(a.indexOfAttr(Attrs.breadCrumbShortTitle));
        if (tv != null && tv.type == TypedValue.TYPE_STRING) {
            if (tv.resourceId != 0) header.breadCrumbShortTitleRes = tv.resourceId;
            else header.breadCrumbShortTitle = tv.string;
        }
        header.iconRes = a.getResourceIdAttr(Attrs.icon, 0);
        header.fragment = a.getStringAttr(Attrs.fragment);
        a.recycle();

        Bundle curBundle = null;
        int innerDepth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > innerDepth)) {
            if (type != XmlPullParser.START_TAG) continue;
            String innerName = parser.getName();
            if ("extra".equals(innerName)) {
                if (curBundle == null) curBundle = new Bundle();
                PreferenceXml.parseExtra(this, attrs, curBundle);
                PreferenceXml.skipCurrentTag(parser);
            } else if ("intent".equals(innerName)) {
                header.intent = PreferenceXml.parseIntent(this, parser, attrs);
            } else {
                PreferenceXml.skipCurrentTag(parser);
            }
        }
        if (curBundle != null) header.fragmentArguments = curBundle;
        return header;
    }

    /** Fragments that may be shown here; apps targeting API 19+ must say which. */
    protected boolean isValidFragment(String fragmentName) {
        if (getApplicationInfo().targetSdkVersion >= Build.VERSION_CODES.KITKAT) {
            throw new RuntimeException("Subclasses of PreferenceActivity must override isValidFragment(String)"
                    + " to verify that the Fragment class is valid! " + getClass().getName()
                    + " has not checked if fragment " + fragmentName + " is valid.");
        }
        return true;
    }

    public void setListFooter(View view) {
        mListFooter.removeAllViews();
        mListFooter.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        mListFooter.setVisibility(View.VISIBLE);
    }

    public void onHeaderClick(Header header, int position) {
        if (header.fragment != null) {
            switchToHeader(header);
        } else if (header.intent != null) {
            startActivity(header.intent);
        }
    }

    public Intent onBuildStartFragmentIntent(String fragmentName, Bundle args, int titleRes, int shortTitleRes) {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.setClass(this, getClass());
        intent.putExtra(EXTRA_SHOW_FRAGMENT, fragmentName);
        intent.putExtra(EXTRA_SHOW_FRAGMENT_ARGUMENTS, args);
        intent.putExtra(EXTRA_SHOW_FRAGMENT_TITLE, titleRes);
        intent.putExtra(EXTRA_SHOW_FRAGMENT_SHORT_TITLE, shortTitleRes);
        intent.putExtra(EXTRA_NO_HEADERS, true);
        return intent;
    }

    public void startWithFragment(String fragmentName, Bundle args, Fragment resultTo, int resultRequestCode) {
        startWithFragment(fragmentName, args, resultTo, resultRequestCode, 0, 0);
    }

    public void startWithFragment(String fragmentName, Bundle args, Fragment resultTo, int resultRequestCode,
            int titleRes, int shortTitleRes) {
        Intent intent = onBuildStartFragmentIntent(fragmentName, args, titleRes, shortTitleRes);
        if (resultTo == null) {
            startActivity(intent);
        } else {
            resultTo.startActivityForResult(intent, resultRequestCode);
        }
    }

    /** The title bar shows the bread crumb title. */
    public void showBreadCrumbs(CharSequence title, CharSequence shortTitle) {
        if (title != null) setTitle(title);
    }

    public void setParentTitle(CharSequence title, CharSequence shortTitle, View.OnClickListener listener) {}

    public void switchToHeader(String fragmentName, Bundle args) {
        Header selected = null;
        for (Header h : mHeaders) {
            if (fragmentName.equals(h.fragment)) {
                selected = h;
                break;
            }
        }
        mCurHeader = selected;
        switchToHeaderInner(fragmentName, args);
    }

    public void switchToHeader(Header header) {
        if (header.fragment == null) {
            throw new IllegalStateException("can't switch to header that has no fragment");
        }
        mCurHeader = header;
        switchToHeaderInner(header.fragment, header.fragmentArguments);
        CharSequence title = header.getBreadCrumbTitle(getResources());
        if (title == null) title = header.getTitle(getResources());
        if (title != null) showBreadCrumbs(title, header.getBreadCrumbShortTitle(getResources()));
    }

    private void switchToHeaderInner(String fragmentName, Bundle args) {
        if (!isValidFragment(fragmentName)) {
            throw new IllegalArgumentException("Invalid fragment for this activity: " + fragmentName);
        }
        Fragment f = Fragment.instantiate(this, fragmentName, args);
        showPrefsContainer();
        FragmentTransaction transaction = getFragmentManager().beginTransaction();
        transaction.replace(mPrefsContainerId, f);
        transaction.commitAllowingStateLoss();
    }

    private void showPrefsContainer() {
        getListView().setVisibility(View.GONE);
        mPrefsContainer.setVisibility(View.VISIBLE);
    }

    public void startPreferenceFragment(Fragment fragment, boolean push) {
        showPrefsContainer();
        FragmentTransaction transaction = getFragmentManager().beginTransaction();
        transaction.replace(mPrefsContainerId, fragment);
        if (push) transaction.addToBackStack(":android:prefs");
        transaction.commitAllowingStateLoss();
    }

    /** One pane: a new activity shows the fragment. */
    public void startPreferencePanel(String fragmentClass, Bundle args, int titleRes, CharSequence titleText,
            Fragment resultTo, int resultRequestCode) {
        startWithFragment(fragmentClass, args, resultTo, resultRequestCode, titleRes, 0);
    }

    public void finishPreferencePanel(Fragment caller, int resultCode, Intent resultData) {
        setResult(resultCode, resultData);
        finish();
    }

    @Override
    public boolean onPreferenceStartFragment(PreferenceFragment caller, Preference pref) {
        startPreferencePanel(pref.getFragment(), pref.getExtras(), pref.getTitleRes(), pref.getTitle(), null, 0);
        return true;
    }

    // ---------------------------------------------------------------- preferences on the activity (legacy)

    private void postBindPreferences() {
        if (mBindPending) return;
        mBindPending = true;
        mHandler.post(mBindPreferences);
    }

    private void bindPreferences() {
        PreferenceScreen preferenceScreen = getPreferenceScreen();
        if (preferenceScreen != null) {
            preferenceScreen.bind(getListView());
            if (mSavedInstanceState != null) {
                super.onRestoreInstanceState(mSavedInstanceState);
                mSavedInstanceState = null;
            }
        }
    }

    @Deprecated
    public PreferenceManager getPreferenceManager() {
        return mPreferenceManager;
    }

    private void requirePreferenceManager() {
        if (mPreferenceManager == null) {
            throw new RuntimeException("This should be called after super.onCreate.");
        }
    }

    @Deprecated
    public void setPreferenceScreen(PreferenceScreen preferenceScreen) {
        requirePreferenceManager();
        if (mPreferenceManager.setPreferences(preferenceScreen) && preferenceScreen != null) {
            postBindPreferences();
            CharSequence title = getPreferenceScreen().getTitle();
            // Set the title of the activity
            if (title != null) setTitle(title);
        }
    }

    @Deprecated
    public PreferenceScreen getPreferenceScreen() {
        return mPreferenceManager != null ? mPreferenceManager.getPreferenceScreen() : null;
    }

    @Deprecated
    public void addPreferencesFromIntent(Intent intent) {
        requirePreferenceManager();
        setPreferenceScreen(mPreferenceManager.inflateFromIntent(intent, getPreferenceScreen()));
    }

    @Deprecated
    public void addPreferencesFromResource(int preferencesResId) {
        requirePreferenceManager();
        setPreferenceScreen(mPreferenceManager.inflateFromResource(this, preferencesResId,
                getPreferenceScreen()));
    }

    @Deprecated
    @Override
    public boolean onPreferenceTreeClick(PreferenceScreen preferenceScreen, Preference preference) {
        return false;
    }

    @Deprecated
    public Preference findPreference(CharSequence key) {
        return mPreferenceManager != null ? mPreferenceManager.findPreference(key) : null;
    }

    // ---------------------------------------------------------------- the headers list

    /** Rows of headers: icon, title and summary, as Preference rows. */
    private static final class HeaderAdapter extends BaseAdapter {
        private final Context mContext;
        private final List<Header> mHeaders;

        HeaderAdapter(Context context, List<Header> headers) {
            mContext = context;
            mHeaders = headers;
        }

        @Override
        public int getCount() {
            return mHeaders.size();
        }

        @Override
        public Object getItem(int position) {
            return mHeaders.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView != null ? convertView : PreferenceViews.row(mContext);
            Header header = mHeaders.get(position);
            Resources res = mContext.getResources();
            ImageView icon = row.findViewById(PreferenceViews.ID_ICON);
            View iconFrame = row.findViewById(PreferenceViews.ID_ICON_FRAME);
            if (header.iconRes != 0) {
                icon.setImageResource(header.iconRes);
                iconFrame.setVisibility(View.VISIBLE);
            } else {
                icon.setImageDrawable(null);
                iconFrame.setVisibility(View.GONE);
            }
            TextView title = row.findViewById(PreferenceViews.ID_TITLE);
            title.setText(header.getTitle(res));
            TextView summary = row.findViewById(PreferenceViews.ID_SUMMARY);
            CharSequence summaryText = header.getSummary(res);
            summary.setText(summaryText);
            summary.setVisibility(TextUtils.isEmpty(summaryText) ? View.GONE : View.VISIBLE);
            row.findViewById(PreferenceViews.ID_WIDGET_FRAME).setVisibility(View.GONE);
            return row;
        }
    }
}
