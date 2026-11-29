package android.os;

/** The object a binder call went to no longer exists. */
public class DeadObjectException extends RemoteException {
    public DeadObjectException() {}

    public DeadObjectException(String message) {
        super(message);
    }
}
