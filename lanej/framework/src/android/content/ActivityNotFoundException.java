package android.content;

/** No activity in this app handles the Intent. */
public class ActivityNotFoundException extends RuntimeException {
    public ActivityNotFoundException() {
        super();
    }

    public ActivityNotFoundException(String name) {
        super(name);
    }
}
