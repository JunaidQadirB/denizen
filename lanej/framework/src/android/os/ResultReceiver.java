package android.os;

/** Receives a result code and data, on a Handler when given one. */
public class ResultReceiver implements Parcelable {
    private final Handler mHandler;

    public ResultReceiver(Handler handler) {
        mHandler = handler;
    }

    public void send(final int resultCode, final Bundle resultData) {
        if (mHandler != null) {
            mHandler.post(() -> onReceiveResult(resultCode, resultData));
        } else {
            onReceiveResult(resultCode, resultData);
        }
    }

    protected void onReceiveResult(int resultCode, Bundle resultData) {}

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel out, int flags) { out.writeParcelable(this, flags); }

    public static final Creator<ResultReceiver> CREATOR = new Creator<ResultReceiver>() {
        @Override public ResultReceiver createFromParcel(Parcel in) { return in.readParcelable(null); }
        @Override public ResultReceiver[] newArray(int size) { return new ResultReceiver[size]; }
    };
}
