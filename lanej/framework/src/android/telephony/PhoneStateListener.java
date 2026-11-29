package android.telephony;

/** Deprecated phone-state callbacks; a Mac has no phone, so none are made. */
@Deprecated
public class PhoneStateListener {
    public static final int LISTEN_NONE = 0;
    public static final int LISTEN_SERVICE_STATE = 0x00000001;
    public static final int LISTEN_CALL_STATE = 0x00000020;
    public static final int LISTEN_DATA_CONNECTION_STATE = 0x00000040;

    public PhoneStateListener() {}

    public void onCallStateChanged(int state, String phoneNumber) {}
    public void onDataConnectionStateChanged(int state) {}
}
