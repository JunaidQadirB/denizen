package android.nfc;

/** NFC: a Mac has no NFC controller, so there is no adapter (as on a phone without NFC). */
public final class NfcManager {
    public NfcManager() {}
    public NfcAdapter getDefaultAdapter() { return null; }
}
