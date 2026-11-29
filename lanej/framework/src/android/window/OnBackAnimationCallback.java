package android.window;

/** An OnBackInvokedCallback that also follows the back gesture as it happens. */
public interface OnBackAnimationCallback extends OnBackInvokedCallback {
    default void onBackStarted(BackEvent backEvent) {}
    default void onBackProgressed(BackEvent backEvent) {}
    default void onBackCancelled() {}
}
