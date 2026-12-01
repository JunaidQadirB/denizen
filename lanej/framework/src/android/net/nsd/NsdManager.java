package android.net.nsd;

import android.os.Handler;
import android.os.Looper;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Network service discovery (DNS-SD / mDNS). It is not wired to the Mac's Bonjour yet, so every
 * request fails the way Android reports a failure: on the main thread, through the listener's
 * failure callback with FAILURE_INTERNAL_ERROR. A listener whose discovery or registration
 * failed may still be passed to stopServiceDiscovery or unregisterService, which then do
 * nothing; a listener never used throws IllegalArgumentException there, as on Android.
 */
public final class NsdManager {
    public static final String ACTION_NSD_STATE_CHANGED = "android.net.nsd.STATE_CHANGED";
    public static final String EXTRA_NSD_STATE = "nsd_state";
    public static final int NSD_STATE_DISABLED = 1;
    public static final int NSD_STATE_ENABLED = 2;
    public static final int PROTOCOL_DNS_SD = 0x0001;
    public static final int FAILURE_INTERNAL_ERROR = 0;
    public static final int FAILURE_ALREADY_ACTIVE = 3;
    public static final int FAILURE_MAX_LIMIT = 4;
    public static final int FAILURE_OPERATION_NOT_RUNNING = 5;
    public static final int FAILURE_BAD_PARAMETERS = 6;

    private final Handler mMain = new Handler(Looper.getMainLooper());
    private final Set<Object> mFailed = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());

    /** @hide */
    public NsdManager() {}

    public void discoverServices(String serviceType, int protocolType, DiscoveryListener listener) {
        checkArgs(serviceType, protocolType, listener);
        failLater(listener, () -> listener.onStartDiscoveryFailed(serviceType, FAILURE_INTERNAL_ERROR));
    }

    public void stopServiceDiscovery(DiscoveryListener listener) {
        forget(listener);
    }

    public void registerService(NsdServiceInfo serviceInfo, int protocolType, RegistrationListener listener) {
        if (serviceInfo == null || listener == null) throw new IllegalArgumentException("serviceInfo and listener are required");
        if (protocolType != PROTOCOL_DNS_SD) throw new IllegalArgumentException("Unsupported protocol");
        failLater(listener, () -> listener.onRegistrationFailed(serviceInfo, FAILURE_INTERNAL_ERROR));
    }

    public void unregisterService(RegistrationListener listener) {
        forget(listener);
    }

    @Deprecated
    public void resolveService(NsdServiceInfo serviceInfo, ResolveListener listener) {
        if (serviceInfo == null || listener == null) throw new IllegalArgumentException("serviceInfo and listener are required");
        mMain.post(() -> listener.onResolveFailed(serviceInfo, FAILURE_INTERNAL_ERROR));
    }

    private static void checkArgs(String serviceType, int protocolType, Object listener) {
        if (listener == null) throw new IllegalArgumentException("listener cannot be null");
        if (serviceType == null || serviceType.isEmpty()) throw new IllegalArgumentException("Service type cannot be empty");
        if (protocolType != PROTOCOL_DNS_SD) throw new IllegalArgumentException("Unsupported protocol");
    }

    private void failLater(Object listener, Runnable failure) {
        synchronized (mFailed) {
            if (mFailed.contains(listener)) throw new IllegalArgumentException("listener already in use");
            mFailed.add(listener);
        }
        mMain.post(failure);
    }

    private void forget(Object listener) {
        if (listener == null) throw new IllegalArgumentException("listener cannot be null");
        synchronized (mFailed) {
            if (!mFailed.remove(listener)) throw new IllegalArgumentException("listener not registered");
        }
    }

    /** Told about a discovery: its start and stop, and services found and lost. */
    public interface DiscoveryListener {
        void onStartDiscoveryFailed(String serviceType, int errorCode);
        void onStopDiscoveryFailed(String serviceType, int errorCode);
        void onDiscoveryStarted(String serviceType);
        void onDiscoveryStopped(String serviceType);
        void onServiceFound(NsdServiceInfo serviceInfo);
        void onServiceLost(NsdServiceInfo serviceInfo);
    }

    /** Told whether a service registration succeeded. */
    public interface RegistrationListener {
        void onRegistrationFailed(NsdServiceInfo serviceInfo, int errorCode);
        void onUnregistrationFailed(NsdServiceInfo serviceInfo, int errorCode);
        void onServiceRegistered(NsdServiceInfo serviceInfo);
        void onServiceUnregistered(NsdServiceInfo serviceInfo);
    }

    /** Told a resolved service's host and port, or the failure. */
    public interface ResolveListener {
        void onResolveFailed(NsdServiceInfo serviceInfo, int errorCode);
        void onServiceResolved(NsdServiceInfo serviceInfo);
        default void onResolutionStopped(NsdServiceInfo serviceInfo) {}
        default void onStopResolutionFailed(NsdServiceInfo serviceInfo, int errorCode) {}
    }
}
