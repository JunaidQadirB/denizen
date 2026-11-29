package android.app;

/** Picture-in-picture UI state; a Mac window is never in picture-in-picture. */
public final class PictureInPictureUiState {
    PictureInPictureUiState() {}

    public boolean isStashed() { return false; }
    public boolean isTransitioningToPip() { return false; }
}
