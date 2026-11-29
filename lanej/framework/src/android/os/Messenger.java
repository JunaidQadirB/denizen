package android.os;

/**
 * A reference to a Handler that others can send Messages to, typically handed from a service
 * to its clients through onBind. In one process the binder carries the Handler itself; a
 * Message is copied on the way, as crossing a process would copy it.
 */
public final class Messenger implements Parcelable {
    /** The binder a Messenger(Handler) hands out. */
    private static final class HandlerBinder extends Binder {
        final Handler handler;

        HandlerBinder(Handler handler) {
            this.handler = handler;
        }
    }

    private final IBinder mTarget;

    public Messenger(Handler target) {
        mTarget = new HandlerBinder(target);
    }

    public Messenger(IBinder target) {
        mTarget = target;
    }

    public void send(Message message) throws RemoteException {
        if (!(mTarget instanceof HandlerBinder)) {
            throw new DeadObjectException("not a Messenger's binder: " + mTarget);
        }
        ((HandlerBinder) mTarget).handler.sendMessage(Message.obtain(message));
    }

    public IBinder getBinder() { return mTarget; }

    @Override
    public boolean equals(Object other) {
        return other instanceof Messenger && mTarget.equals(((Messenger) other).mTarget);
    }

    @Override
    public int hashCode() { return mTarget.hashCode(); }

    @Override
    public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel out, int flags) { out.writeStrongBinder(mTarget); }

    public static void writeMessengerOrNullToParcel(Messenger messenger, Parcel out) {
        out.writeStrongBinder(messenger == null ? null : messenger.mTarget);
    }

    public static Messenger readMessengerOrNullFromParcel(Parcel in) {
        IBinder b = in.readStrongBinder();
        return b == null ? null : new Messenger(b);
    }

    public static final Parcelable.Creator<Messenger> CREATOR = new Parcelable.Creator<Messenger>() {
        @Override
        public Messenger createFromParcel(Parcel in) {
            IBinder b = in.readStrongBinder();
            return b == null ? null : new Messenger(b);
        }

        @Override
        public Messenger[] newArray(int size) { return new Messenger[size]; }
    };
}
