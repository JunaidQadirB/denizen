package android.database;

import android.os.Handler;

/** Told when observed content changes. */
public abstract class ContentObserver {
    private final Handler mHandler;

    public ContentObserver(Handler handler) {
        mHandler = handler;
    }

    public boolean deliverSelfNotifications() { return false; }
    public void onChange(boolean selfChange) {}
    public void onChange(boolean selfChange, android.net.Uri uri) { onChange(selfChange); }

    public final void dispatchChange(boolean selfChange, android.net.Uri uri) {
        if (mHandler == null) onChange(selfChange, uri);
        else mHandler.post(() -> onChange(selfChange, uri));
    }
}
