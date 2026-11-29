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

    @Override
    public IInterface queryLocalInterface(String descriptor) {
        return mDescriptor != null && mDescriptor.equals(descriptor) ? mOwner : null;
    }

    @Override public boolean isBinderAlive() { return true; }
    @Override public boolean pingBinder() { return true; }
    @Override public String getInterfaceDescriptor() { return mDescriptor; }
}
