package android.media.session;

/** Controls a media session. No sessions exist here; the type is for apps' callbacks. */
public final class MediaController {
    private MediaController() {}

    public abstract static class Callback {
        public Callback() {}

        public void onSessionDestroyed() {}
        public void onSessionEvent(String event, android.os.Bundle extras) {}
        public void onExtrasChanged(android.os.Bundle extras) {}
    }
}
