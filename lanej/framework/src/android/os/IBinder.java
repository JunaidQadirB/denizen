package android.os;

/** A remote object handle. Nothing crosses processes here; the interface exists for signatures. */
public interface IBinder {
    int FIRST_CALL_TRANSACTION = 0x00000001;
    int FLAG_ONEWAY = 0x00000001;

    IInterface queryLocalInterface(String descriptor);
    boolean isBinderAlive();
    boolean pingBinder();
    String getInterfaceDescriptor() throws RemoteException;

    /** Told when the remote process dies. */
    interface DeathRecipient {
        void binderDied();
    }
}
