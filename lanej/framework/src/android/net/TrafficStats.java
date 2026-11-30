package android.net;

import java.net.DatagramSocket;
import java.net.Socket;

/**
 * Network traffic counters. No per-app or per-device counts are kept here, so
 * every counter is UNSUPPORTED, as Android reports on a device without them;
 * socket tags are kept per thread and otherwise have no effect.
 */
public class TrafficStats {
    public static final int UNSUPPORTED = -1;

    private static final ThreadLocal<Integer> sThreadTag = ThreadLocal.withInitial(() -> 0);

    private TrafficStats() {}

    public static void setThreadStatsTag(int tag) { sThreadTag.set(tag); }
    public static int getThreadStatsTag() { return sThreadTag.get(); }
    public static int getAndSetThreadStatsTag(int tag) {
        int old = sThreadTag.get();
        sThreadTag.set(tag);
        return old;
    }
    public static void clearThreadStatsTag() { sThreadTag.set(0); }
    public static void setThreadStatsUid(int uid) {}
    public static void clearThreadStatsUid() {}
    public static void tagSocket(Socket socket) {}
    public static void untagSocket(Socket socket) {}
    public static void tagDatagramSocket(DatagramSocket socket) {}
    public static void untagDatagramSocket(DatagramSocket socket) {}
    public static void tagFileDescriptor(java.io.FileDescriptor fd) {}
    public static void untagFileDescriptor(java.io.FileDescriptor fd) {}
    public static void incrementOperationCount(int operationCount) {}
    public static void incrementOperationCount(int tag, int operationCount) {}

    public static long getMobileTxPackets() { return UNSUPPORTED; }
    public static long getMobileRxPackets() { return UNSUPPORTED; }
    public static long getMobileTxBytes() { return UNSUPPORTED; }
    public static long getMobileRxBytes() { return UNSUPPORTED; }
    public static long getTotalTxPackets() { return UNSUPPORTED; }
    public static long getTotalRxPackets() { return UNSUPPORTED; }
    public static long getTotalTxBytes() { return UNSUPPORTED; }
    public static long getTotalRxBytes() { return UNSUPPORTED; }
    public static long getUidTxBytes(int uid) { return UNSUPPORTED; }
    public static long getUidRxBytes(int uid) { return UNSUPPORTED; }
    public static long getUidTxPackets(int uid) { return UNSUPPORTED; }
    public static long getUidRxPackets(int uid) { return UNSUPPORTED; }
}
