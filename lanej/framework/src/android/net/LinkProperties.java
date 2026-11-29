package android.net;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;

/** Addresses and DNS of a network. The Mac's resolver is not exposed here, so the lists are empty. */
public final class LinkProperties {
    public LinkProperties() {}

    public String getInterfaceName() { return "en0"; }
    public List<InetAddress> getDnsServers() { return new ArrayList<>(); }
    public String getDomains() { return null; }
    public String getPrivateDnsServerName() { return null; }
    public boolean isPrivateDnsActive() { return false; }
    public int getMtu() { return 1500; }
}
