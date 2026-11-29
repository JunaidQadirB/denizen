package android.app;

import java.util.ArrayList;
import java.util.List;

/** A named set of notification channels. */
public final class NotificationChannelGroup {
    private final String mId;
    private CharSequence mName;
    private String mDescription;
    private boolean mBlocked;
    final List<NotificationChannel> mChannels = new ArrayList<>();

    public NotificationChannelGroup(String id, CharSequence name) {
        mId = id;
        mName = name;
    }

    public String getId() { return mId; }
    public CharSequence getName() { return mName; }
    public String getDescription() { return mDescription; }
    public void setDescription(String description) { mDescription = description; }
    public boolean isBlocked() { return mBlocked; }
    public void setBlocked(boolean blocked) { mBlocked = blocked; }
    public List<NotificationChannel> getChannels() { return new ArrayList<>(mChannels); }
}
