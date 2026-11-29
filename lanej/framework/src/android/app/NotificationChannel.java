package android.app;

/** A category of notifications. */
public final class NotificationChannel {
    private final String mId;
    private CharSequence mName;
    private int mImportance;
    private String mDescription;

    public NotificationChannel(String id, CharSequence name, int importance) {
        mId = id;
        mName = name;
        mImportance = importance;
    }

    public String getId() { return mId; }
    public CharSequence getName() { return mName; }
    public void setName(CharSequence name) { mName = name; }
    public int getImportance() { return mImportance; }
    public void setImportance(int importance) { mImportance = importance; }
    public String getDescription() { return mDescription; }
    public void setDescription(String description) { mDescription = description; }
    public void setShowBadge(boolean showBadge) {}
    public void enableLights(boolean lights) {}
    public void enableVibration(boolean vibration) {}
    public void setSound(android.net.Uri sound, Object audioAttributes) {}
}
