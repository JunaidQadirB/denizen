package android.security.keystore;

import java.security.InvalidKeyException;

/** A key needs the user to have authenticated recently. */
public class UserNotAuthenticatedException extends InvalidKeyException {
    public UserNotAuthenticatedException() { super("User not authenticated"); }
    public UserNotAuthenticatedException(String message) { super(message); }
}
