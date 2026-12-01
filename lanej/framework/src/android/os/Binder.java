package android.os;

/** A local IBinder. Everything runs in one process, so a Binder is only an identity and an interface holder. */
public class Binder implements IBinder {
    private IInterface mOwner;
    private String mDescriptor;

    public Binder() {}

    public void attachInterface(IInterface owner, String descriptor) {
        mOwner = owner;
        mDescriptor = descriptor;
    }

    public static final int getCallingPid() { return Process.myPid(); }
    public static final int getCallingUid() { return Process.myUid(); }
    public static final long clearCallingIdentity() { return 0; }
    public static final void restoreCallingIdentity(long token) {}
    /** Nothing is queued for another process: calls here are direct. */
    public static final void flushPendingCommands() {}
    public static final UserHandle getCallingUserHandle() { return Process.myUserHandle(); }

    @Override
    public IInterface queryLocalInterface(String descriptor) {
        return mDescriptor != null && mDescriptor.equals(descriptor) ? mOwner : null;
    }

    @Override public boolean isBinderAlive() { return true; }
    @Override public boolean pingBinder() { return true; }
    @Override public String getInterfaceDescriptor() { return mDescriptor; }

    /** A direct call: the data is read from its start, as the other process would read it. */
    @Override
    public final boolean transact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        if (data != null) data.setDataPosition(0);
        boolean handled = onTransact(code, data, reply, flags);
        if (reply != null) reply.setDataPosition(0);
        return handled;
    }

    protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        if (code == INTERFACE_TRANSACTION && reply != null) {
            reply.writeString(mDescriptor);
            return true;
        }
        return false;
    }
}
