package android.view.inputmethod;

/** A language or mode of an input method. */
public final class InputMethodSubtype implements android.os.Parcelable {
    private InputMethodSubtype() {}
    public String getLocale() { return java.util.Locale.getDefault().toString(); }
    public String getLanguageTag() { return java.util.Locale.getDefault().toLanguageTag(); }
    public String getMode() { return "keyboard"; }
    public String getExtraValue() { return ""; }
    public boolean isAuxiliary() { return false; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) {}
}
