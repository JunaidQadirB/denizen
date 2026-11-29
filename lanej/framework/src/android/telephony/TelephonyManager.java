package android.telephony;

import java.util.Locale;

/** The telephony service of a device with no phone: no SIM, no network; the country is the Mac's. */
public class TelephonyManager {
    public static final int PHONE_TYPE_NONE = 0;
    public static final int SIM_STATE_ABSENT = 1;
    public static final int CALL_STATE_IDLE = 0;
    public static final int NETWORK_TYPE_UNKNOWN = 0;
    public static final int DATA_DISCONNECTED = 0;

    /** @hide */
    public TelephonyManager() {}

    public int getPhoneType() { return PHONE_TYPE_NONE; }
    public int getSimState() { return SIM_STATE_ABSENT; }
    public int getCallState() { return CALL_STATE_IDLE; }
    public int getNetworkType() { return NETWORK_TYPE_UNKNOWN; }
    public int getDataNetworkType() { return NETWORK_TYPE_UNKNOWN; }
    public int getDataState() { return DATA_DISCONNECTED; }
    public boolean isVoiceCapable() { return false; }
    public boolean isSmsCapable() { return false; }
    public String getNetworkOperatorName() { return ""; }
    public String getNetworkOperator() { return ""; }
    public String getSimOperator() { return ""; }
    public String getSimOperatorName() { return ""; }
    public String getSimCountryIso() { return ""; }

    /** Android reports the cell network's country; the Mac's region stands in for it. */
    public String getNetworkCountryIso() { return Locale.getDefault().getCountry().toLowerCase(Locale.ROOT); }

    @Deprecated public void listen(PhoneStateListener listener, int events) {}
}
