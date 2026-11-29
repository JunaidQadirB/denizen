package android.os;

/** A message for a Handler: a Runnable or a what/arg payload. */
public final class Message {
    public int what;
    public int arg1;
    public int arg2;
    public Object obj;

    Handler target;
    Runnable callback;
    long when;

    public static Message obtain() { return new Message(); }

    public static Message obtain(Handler h, int what) {
        Message m = new Message();
        m.target = h;
        m.what = what;
        return m;
    }

    public Handler getTarget() { return target; }

    public void sendToTarget() {
        target.sendMessage(this);
    }
}
