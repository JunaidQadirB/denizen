package android.telephony;

import java.util.Locale;

/**
 * The telephony service of a device with no phone: no modem, no SIM, no network; the country is
 * the Mac's. Values are what Android returns on a Wi-Fi-only device.
 */
public class TelephonyManager {
    public static final int PHONE_TYPE_NONE = 0;
    public static final int PHONE_TYPE_GSM = 1;
    public static final int PHONE_TYPE_CDMA = 2;
    public static final int PHONE_TYPE_SIP = 3;
    public static final int SIM_STATE_UNKNOWN = 0;
    public static final int SIM_STATE_ABSENT = 1;
    public static final int SIM_STATE_PIN_REQUIRED = 2;
    public static final int SIM_STATE_PUK_REQUIRED = 3;
    public static final int SIM_STATE_NETWORK_LOCKED = 4;
    public static final int SIM_STATE_READY = 5;
    public static final int SIM_STATE_NOT_READY = 6;
    public static final int SIM_STATE_PERM_DISABLED = 7;
    public static final int SIM_STATE_CARD_IO_ERROR = 8;
    public static final int SIM_STATE_CARD_RESTRICTED = 9;
    public static final int CALL_STATE_IDLE = 0;
    public static final int CALL_STATE_RINGING = 1;
    public static final int CALL_STATE_OFFHOOK = 2;
    public static final int NETWORK_TYPE_UNKNOWN = 0;
    public static final int NETWORK_TYPE_GPRS = 1;
    public static final int NETWORK_TYPE_EDGE = 2;
    public static final int NETWORK_TYPE_UMTS = 3;
    public static final int NETWORK_TYPE_CDMA = 4;
    public static final int NETWORK_TYPE_EVDO_0 = 5;
    public static final int NETWORK_TYPE_EVDO_A = 6;
    public static final int NETWORK_TYPE_1xRTT = 7;
    public static final int NETWORK_TYPE_HSDPA = 8;
    public static final int NETWORK_TYPE_HSUPA = 9;
    public static final int NETWORK_TYPE_HSPA = 10;
    public static final int NETWORK_TYPE_IDEN = 11;
    public static final int NETWORK_TYPE_EVDO_B = 12;
    public static final int NETWORK_TYPE_LTE = 13;
    public static final int NETWORK_TYPE_EHRPD = 14;
    public static final int NETWORK_TYPE_HSPAP = 15;
    public static final int NETWORK_TYPE_GSM = 16;
    public static final int NETWORK_TYPE_TD_SCDMA = 17;
    public static final int NETWORK_TYPE_IWLAN = 18;
    public static final int NETWORK_TYPE_NR = 20;
    public static final int DATA_UNKNOWN = -1;
    public static final int DATA_DISCONNECTED = 0;
    public static final int DATA_CONNECTING = 1;
    public static final int DATA_CONNECTED = 2;
    public static final int DATA_SUSPENDED = 3;
    public static final int DATA_ACTIVITY_NONE = 0;
    public static final int UNKNOWN_CARRIER_ID = -1;
    public static final String ACTION_PHONE_STATE_CHANGED = "android.intent.action.PHONE_STATE";
    public static final String ACTION_SHOW_VOICEMAIL_NOTIFICATION = "android.telephony.action.SHOW_VOICEMAIL_NOTIFICATION";
    public static final String EXTRA_STATE = "state";
    public static final String EXTRA_INCOMING_NUMBER = "incoming_number";
    public static final String EXTRA_STATE_IDLE = "IDLE";
    public static final String EXTRA_STATE_RINGING = "RINGING";
    public static final String EXTRA_STATE_OFFHOOK = "OFFHOOK";
    public static final String EXTRA_SUBSCRIPTION_ID = "android.telephony.extra.SUBSCRIPTION_ID";

    private final int mSubId;

    /** @hide */
    public TelephonyManager() { this(SubscriptionManager.INVALID_SUBSCRIPTION_ID); }

    private TelephonyManager(int subId) { mSubId = subId; }

    public TelephonyManager createForSubscriptionId(int subId) { return new TelephonyManager(subId); }
    public int getSubscriptionId() { return mSubId; }

    public int getPhoneType() { return PHONE_TYPE_NONE; }
    public int getPhoneCount() { return 0; }
    public int getActiveModemCount() { return 0; }
    public int getSupportedModemCount() { return 0; }
    public int getSimState() { return SIM_STATE_ABSENT; }
    public int getSimState(int slotIndex) { return SIM_STATE_ABSENT; }
    public boolean hasIccCard() { return false; }
    public int getCallState() { return CALL_STATE_IDLE; }
    public int getCallStateForSubscription() { return CALL_STATE_IDLE; }
    public int getNetworkType() { return NETWORK_TYPE_UNKNOWN; }
    public int getDataNetworkType() { return NETWORK_TYPE_UNKNOWN; }
    public int getVoiceNetworkType() { return NETWORK_TYPE_UNKNOWN; }
    public int getDataState() { return DATA_DISCONNECTED; }
    public int getDataActivity() { return DATA_ACTIVITY_NONE; }
    public boolean isDataEnabled() { return false; }
    public boolean isDataRoamingEnabled() { return false; }
    public boolean isNetworkRoaming() { return false; }
    public boolean isVoiceCapable() { return false; }
    public boolean isSmsCapable() { return false; }
    public boolean isWorldPhone() { return false; }
    public boolean isHearingAidCompatibilitySupported() { return false; }
    public boolean isTtyModeSupported() { return false; }
    public boolean isConcurrentVoiceAndDataSupported() { return false; }
    public boolean isEmergencyNumber(String number) { return false; }
    public boolean hasCarrierPrivileges() { return false; }
    public String getNetworkOperatorName() { return ""; }
    public String getNetworkOperator() { return ""; }
    public String getSimOperator() { return ""; }
    public String getSimOperatorName() { return ""; }
    public String getSimCountryIso() { return ""; }
    public int getSimCarrierId() { return UNKNOWN_CARRIER_ID; }
    public CharSequence getSimCarrierIdName() { return null; }
    public int getSimSpecificCarrierId() { return UNKNOWN_CARRIER_ID; }
    public int getCarrierIdFromSimMccMnc() { return UNKNOWN_CARRIER_ID; }

    /** Identifiers of a phone and SIM there are none of. */
    @Deprecated public String getDeviceId() { return null; }
    @Deprecated public String getDeviceId(int slotIndex) { return null; }
    public String getImei() { return null; }
    public String getImei(int slotIndex) { return null; }
    public String getMeid() { return null; }
    public String getMeid(int slotIndex) { return null; }
    public String getSubscriberId() { return null; }
    public String getSimSerialNumber() { return null; }
    public String getLine1Number() { return null; }
    public String getVoiceMailNumber() { return null; }
    public String getVoiceMailAlphaTag() { return null; }
    public String getGroupIdLevel1() { return null; }
    public String getDeviceSoftwareVersion() { return null; }
    public String getMmsUserAgent() { return ""; }
    public String getMmsUAProfUrl() { return ""; }
    public String getTypeAllocationCode() { return null; }
    public String getManufacturerCode() { return null; }

    /** Android reports the cell network's country; the Mac's region stands in for it. */
    public String getNetworkCountryIso() { return Locale.getDefault().getCountry().toLowerCase(Locale.ROOT); }
    public String getNetworkCountryIso(int slotIndex) { return getNetworkCountryIso(); }

    @Deprecated public void listen(PhoneStateListener listener, int events) {}
}
