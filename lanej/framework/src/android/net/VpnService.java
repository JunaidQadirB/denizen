package android.net;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Socket;

/**
 * An app's VPN. A Mac app cannot take over the system's traffic through this API, so prepare()
 * always asks for consent no screen gives, and a Builder never establishes an interface.
 */
public class VpnService extends Service {
    public static final String SERVICE_INTERFACE = "android.net.VpnService";
    public static final String SERVICE_META_DATA_SUPPORTS_ALWAYS_ON = "android.net.VpnService.SUPPORTS_ALWAYS_ON";

    public VpnService() {}

    /** Non-null: the user has not consented (and no consent screen exists here). */
    public static Intent prepare(Context context) { return new Intent("android.net.vpn.action.PREPARE"); }

    public boolean protect(int socket) { return true; }
    public boolean protect(Socket socket) { return true; }
    public boolean protect(DatagramSocket socket) { return true; }
    public void onRevoke() { stopSelf(); }
    public final boolean isAlwaysOn() { return false; }
    public final boolean isLockdownEnabled() { return false; }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    public class Builder {
        public Builder() {}

        public Builder setSession(String session) { return this; }
        public Builder setConfigureIntent(android.app.PendingIntent intent) { return this; }
        public Builder setMtu(int mtu) { return this; }
        public Builder addAddress(InetAddress address, int prefixLength) { return this; }
        public Builder addAddress(String address, int prefixLength) { return this; }
        public Builder addRoute(InetAddress address, int prefixLength) { return this; }
        public Builder addRoute(String address, int prefixLength) { return this; }
        public Builder addDnsServer(InetAddress address) { return this; }
        public Builder addDnsServer(String address) { return this; }
        public Builder addSearchDomain(String domain) { return this; }
        public Builder allowFamily(int family) { return this; }
        public Builder addAllowedApplication(String packageName) { return this; }
        public Builder addDisallowedApplication(String packageName) { return this; }
        public Builder allowBypass() { return this; }
        public Builder setBlocking(boolean blocking) { return this; }
        public Builder setUnderlyingNetworks(Network[] networks) { return this; }
        public Builder setMetered(boolean isMetered) { return this; }

        /** Android returns null when the app is not prepared, as it never is here. */
        public ParcelFileDescriptor establish() { return null; }
    }
}
