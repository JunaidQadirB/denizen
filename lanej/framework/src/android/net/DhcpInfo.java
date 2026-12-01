package android.net;

/** A DHCP lease's addresses, each an IPv4 address packed little-endian as Android packs it. */
@Deprecated
public class DhcpInfo {
    public int ipAddress;
    public int gateway;
    public int netmask;
    public int dns1;
    public int dns2;
    public int serverAddress;
    public int leaseDuration;

    public DhcpInfo() {}

    @Override
    public String toString() {
        return "ipaddr " + str(ipAddress) + " gateway " + str(gateway) + " netmask " + str(netmask) + " dns1 "
                + str(dns1) + " dns2 " + str(dns2) + " DHCP server " + str(serverAddress) + " lease "
                + leaseDuration + " seconds";
    }

    private static String str(int a) {
        return (a & 0xFF) + "." + ((a >> 8) & 0xFF) + "." + ((a >> 16) & 0xFF) + "." + ((a >>> 24) & 0xFF);
    }
}
