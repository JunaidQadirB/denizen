package android.net;

import android.os.Handler;
import android.os.Looper;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;

/**
 * The connectivity service. Apps see one network, the Mac's, always available: callbacks are
 * told it is available when they register. Changes in the Mac's connection are not reported yet.
 */
public class ConnectivityManager {
    public static final int TYPE_MOBILE = 0;
    public static final int TYPE_WIFI = 1;
    public static final int TYPE_ETHERNET = 9;
    public static final int TYPE_VPN = 17;
    public static final String CONNECTIVITY_ACTION = "android.net.conn.CONNECTIVITY_CHANGE";
    public static final String EXTRA_NO_CONNECTIVITY = "noConnectivity";
    public static final int RESTRICT_BACKGROUND_STATUS_DISABLED = 1;

    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final List<NetworkCallback> mCallbacks = new ArrayList<>();

    /** @hide */
    public ConnectivityManager() {}

    public Network getActiveNetwork() { return Network.DEFAULT; }
    public Network[] getAllNetworks() { return new Network[] {Network.DEFAULT}; }
    public Network getBoundNetworkForProcess() { return null; }
    public boolean bindProcessToNetwork(Network network) { return true; }

    public NetworkCapabilities getNetworkCapabilities(Network network) {
        return Network.DEFAULT.equals(network) ? NetworkCapabilities.forDefaultNetwork() : null;
    }

    public LinkProperties getLinkProperties(Network network) {
        return Network.DEFAULT.equals(network) ? new LinkProperties() : null;
    }

    @Deprecated public NetworkInfo getActiveNetworkInfo() { return new NetworkInfo(); }
    @Deprecated public NetworkInfo getNetworkInfo(Network network) { return Network.DEFAULT.equals(network) ? new NetworkInfo() : null; }
    @Deprecated public NetworkInfo getNetworkInfo(int networkType) { return networkType == TYPE_WIFI ? new NetworkInfo() : null; }
    @Deprecated public NetworkInfo[] getAllNetworkInfo() { return new NetworkInfo[] {new NetworkInfo()}; }
    public boolean isActiveNetworkMetered() { return false; }
    public int getRestrictBackgroundStatus() { return RESTRICT_BACKGROUND_STATUS_DISABLED; }
    public boolean isDefaultNetworkActive() { return true; }

    /** Android answers this only for VPN apps; there is no socket-owner lookup here. */
    public int getConnectionOwnerUid(int protocol, InetSocketAddress local, InetSocketAddress remote) {
        throw new SecurityException("getConnectionOwnerUid is only for the active VPN app");
    }

    public void registerDefaultNetworkCallback(NetworkCallback callback) {
        registerDefaultNetworkCallback(callback, mMain);
    }

    public void registerDefaultNetworkCallback(NetworkCallback callback, Handler handler) {
        register(callback, null, handler);
    }

    public void registerNetworkCallback(NetworkRequest request, NetworkCallback callback) {
        registerNetworkCallback(request, callback, mMain);
    }

    public void registerNetworkCallback(NetworkRequest request, NetworkCallback callback, Handler handler) {
        register(callback, request, handler);
    }

    public void requestNetwork(NetworkRequest request, NetworkCallback callback) {
        register(callback, request, mMain);
    }

    public void requestNetwork(NetworkRequest request, NetworkCallback callback, Handler handler) {
        register(callback, request, handler);
    }

    public void unregisterNetworkCallback(NetworkCallback callback) {
        synchronized (mCallbacks) {
            if (!mCallbacks.remove(callback)) throw new IllegalArgumentException("NetworkCallback was not registered");
        }
    }

    private void register(NetworkCallback callback, NetworkRequest request, Handler handler) {
        if (callback == null) throw new IllegalArgumentException("null NetworkCallback");
        synchronized (mCallbacks) {
            if (mCallbacks.contains(callback)) throw new IllegalArgumentException("NetworkCallback was already registered");
            mCallbacks.add(callback);
        }
        final NetworkCapabilities caps = NetworkCapabilities.forDefaultNetwork();
        if (request != null && !request.canBeSatisfiedBy(caps)) return;  // never available here
        (handler != null ? handler : mMain).post(() -> {
            synchronized (mCallbacks) {
                if (!mCallbacks.contains(callback)) return;
            }
            callback.onAvailable(Network.DEFAULT);
            callback.onCapabilitiesChanged(Network.DEFAULT, caps);
            callback.onLinkPropertiesChanged(Network.DEFAULT, new LinkProperties());
        });
    }

    public static class NetworkCallback {
        public NetworkCallback() {}
        public NetworkCallback(int flags) {}

        public void onAvailable(Network network) {}
        public void onLosing(Network network, int maxMsToLive) {}
        public void onLost(Network network) {}
        public void onUnavailable() {}
        public void onCapabilitiesChanged(Network network, NetworkCapabilities networkCapabilities) {}
        public void onLinkPropertiesChanged(Network network, LinkProperties linkProperties) {}
        public void onBlockedStatusChanged(Network network, boolean blocked) {}
    }
}
