package android.content;

/** A token that can start an Intent on another app's behalf. Not supported here yet. */
public class IntentSender {
    /** Sending the intent failed. */
    public static class SendIntentException extends android.util.AndroidException {
        public SendIntentException() {
            super();
        }

        public SendIntentException(String name) {
            super(name);
        }
    }

    private IntentSender() {}
}
