package android.os;

/** A failure of a remote call. */
public class RemoteException extends Exception {
    public RemoteException() {
        super();
    }

    public RemoteException(String message) {
        super(message);
    }
}
