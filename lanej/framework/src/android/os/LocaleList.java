package android.os;

import java.util.Arrays;
import java.util.Locale;

/** An ordered list of locales, most preferred first. */
public final class LocaleList implements Parcelable {
    private static final LocaleList EMPTY = new LocaleList();

    public static final Parcelable.Creator<LocaleList> CREATOR = new Parcelable.Creator<LocaleList>() {
        @Override public LocaleList createFromParcel(Parcel in) { return forLanguageTags(in.readString()); }
        @Override public LocaleList[] newArray(int size) { return new LocaleList[size]; }
    };

    private final Locale[] mList;

    public LocaleList(Locale... list) {
        mList = list.clone();
    }

    public static LocaleList getEmptyLocaleList() { return EMPTY; }
    public static LocaleList getDefault() { return new LocaleList(Locale.getDefault()); }
    public static LocaleList getAdjustedDefault() { return getDefault(); }
    public static void setDefault(LocaleList locales) {
        if (!locales.isEmpty()) Locale.setDefault(locales.get(0));
    }

    public static LocaleList forLanguageTags(String list) {
        if (list == null || list.isEmpty()) return EMPTY;
        String[] tags = list.split(",");
        Locale[] l = new Locale[tags.length];
        for (int i = 0; i < tags.length; i++) l[i] = Locale.forLanguageTag(tags[i]);
        return new LocaleList(l);
    }

    public Locale get(int index) { return index >= 0 && index < mList.length ? mList[index] : null; }
    public boolean isEmpty() { return mList.length == 0; }
    public int size() { return mList.length; }

    public int indexOf(Locale locale) {
        for (int i = 0; i < mList.length; i++) if (mList[i].equals(locale)) return i;
        return -1;
    }

    public String toLanguageTags() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mList.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(mList[i].toLanguageTag());
        }
        return sb.toString();
    }

    public Locale getFirstMatch(String[] supportedLocales) { return isEmpty() ? null : mList[0]; }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) { dest.writeString(toLanguageTags()); }
    @Override public boolean equals(Object o) { return o instanceof LocaleList && Arrays.equals(mList, ((LocaleList) o).mList); }
    @Override public int hashCode() { return Arrays.hashCode(mList); }
    @Override public String toString() { return Arrays.toString(mList); }
}
