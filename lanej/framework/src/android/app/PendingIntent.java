package android.app;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** An Intent to send later on the app's behalf (sent within this process). */
public final class PendingIntent {
    public static final int FLAG_ONE_SHOT = 1 << 30;
    public static final int FLAG_NO_CREATE = 1 << 29;
    public static final int FLAG_CANCEL_CURRENT = 1 << 28;
    public static final int FLAG_UPDATE_CURRENT = 1 << 27;
    public static final int FLAG_IMMUTABLE = 1 << 26;
    public static final int FLAG_MUTABLE = 1 << 25;

    /** Sending failed. */
    public static class CanceledException extends android.util.AndroidException {
        public CanceledException() {
            super();
        }

        public CanceledException(String name) {
            super(name);
        }
    }

    private final Context mContext;
    private final Intent mIntent;
    private final int mKind;  // 0 activity, 1 broadcast, 2 service
    private final int mRequestCode;

    private PendingIntent(Context context, Intent intent, int kind, int requestCode) {
        mRequestCode = requestCode;
        mContext = context;
        mIntent = new Intent(intent);
        mKind = kind;
    }

    public static PendingIntent getActivity(Context context, int requestCode, Intent intent, int flags) {
        return new PendingIntent(context, intent, 0, requestCode);
    }

    public static PendingIntent getActivity(Context context, int requestCode, Intent intent, int flags, Bundle options) {
        return getActivity(context, requestCode, intent, flags);
    }

    public static PendingIntent getBroadcast(Context context, int requestCode, Intent intent, int flags) {
        return new PendingIntent(context, intent, 1, requestCode);
    }

    public static PendingIntent getService(Context context, int requestCode, Intent intent, int flags) {
        return new PendingIntent(context, intent, 2, requestCode);
    }

    public static PendingIntent getForegroundService(Context context, int requestCode, Intent intent, int flags) {
        return getService(context, requestCode, intent, flags);
    }

    public void send() throws CanceledException {
        switch (mKind) {
            case 0: mContext.startActivity(mIntent); break;
            case 1: mContext.sendBroadcast(mIntent); break;
            default: mContext.startService(mIntent); break;
        }
    }

    public void cancel() {}
    public String getCreatorPackage() { return mContext.getPackageName(); }

    /** As on Android: the same kind, request code and intent (by filterEquals) is the same PendingIntent. */
    @Override
    public boolean equals(Object o) {
        if (!(o instanceof PendingIntent)) return false;
        PendingIntent p = (PendingIntent) o;
        return p.mKind == mKind && p.mRequestCode == mRequestCode && p.mIntent.filterEquals(mIntent);
    }

    @Override
    public int hashCode() {
        return (mKind * 31 + mRequestCode) * 31 + mIntent.filterHashCode();
    }
}
