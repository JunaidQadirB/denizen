package android.os;

/** A message for a Handler: a Runnable or a what/arg payload. */
public final class Message implements Parcelable {
    public int what;
    public int arg1;
    public int arg2;
    public Object obj;
    public int sendingUid = -1;
    public Messenger replyTo;

    Handler target;
    Runnable callback;
    long when;
    long seq;  // enqueue order, set by Looper
    private Bundle data;
    private boolean asynchronous;

    public Message() {}

    public static Message obtain() { return new Message(); }

    public static Message obtain(Message orig) {
        Message m = new Message();
        m.copyFrom(orig);
        m.target = orig.target;
        m.callback = orig.callback;
        return m;
    }

    public static Message obtain(Handler h) {
        Message m = new Message();
        m.target = h;
        return m;
    }

    public static Message obtain(Handler h, Runnable callback) {
        Message m = obtain(h);
        m.callback = callback;
        return m;
    }

    public static Message obtain(Handler h, int what) {
        Message m = obtain(h);
        m.what = what;
        return m;
    }

    public static Message obtain(Handler h, int what, Object obj) {
        Message m = obtain(h, what);
        m.obj = obj;
        return m;
    }

    public static Message obtain(Handler h, int what, int arg1, int arg2) {
        Message m = obtain(h, what);
        m.arg1 = arg1;
        m.arg2 = arg2;
        return m;
    }

    public static Message obtain(Handler h, int what, int arg1, int arg2, Object obj) {
        Message m = obtain(h, what, arg1, arg2);
        m.obj = obj;
        return m;
    }

    /** Copies the payload (what, args, obj, data), not the target or callback. */
    public void copyFrom(Message o) {
        what = o.what;
        arg1 = o.arg1;
        arg2 = o.arg2;
        obj = o.obj;
        sendingUid = o.sendingUid;
        replyTo = o.replyTo;
        data = o.data == null ? null : new Bundle(o.data);
    }

    public void recycle() {}
    public long getWhen() { return when; }
    public void setTarget(Handler target) { this.target = target; }
    public Handler getTarget() { return target; }
    public Runnable getCallback() { return callback; }

    public Bundle getData() {
        if (data == null) data = new Bundle();
        return data;
    }

    public Bundle peekData() { return data; }
    public void setData(Bundle data) { this.data = data; }
    public boolean isAsynchronous() { return asynchronous; }
    public void setAsynchronous(boolean async) { asynchronous = async; }

    public void sendToTarget() {
        target.sendMessage(this);
    }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) { dest.writeParcelable(Message.obtain(this), flags); }

    public static final Creator<Message> CREATOR = new Creator<Message>() {
        @Override public Message createFromParcel(Parcel in) { return in.readParcelable(null); }
        @Override public Message[] newArray(int size) { return new Message[size]; }
    };

    @Override
    public String toString() {
        return "{ when=" + when + " what=" + what + " arg1=" + arg1 + " arg2=" + arg2 + " obj=" + obj + " }";
    }
}
