package android.os;

/** Thrown, on Android, when an app does network I/O on its main thread. */
public class NetworkOnMainThreadException extends RuntimeException {
    public NetworkOnMainThreadException() {}
}
