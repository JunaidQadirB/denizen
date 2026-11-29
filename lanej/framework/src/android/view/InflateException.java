package android.view;

/** Thrown when a layout cannot be inflated. */
public class InflateException extends RuntimeException {
    public InflateException(String message) {
        super(message);
    }

    public InflateException(String message, Throwable cause) {
        super(message, cause);
    }
}
