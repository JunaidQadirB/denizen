package android.net;

import android.os.CancellationSignal;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executor;

/** Asynchronous DNS. Address queries go to the Mac's resolver (InetAddress) on a worker thread. */
public final class DnsResolver {
    public static final int CLASS_IN = 1;
    public static final int TYPE_A = 1;
    public static final int TYPE_AAAA = 28;
    public static final int FLAG_EMPTY = 0;
    public static final int FLAG_NO_RETRY = 1;
    public static final int FLAG_NO_CACHE_STORE = 1 << 1;
    public static final int FLAG_NO_CACHE_LOOKUP = 1 << 2;
    public static final int ERROR_PARSE = 0;
    public static final int ERROR_SYSTEM = 1;

    private static final DnsResolver INSTANCE = new DnsResolver();

    private DnsResolver() {}

    public static DnsResolver getInstance() { return INSTANCE; }

    /** A query's answer, or why it failed. */
    public interface Callback<T> {
        void onAnswer(T answer, int rcode);

        void onError(DnsException error);
    }

    public static class DnsException extends Exception {
        public final int code;

        public DnsException(int code, Throwable cause) {
            super(cause);
            this.code = code;
        }
    }

    public void query(Network network, String domain, int flags, Executor executor, CancellationSignal cancellationSignal,
            Callback<? super List<InetAddress>> callback) {
        new Thread(() -> {
            try {
                List<InetAddress> answer = Arrays.asList(InetAddress.getAllByName(domain));
                if (cancellationSignal == null || !cancellationSignal.isCanceled()) {
                    executor.execute(() -> callback.onAnswer(answer, 0));
                }
            } catch (UnknownHostException e) {
                if (cancellationSignal == null || !cancellationSignal.isCanceled()) {
                    executor.execute(() -> callback.onError(new DnsException(ERROR_SYSTEM, e)));
                }
            }
        }, "DnsResolver").start();
    }

    public void query(Network network, String domain, int nsType, int flags, Executor executor,
            CancellationSignal cancellationSignal, Callback<? super List<InetAddress>> callback) {
        query(network, domain, flags, executor, cancellationSignal, callback);
    }
}
