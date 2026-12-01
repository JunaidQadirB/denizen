package android.net.nsd;

import android.os.Parcel;
import android.os.Parcelable;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** A DNS-SD service: name, type, host, port and TXT attributes. */
public final class NsdServiceInfo implements Parcelable {
    private String mServiceName;
    private String mServiceType;
    private InetAddress mHost;
    private int mPort;
    private final Map<String, byte[]> mTxtRecord = new LinkedHashMap<>();

    public NsdServiceInfo() {}

    public String getServiceName() { return mServiceName; }
    public void setServiceName(String s) { mServiceName = s; }
    public String getServiceType() { return mServiceType; }
    public void setServiceType(String s) { mServiceType = s; }
    @Deprecated public InetAddress getHost() { return mHost; }
    @Deprecated public void setHost(InetAddress s) { mHost = s; }
    public int getPort() { return mPort; }
    public void setPort(int p) { mPort = p; }

    /** A TXT attribute; keys are printable ASCII without '=', as DNS-SD requires. */
    public void setAttribute(String key, String value) {
        if (key == null || key.isEmpty() || key.indexOf('=') >= 0) throw new IllegalArgumentException("Invalid key");
        mTxtRecord.put(key, value == null ? null : value.getBytes(StandardCharsets.UTF_8));
    }

    public void removeAttribute(String key) { mTxtRecord.remove(key); }
    public Map<String, byte[]> getAttributes() { return Collections.unmodifiableMap(mTxtRecord); }

    @Override
    public String toString() {
        return "name: " + mServiceName + ", type: " + mServiceType + ", host: " + mHost + ", port: " + mPort;
    }

    @Override public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(mServiceName);
        dest.writeString(mServiceType);
        dest.writeString(mHost == null ? null : mHost.getHostAddress());
        dest.writeInt(mPort);
    }

    public static final Creator<NsdServiceInfo> CREATOR = new Creator<NsdServiceInfo>() {
        @Override
        public NsdServiceInfo createFromParcel(Parcel in) {
            NsdServiceInfo info = new NsdServiceInfo();
            info.mServiceName = in.readString();
            info.mServiceType = in.readString();
            String host = in.readString();
            if (host != null) {
                try {
                    info.mHost = InetAddress.getByName(host);  // a literal address: no lookup
                } catch (java.net.UnknownHostException e) {
                    info.mHost = null;
                }
            }
            info.mPort = in.readInt();
            return info;
        }

        @Override public NsdServiceInfo[] newArray(int size) { return new NsdServiceInfo[size]; }
    };
}
