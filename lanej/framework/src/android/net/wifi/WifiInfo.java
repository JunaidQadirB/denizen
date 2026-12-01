package android.net.wifi;

import android.os.Parcel;
import android.os.Parcelable;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/**
 * The current Wi-Fi connection, as an app without location permission sees it on Android: the
 * name is "&lt;unknown ssid&gt;", the BSSID and MAC are the placeholder 02:00:00:00:00:00. The IP
 * address is the Mac's (its first non-loopback IPv4 address).
 */
public class WifiInfo implements Parcelable {
    public static final String LINK_SPEED_UNITS = "Mbps";
    public static final String FREQUENCY_UNITS = "MHz";
    /** What Android reports for a hidden or redacted network name. */
    private static final String UNKNOWN_SSID = "<unknown ssid>";
    private static final String DEFAULT_MAC = "02:00:00:00:00:00";
    private static final int LINK_SPEED_MBPS = 866;
    private static final int FREQUENCY_MHZ = 5180;

    private final int mRssi;

    WifiInfo(int rssi) {
        mRssi = rssi;
    }

    public String getSSID() { return UNKNOWN_SSID; }
    public String getBSSID() { return DEFAULT_MAC; }
    public String getMacAddress() { return DEFAULT_MAC; }
    public int getRssi() { return mRssi; }
    public int getLinkSpeed() { return LINK_SPEED_MBPS; }
    public int getTxLinkSpeedMbps() { return LINK_SPEED_MBPS; }
    public int getRxLinkSpeedMbps() { return LINK_SPEED_MBPS; }
    public int getMaxSupportedTxLinkSpeedMbps() { return LINK_SPEED_MBPS; }
    public int getMaxSupportedRxLinkSpeedMbps() { return LINK_SPEED_MBPS; }
    public int getFrequency() { return FREQUENCY_MHZ; }
    public boolean is5GHz() { return true; }
    public boolean is24GHz() { return false; }
    public boolean getHiddenSSID() { return false; }
    /** -1: the network is not one the app configured. */
    public int getNetworkId() { return -1; }
    public SupplicantState getSupplicantState() { return SupplicantState.COMPLETED; }
    @Deprecated public int getIpAddress() { return macIpv4Address(); }
    public String getPasspointFqdn() { return null; }
    public String getPasspointProviderFriendlyName() { return null; }
    public int getWifiStandard() { return 5; }  // ScanResult.WIFI_STANDARD_11AC
    public int getCurrentSecurityType() { return -1; }  // SECURITY_TYPE_UNKNOWN

    public static android.net.NetworkInfo.DetailedState getDetailedStateOf(SupplicantState state) {
        return state == SupplicantState.COMPLETED ? android.net.NetworkInfo.DetailedState.CONNECTED
                : android.net.NetworkInfo.DetailedState.IDLE;
    }

    /** The Mac's first non-loopback IPv4 address, packed little-endian as Android's getIpAddress; 0 if none. */
    static int macIpv4Address() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface ni = ifaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address) {
                        byte[] b = a.getAddress();
                        return (b[0] & 0xFF) | (b[1] & 0xFF) << 8 | (b[2] & 0xFF) << 16 | (b[3] & 0xFF) << 24;
                    }
                }
            }
        } catch (java.net.SocketException | RuntimeException e) {
            return 0;  // no interface list: no address, as Android reports when disconnected
        }
        return 0;
    }

    @Override
    public String toString() {
        return "SSID: " + getSSID() + ", BSSID: " + getBSSID() + ", MAC: " + getMacAddress()
                + ", Supplicant state: " + getSupplicantState() + ", RSSI: " + mRssi
                + ", Link speed: " + LINK_SPEED_MBPS + LINK_SPEED_UNITS + ", Frequency: " + FREQUENCY_MHZ + FREQUENCY_UNITS
                + ", Net ID: " + getNetworkId();
    }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) { dest.writeInt(mRssi); }

    public static final Creator<WifiInfo> CREATOR = new Creator<WifiInfo>() {
        @Override public WifiInfo createFromParcel(Parcel in) { return new WifiInfo(in.readInt()); }
        @Override public WifiInfo[] newArray(int size) { return new WifiInfo[size]; }
    };
}
