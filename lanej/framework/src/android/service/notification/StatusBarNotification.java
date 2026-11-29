package android.service.notification;

import android.app.Notification;
import android.os.UserHandle;

/** A posted notification, as NotificationManager.getActiveNotifications reports it. */
public class StatusBarNotification {
    private final String mPkg;
    private final int mId;
    private final String mTag;
    private final Notification mNotification;
    private final long mPostTime;

    public StatusBarNotification(String pkg, int id, String tag, Notification notification, long postTime) {
        mPkg = pkg;
        mId = id;
        mTag = tag;
        mNotification = notification;
        mPostTime = postTime;
    }

    public String getPackageName() { return mPkg; }
    public String getOpPkg() { return mPkg; }
    public int getId() { return mId; }
    public String getTag() { return mTag; }
    public Notification getNotification() { return mNotification; }
    public long getPostTime() { return mPostTime; }
    public String getKey() { return "0|" + mPkg + "|" + mId + "|" + mTag + "|0"; }
    public String getGroupKey() { return getKey(); }
    public boolean isOngoing() { return (mNotification.flags & Notification.FLAG_ONGOING_EVENT) != 0; }
    public boolean isClearable() { return (mNotification.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_NO_CLEAR)) == 0; }
    public UserHandle getUser() { return android.os.Process.myUserHandle(); }
}
