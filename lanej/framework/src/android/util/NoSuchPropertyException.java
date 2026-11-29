package android.util;

/** No accessor exists for a property. */
public class NoSuchPropertyException extends RuntimeException {
    public NoSuchPropertyException(String s) {
        super(s);
    }
}
