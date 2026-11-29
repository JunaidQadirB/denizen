package android.app;

/** A service start the system refused (background limits). */
public abstract class ServiceStartNotAllowedException extends IllegalStateException {
    ServiceStartNotAllowedException(String message) { super(message); }
}
