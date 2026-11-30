package android.nfc;

/** The NFC adapter. getDefaultAdapter returns null: there is no NFC hardware. */
public final class NfcAdapter {
    public static final String ACTION_NDEF_DISCOVERED = "android.nfc.action.NDEF_DISCOVERED";
    public static final String ACTION_TECH_DISCOVERED = "android.nfc.action.TECH_DISCOVERED";
    public static final String ACTION_TAG_DISCOVERED = "android.nfc.action.TAG_DISCOVERED";
    public static final String ACTION_ADAPTER_STATE_CHANGED = "android.nfc.action.ADAPTER_STATE_CHANGED";
    public static final String EXTRA_TAG = "android.nfc.extra.TAG";
    public static final String EXTRA_NDEF_MESSAGES = "android.nfc.extra.NDEF_MESSAGES";
    public static final String EXTRA_ID = "android.nfc.extra.ID";
    public static final String EXTRA_ADAPTER_STATE = "android.nfc.extra.ADAPTER_STATE";
    public static final int STATE_OFF = 1;
    public static final int STATE_TURNING_ON = 2;
    public static final int STATE_ON = 3;
    public static final int STATE_TURNING_OFF = 4;
    public static final int FLAG_READER_NFC_A = 0x1;
    public static final int FLAG_READER_NFC_B = 0x2;
    public static final int FLAG_READER_NFC_F = 0x4;
    public static final int FLAG_READER_NFC_V = 0x8;
    public static final int FLAG_READER_NFC_BARCODE = 0x10;
    public static final int FLAG_READER_SKIP_NDEF_CHECK = 0x80;
    public static final int FLAG_READER_NO_PLATFORM_SOUNDS = 0x100;

    /** Told about a tag in reader mode. */
    public interface ReaderCallback {
        void onTagDiscovered(Tag tag);
    }

    public interface OnTagRemovedListener {
        void onTagRemoved();
    }

    private NfcAdapter() {}

    public static NfcAdapter getDefaultAdapter(android.content.Context context) { return null; }

    public boolean isEnabled() { return false; }
    public void enableReaderMode(android.app.Activity activity, ReaderCallback callback, int flags, android.os.Bundle extras) {}
    public void disableReaderMode(android.app.Activity activity) {}
    public void enableForegroundDispatch(android.app.Activity activity, android.app.PendingIntent intent,
            android.content.IntentFilter[] filters, String[][] techLists) {}
    public void disableForegroundDispatch(android.app.Activity activity) {}
}
