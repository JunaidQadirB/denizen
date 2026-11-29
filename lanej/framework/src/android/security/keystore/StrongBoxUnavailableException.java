package android.security.keystore;

import java.security.ProviderException;

/** A key asked for StrongBox (a secure element), which this device does not have. */
public class StrongBoxUnavailableException extends ProviderException {
    public StrongBoxUnavailableException() {}
    public StrongBoxUnavailableException(String message) { super(message); }
}
