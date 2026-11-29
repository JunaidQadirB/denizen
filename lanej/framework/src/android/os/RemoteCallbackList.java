package android.os;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Callbacks registered from other processes; here every callback is in this process. */
public class RemoteCallbackList<E extends IInterface> {
    private final Map<IBinder, E> mCallbacks = new LinkedHashMap<>();
    private final Map<IBinder, Object> mCookies = new LinkedHashMap<>();
    private List<E> mBroadcast;
    private List<Object> mBroadcastCookies;
    private boolean mKilled;

    public RemoteCallbackList() {}

    public boolean register(E callback) { return register(callback, null); }

    public boolean register(E callback, Object cookie) {
        synchronized (mCallbacks) {
            if (mKilled) return false;
            IBinder binder = callback.asBinder();
            mCallbacks.put(binder, callback);
            mCookies.put(binder, cookie);
            return true;
        }
    }

    public boolean unregister(E callback) {
        synchronized (mCallbacks) {
            mCookies.remove(callback.asBinder());
            return mCallbacks.remove(callback.asBinder()) != null;
        }
    }

    public void kill() {
        synchronized (mCallbacks) {
            mCallbacks.clear();
            mCookies.clear();
            mKilled = true;
        }
    }

    public void onCallbackDied(E callback) {}
    public void onCallbackDied(E callback, Object cookie) { onCallbackDied(callback); }

    /** Starts a broadcast: getBroadcastItem(0..n-1), then finishBroadcast(). */
    public int beginBroadcast() {
        synchronized (mCallbacks) {
            if (mBroadcast != null) throw new IllegalStateException("beginBroadcast() called while already in a broadcast");
            mBroadcast = new ArrayList<>(mCallbacks.values());
            mBroadcastCookies = new ArrayList<>(mCookies.values());
            return mBroadcast.size();
        }
    }

    public E getBroadcastItem(int index) { return mBroadcast.get(index); }
    public Object getBroadcastCookie(int index) { return mBroadcastCookies.get(index); }

    public void finishBroadcast() {
        synchronized (mCallbacks) {
            if (mBroadcast == null) throw new IllegalStateException("finishBroadcast() called outside of a broadcast");
            mBroadcast = null;
            mBroadcastCookies = null;
        }
    }

    public int getRegisteredCallbackCount() {
        synchronized (mCallbacks) {
            return mKilled ? 0 : mCallbacks.size();
        }
    }

    public E getRegisteredCallbackItem(int index) {
        synchronized (mCallbacks) {
            return new ArrayList<>(mCallbacks.values()).get(index);
        }
    }
}
