package android.app;

import android.content.ComponentName;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;

/**
 * What an activity's search looks like. Android reads it from the activity's
 * android.app.searchable meta-data; here it carries the searching activity, which is
 * what a SearchView needs to send ACTION_SEARCH there, and Android's defaults for the
 * rest (no hint, no suggestions, no voice search).
 */
public final class SearchableInfo implements Parcelable {
    private final ComponentName mSearchActivity;

    SearchableInfo(ComponentName searchActivity) {
        mSearchActivity = searchActivity;
    }

    public ComponentName getSearchActivity() { return mSearchActivity; }
    public int getHintId() { return 0; }
    public int getSettingsDescriptionId() { return 0; }
    public String getSuggestAuthority() { return null; }
    public String getSuggestPackage() { return mSearchActivity == null ? null : mSearchActivity.getPackageName(); }
    public String getSuggestPath() { return null; }
    public String getSuggestSelection() { return null; }
    public String getSuggestIntentAction() { return null; }
    public String getSuggestIntentData() { return null; }
    public int getSuggestThreshold() { return 0; }
    public boolean getVoiceSearchEnabled() { return false; }
    public boolean getVoiceSearchLaunchWebSearch() { return false; }
    public boolean getVoiceSearchLaunchRecognizer() { return false; }
    public boolean queryAfterZeroResults() { return false; }
    public boolean shouldRewriteQueryFromData() { return false; }
    public boolean shouldRewriteQueryFromText() { return false; }
    public boolean shouldIncludeInGlobalSearch() { return false; }
    public boolean isDefaultSearchable() { return false; }
    public boolean autoUrlDetect() { return false; }
    public int getInputType() { return InputType.TYPE_CLASS_TEXT; }
    public int getImeOptions() { return EditorInfo.IME_ACTION_GO; }

    @Override public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(mSearchActivity == null ? null : mSearchActivity.getPackageName());
        dest.writeString(mSearchActivity == null ? null : mSearchActivity.getClassName());
    }

    public static final Parcelable.Creator<SearchableInfo> CREATOR = new Parcelable.Creator<SearchableInfo>() {
        @Override
        public SearchableInfo createFromParcel(Parcel in) {
            String pkg = in.readString();
            String cls = in.readString();
            return new SearchableInfo(pkg == null ? null : new ComponentName(pkg, cls));
        }

        @Override
        public SearchableInfo[] newArray(int size) {
            return new SearchableInfo[size];
        }
    };
}
