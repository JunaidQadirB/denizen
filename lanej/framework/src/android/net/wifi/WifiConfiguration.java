package android.net.wifi;

import java.util.BitSet;

/**
 * A Wi-Fi network's configuration, as apps built it before Android 10. WifiManager here accepts
 * none (addNetwork returns -1), so this is a data holder for the apps that build one.
 */
@Deprecated
public class WifiConfiguration {
    public int networkId = -1;
    public String SSID;
    public String BSSID;
    public String FQDN;
    public String preSharedKey;
    public String[] wepKeys = new String[4];
    public int wepTxKeyIndex;
    public int priority;
    public boolean hiddenSSID;
    public int status;
    public BitSet allowedKeyManagement = new BitSet();
    public BitSet allowedProtocols = new BitSet();
    public BitSet allowedAuthAlgorithms = new BitSet();
    public BitSet allowedPairwiseCiphers = new BitSet();
    public BitSet allowedGroupCiphers = new BitSet();

    public WifiConfiguration() {}

    /** Key management schemes (bit indexes into allowedKeyManagement). */
    public static class KeyMgmt {
        public static final int NONE = 0;
        public static final int WPA_PSK = 1;
        public static final int WPA_EAP = 2;
        public static final int IEEE8021X = 3;
        public static final int WPA2_PSK = 4;
        public static final int OSEN = 5;
        public static final int FT_PSK = 6;
        public static final int FT_EAP = 7;
        public static final int SAE = 8;
        public static final int OWE = 9;
        private KeyMgmt() {}
    }

    public static class Protocol {
        public static final int WPA = 0;
        public static final int RSN = 1;
        public static final int OSEN = 2;
        public static final int WAPI = 3;
        private Protocol() {}
    }

    public static class AuthAlgorithm {
        public static final int OPEN = 0;
        public static final int SHARED = 1;
        public static final int LEAP = 2;
        public static final int SAE = 3;
        private AuthAlgorithm() {}
    }

    public static class PairwiseCipher {
        public static final int NONE = 0;
        public static final int TKIP = 1;
        public static final int CCMP = 2;
        public static final int GCMP_256 = 3;
        private PairwiseCipher() {}
    }

    public static class GroupCipher {
        public static final int WEP40 = 0;
        public static final int WEP104 = 1;
        public static final int TKIP = 2;
        public static final int CCMP = 3;
        public static final int GTK_NOT_USED = 4;
        public static final int GCMP_256 = 5;
        private GroupCipher() {}
    }

    public static class Status {
        public static final int CURRENT = 0;
        public static final int DISABLED = 1;
        public static final int ENABLED = 2;
        private Status() {}
    }

    @Override
    public String toString() {
        return "ID: " + networkId + " SSID: " + SSID + " BSSID: " + BSSID;
    }
}
