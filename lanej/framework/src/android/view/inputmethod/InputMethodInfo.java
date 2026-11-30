package android.view.inputmethod;

/** An installed input method (none are listed here). */
public final class InputMethodInfo implements android.os.Parcelable {
    private final String mId;
    private final String mPackage;

    public InputMethodInfo(String packageName, String className, CharSequence label, String settingsActivity) {
        mPackage = packageName;
        mId = packageName + "/" + className;
    }

    public String getId() { return mId; }
    public String getPackageName() { return mPackage; }
    public String getServiceName() { return mId.substring(mId.indexOf('/') + 1); }
    public CharSequence loadLabel(android.content.pm.PackageManager pm) { return getServiceName(); }
    public String getSettingsActivity() { return null; }
    public int getSubtypeCount() { return 0; }
    public InputMethodSubtype getSubtypeAt(int index) { throw new IndexOutOfBoundsException(); }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) {}
}
