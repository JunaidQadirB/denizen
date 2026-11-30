package android.app;

/** Picture-in-picture settings (a Mac window has no picture-in-picture mode here). */
public final class PictureInPictureParams implements android.os.Parcelable {
    private PictureInPictureParams() {}

    public static class Builder {
        public Builder() {}
        public Builder setAspectRatio(android.util.Rational aspectRatio) { return this; }
        public Builder setActions(java.util.List<RemoteAction> actions) { return this; }
        public Builder setSourceRectHint(android.graphics.Rect launchBounds) { return this; }
        public Builder setAutoEnterEnabled(boolean autoEnterEnabled) { return this; }
        public Builder setSeamlessResizeEnabled(boolean seamlessResizeEnabled) { return this; }
        public PictureInPictureParams build() { return new PictureInPictureParams(); }
    }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel out, int flags) {}
}
