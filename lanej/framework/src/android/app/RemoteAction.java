package android.app;

/** An action with an icon, a title and an intent (picture-in-picture controls, text classifier). */
public final class RemoteAction implements android.os.Parcelable {
    private final android.graphics.drawable.Icon mIcon;
    private final CharSequence mTitle;
    private final CharSequence mContentDescription;
    private final PendingIntent mActionIntent;
    private boolean mEnabled = true;
    private boolean mShouldShowIcon = true;

    public RemoteAction(android.graphics.drawable.Icon icon, CharSequence title, CharSequence contentDescription,
            PendingIntent intent) {
        mIcon = icon;
        mTitle = title;
        mContentDescription = contentDescription;
        mActionIntent = intent;
    }

    public void setEnabled(boolean enabled) { mEnabled = enabled; }
    public boolean isEnabled() { return mEnabled; }
    public void setShouldShowIcon(boolean show) { mShouldShowIcon = show; }
    public boolean shouldShowIcon() { return mShouldShowIcon; }
    public android.graphics.drawable.Icon getIcon() { return mIcon; }
    public CharSequence getTitle() { return mTitle; }
    public CharSequence getContentDescription() { return mContentDescription; }
    public PendingIntent getActionIntent() { return mActionIntent; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel out, int flags) {}
}
