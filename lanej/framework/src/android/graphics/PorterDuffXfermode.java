package android.graphics;

/** An Xfermode naming a Porter-Duff mode. */
public class PorterDuffXfermode extends Xfermode {
    final PorterDuff.Mode mMode;

    public PorterDuffXfermode(PorterDuff.Mode mode) {
        mMode = mode;
    }
}
