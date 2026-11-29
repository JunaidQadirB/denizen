package android.net;

import java.util.BitSet;

/** What a network offers: its transports and capabilities, as bit sets. */
public final class NetworkCapabilities {
    public static final int TRANSPORT_CELLULAR = 0;
    public static final int TRANSPORT_WIFI = 1;
    public static final int TRANSPORT_BLUETOOTH = 2;
    public static final int TRANSPORT_ETHERNET = 3;
    public static final int TRANSPORT_VPN = 4;
    public static final int TRANSPORT_WIFI_AWARE = 5;
    public static final int TRANSPORT_LOWPAN = 6;
    public static final int TRANSPORT_USB = 8;

    public static final int NET_CAPABILITY_MMS = 0;
    public static final int NET_CAPABILITY_SUPL = 1;
    public static final int NET_CAPABILITY_INTERNET = 12;
    public static final int NET_CAPABILITY_NOT_METERED = 11;
    public static final int NET_CAPABILITY_NOT_RESTRICTED = 13;
    public static final int NET_CAPABILITY_TRUSTED = 14;
    public static final int NET_CAPABILITY_NOT_VPN = 15;
    public static final int NET_CAPABILITY_VALIDATED = 16;
    public static final int NET_CAPABILITY_CAPTIVE_PORTAL = 17;
    public static final int NET_CAPABILITY_NOT_ROAMING = 18;
    public static final int NET_CAPABILITY_FOREGROUND = 19;
    public static final int NET_CAPABILITY_NOT_CONGESTED = 20;
    public static final int NET_CAPABILITY_NOT_SUSPENDED = 21;
    public static final int NET_CAPABILITY_TEMPORARILY_NOT_METERED = 25;

    private final BitSet mTransports = new BitSet();
    private final BitSet mCapabilities = new BitSet();

    public NetworkCapabilities() {}

    public NetworkCapabilities(NetworkCapabilities nc) {
        if (nc != null) {
            mTransports.or(nc.mTransports);
            mCapabilities.or(nc.mCapabilities);
        }
    }

    /** @hide The Mac's network: Wi-Fi with Internet, validated, not metered. */
    static NetworkCapabilities forDefaultNetwork() {
        NetworkCapabilities nc = new NetworkCapabilities();
        nc.addTransportType(TRANSPORT_WIFI);
        for (int cap : new int[] {NET_CAPABILITY_INTERNET, NET_CAPABILITY_NOT_METERED, NET_CAPABILITY_NOT_RESTRICTED,
                NET_CAPABILITY_TRUSTED, NET_CAPABILITY_NOT_VPN, NET_CAPABILITY_VALIDATED, NET_CAPABILITY_NOT_ROAMING,
                NET_CAPABILITY_FOREGROUND, NET_CAPABILITY_NOT_CONGESTED, NET_CAPABILITY_NOT_SUSPENDED}) {
            nc.addCapability(cap);
        }
        return nc;
    }

    /** @hide */
    public NetworkCapabilities addTransportType(int transport) {
        mTransports.set(transport);
        return this;
    }

    /** @hide */
    public NetworkCapabilities removeTransportType(int transport) {
        mTransports.clear(transport);
        return this;
    }

    /** @hide */
    public NetworkCapabilities addCapability(int capability) {
        mCapabilities.set(capability);
        return this;
    }

    /** @hide */
    public NetworkCapabilities removeCapability(int capability) {
        mCapabilities.clear(capability);
        return this;
    }

    public boolean hasTransport(int transport) { return mTransports.get(transport); }
    public boolean hasCapability(int capability) { return mCapabilities.get(capability); }
    public int[] getTransportTypes() { return mTransports.stream().toArray(); }
    public int[] getCapabilities() { return mCapabilities.stream().toArray(); }
    public int getLinkDownstreamBandwidthKbps() { return 100_000; }
    public int getLinkUpstreamBandwidthKbps() { return 100_000; }
    public int getSignalStrength() { return Integer.MIN_VALUE; }

    /** @hide Whether every transport and capability here is also in nc (an empty transport set matches any). */
    boolean satisfiedBy(NetworkCapabilities nc) {
        BitSet caps = (BitSet) mCapabilities.clone();
        caps.andNot(nc.mCapabilities);
        return caps.isEmpty() && (mTransports.isEmpty() || mTransports.intersects(nc.mTransports));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof NetworkCapabilities && ((NetworkCapabilities) o).mTransports.equals(mTransports)
                && ((NetworkCapabilities) o).mCapabilities.equals(mCapabilities);
    }

    @Override
    public int hashCode() { return mTransports.hashCode() * 31 + mCapabilities.hashCode(); }

    @Override
    public String toString() { return "[ Transports: " + mTransports + " Capabilities: " + mCapabilities + " ]"; }
}
