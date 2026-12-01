package android.net.wifi;

import android.net.DhcpInfo;
import java.util.ArrayList;
import java.util.List;

/**
 * The Wi-Fi service. The Mac's connection is the one network ConnectivityManager reports (as
 * Wi-Fi), so Wi-Fi reads as on and connected. What Android hides from apps without location
 * permission is hidden here too: the network's name and BSSID read as unknown, and scans find
 * nothing. Apps cannot turn Wi-Fi on or off or change networks, as on Android 10 and later.
 * Locks are counted, and held, but there is no radio to keep awake.
 */
public class WifiManager {
    public static final int WIFI_STATE_DISABLING = 0;
    public static final int WIFI_STATE_DISABLED = 1;
    public static final int WIFI_STATE_ENABLING = 2;
    public static final int WIFI_STATE_ENABLED = 3;
    public static final int WIFI_STATE_UNKNOWN = 4;

    public static final int WIFI_MODE_FULL = 1;
    public static final int WIFI_MODE_SCAN_ONLY = 2;
    public static final int WIFI_MODE_FULL_HIGH_PERF = 3;
    public static final int WIFI_MODE_FULL_LOW_LATENCY = 4;

    public static final int ERROR_AUTHENTICATING = 1;

    public static final String WIFI_STATE_CHANGED_ACTION = "android.net.wifi.WIFI_STATE_CHANGED";
    public static final String EXTRA_WIFI_STATE = "wifi_state";
    public static final String EXTRA_PREVIOUS_WIFI_STATE = "previous_wifi_state";
    public static final String NETWORK_STATE_CHANGED_ACTION = "android.net.wifi.STATE_CHANGE";
    public static final String EXTRA_NETWORK_INFO = "networkInfo";
    public static final String EXTRA_BSSID = "bssid";
    public static final String EXTRA_WIFI_INFO = "wifiInfo";
    public static final String SUPPLICANT_STATE_CHANGED_ACTION = "android.net.wifi.supplicant.STATE_CHANGE";
    public static final String EXTRA_NEW_STATE = "newState";
    public static final String EXTRA_SUPPLICANT_ERROR = "supplicantError";
    public static final String SUPPLICANT_CONNECTION_CHANGE_ACTION = "android.net.wifi.supplicant.CONNECTION_CHANGE";
    public static final String EXTRA_SUPPLICANT_CONNECTED = "connected";
    public static final String SCAN_RESULTS_AVAILABLE_ACTION = "android.net.wifi.SCAN_RESULTS";
    public static final String EXTRA_RESULTS_UPDATED = "resultsUpdated";
    public static final String RSSI_CHANGED_ACTION = "android.net.wifi.RSSI_CHANGED";
    public static final String EXTRA_NEW_RSSI = "newRssi";
    public static final String NETWORK_IDS_CHANGED_ACTION = "android.net.wifi.NETWORK_IDS_CHANGED";
    public static final String ACTION_PICK_WIFI_NETWORK = "android.net.wifi.PICK_WIFI_NETWORK";
    public static final String ACTION_REQUEST_SCAN_ALWAYS_AVAILABLE = "android.net.wifi.action.REQUEST_SCAN_ALWAYS_AVAILABLE";

    /** The level Android reports for a network with no signal reading, and the default RSSI. */
    private static final int RSSI_OF_CONNECTION = -50;
    private static final int MIN_RSSI = -100;
    private static final int MAX_RSSI = -55;

    /** @hide */
    public WifiManager() {}

    public boolean isWifiEnabled() { return true; }
    public int getWifiState() { return WIFI_STATE_ENABLED; }

    /** Android 10+ refuses this for apps; the Mac's Wi-Fi is not the app's to switch. */
    @Deprecated
    public boolean setWifiEnabled(boolean enabled) { return false; }

    public WifiInfo getConnectionInfo() { return new WifiInfo(RSSI_OF_CONNECTION); }

    /** Nothing nearby is visible to the app, as on Android without location permission. */
    public List<ScanResult> getScanResults() { return new ArrayList<>(); }

    /** No scan starts: false, and no SCAN_RESULTS_AVAILABLE_ACTION follows. */
    @Deprecated
    public boolean startScan() { return false; }

    public boolean isScanAlwaysAvailable() { return false; }
    @Deprecated public List<WifiConfiguration> getConfiguredNetworks() { return new ArrayList<>(); }
    @Deprecated public int addNetwork(WifiConfiguration config) { return -1; }
    @Deprecated public int updateNetwork(WifiConfiguration config) { return -1; }
    @Deprecated public boolean removeNetwork(int netId) { return false; }
    @Deprecated public boolean enableNetwork(int netId, boolean attemptConnect) { return false; }
    @Deprecated public boolean disableNetwork(int netId) { return false; }
    @Deprecated public boolean disconnect() { return false; }
    @Deprecated public boolean reconnect() { return false; }
    @Deprecated public boolean reassociate() { return false; }
    @Deprecated public boolean saveConfiguration() { return false; }
    @Deprecated public boolean pingSupplicant() { return true; }

    /** The Mac's IPv4 address in Android's packed form; the rest of DHCP is not known here. */
    @Deprecated
    public DhcpInfo getDhcpInfo() {
        DhcpInfo info = new DhcpInfo();
        info.ipAddress = WifiInfo.macIpv4Address();
        info.netmask = 0x00FFFFFF;  // 255.255.255.0, little-endian as Android packs it
        return info;
    }

    public boolean is5GHzBandSupported() { return true; }
    public boolean is6GHzBandSupported() { return false; }
    public boolean isP2pSupported() { return false; }
    public boolean isDeviceToApRttSupported() { return false; }
    public boolean isEnhancedPowerReportingSupported() { return false; }
    public boolean isPreferredNetworkOffloadSupported() { return false; }
    public boolean isTdlsSupported() { return false; }
    public boolean isWpa3SaeSupported() { return true; }
    public boolean isEasyConnectSupported() { return false; }
    public int getMaxSignalLevel() { return 4; }
    public int calculateSignalLevel(int rssi) { return calculateSignalLevel(rssi, getMaxSignalLevel() + 1); }

    /** Android's deprecated mapping of an RSSI onto numLevels buckets (0 to numLevels - 1). */
    @Deprecated
    public static int calculateSignalLevel(int rssi, int numLevels) {
        if (rssi <= MIN_RSSI) return 0;
        if (rssi >= MAX_RSSI) return numLevels - 1;
        float inputRange = MAX_RSSI - MIN_RSSI;
        float outputRange = numLevels - 1;
        return (int) ((float) (rssi - MIN_RSSI) * outputRange / inputRange);
    }

    public static int compareSignalLevel(int rssiA, int rssiB) { return rssiA - rssiB; }

    public WifiLock createWifiLock(int lockType, String tag) { return new WifiLock(tag); }
    @Deprecated public WifiLock createWifiLock(String tag) { return new WifiLock(tag); }
    public MulticastLock createMulticastLock(String tag) { return new MulticastLock(tag); }

    /** A reference-counted hold, as Android's: acquire/release pairs, isHeld while any remain. */
    private static class CountedLock {
        private final String mTag;
        private int mCount;
        private boolean mRefCounted = true;

        CountedLock(String tag) {
            mTag = tag;
        }

        public void acquire() {
            synchronized (this) {
                if (mRefCounted) {
                    mCount++;
                } else {
                    mCount = 1;
                }
            }
        }

        public void release() {
            synchronized (this) {
                if (!mRefCounted) {
                    mCount = 0;
                    return;
                }
                if (mCount == 0) throw new RuntimeException(getClass().getSimpleName() + " under-locked " + mTag);
                mCount--;
            }
        }

        public void setReferenceCounted(boolean refCounted) { mRefCounted = refCounted; }

        public boolean isHeld() {
            synchronized (this) {
                return mCount > 0;
            }
        }

        @Override
        public String toString() {
            return getClass().getSimpleName() + "{" + mTag + "; held: " + isHeld() + "; refcount = " + mCount + " }";
        }
    }

    /** Keeps Wi-Fi awake while held (on Android). */
    public class WifiLock extends CountedLock {
        WifiLock(String tag) {
            super(tag);
        }
    }

    /** Lets the app receive multicast packets while held: the Mac delivers them anyway. */
    public class MulticastLock extends CountedLock {
        MulticastLock(String tag) {
            super(tag);
        }
    }
}
