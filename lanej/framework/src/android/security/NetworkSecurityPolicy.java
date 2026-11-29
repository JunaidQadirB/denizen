package android.security;

/** The app's network security config. Cleartext (http:) traffic is permitted, as by default before API 28. */
public class NetworkSecurityPolicy {
    private static final NetworkSecurityPolicy INSTANCE = new NetworkSecurityPolicy();

    private NetworkSecurityPolicy() {}

    public static NetworkSecurityPolicy getInstance() { return INSTANCE; }

    public boolean isCleartextTrafficPermitted() { return true; }
    public boolean isCleartextTrafficPermitted(String hostname) { return true; }
}
