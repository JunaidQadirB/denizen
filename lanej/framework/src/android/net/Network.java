package android.net;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLConnection;
import java.net.UnknownHostException;
import javax.net.SocketFactory;

/** A network. The Mac's default route is the one network apps see here. */
public class Network {
    /** @hide */
    static final Network DEFAULT = new Network(100);

    private final int mNetId;

    /** @hide */
    public Network(int netId) {
        mNetId = netId;
    }

    public InetAddress[] getAllByName(String host) throws UnknownHostException { return InetAddress.getAllByName(host); }
    public InetAddress getByName(String host) throws UnknownHostException { return InetAddress.getByName(host); }
    public SocketFactory getSocketFactory() { return SocketFactory.getDefault(); }
    public URLConnection openConnection(URL url) throws IOException { return url.openConnection(); }
    public long getNetworkHandle() { return mNetId == 0 ? 0 : (((long) mNetId) << 32) | 0xfacadeL; }

    @Override
    public boolean equals(Object o) { return o instanceof Network && ((Network) o).mNetId == mNetId; }

    @Override
    public int hashCode() { return mNetId * 11; }

    @Override
    public String toString() { return Integer.toString(mNetId); }
}
