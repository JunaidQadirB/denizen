package android.os;

/**
 * A handle to an object that answers transactions. Everything runs in one process here, so a
 * binder never dies and a transaction is a direct call into the Binder that implements it.
 */
public interface IBinder {
    int FIRST_CALL_TRANSACTION = 0x00000001;
    int LAST_CALL_TRANSACTION = 0x00ffffff;
    int PING_TRANSACTION = ('_' << 24) | ('P' << 16) | ('N' << 8) | 'G';
    int INTERFACE_TRANSACTION = ('_' << 24) | ('N' << 16) | ('T' << 8) | 'F';
    int FLAG_ONEWAY = 0x00000001;

    IInterface queryLocalInterface(String descriptor);
    boolean isBinderAlive();
    boolean pingBinder();
    String getInterfaceDescriptor() throws RemoteException;

    default boolean transact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        return false;
    }

    /** In-process binders never die, so nothing will be told. */
    default void linkToDeath(DeathRecipient recipient, int flags) throws RemoteException {}

    default boolean unlinkToDeath(DeathRecipient recipient, int flags) { return true; }

    /** Told when the remote process dies. */
    interface DeathRecipient {
        void binderDied();
    }
}
