package android.app;

import android.graphics.Color;

/** A wallpaper's main colours. No wallpaper exists here, so WallpaperManager never returns one. */
public final class WallpaperColors implements android.os.Parcelable {
    public static final int HINT_SUPPORTS_DARK_TEXT = 1 << 0;
    public static final int HINT_SUPPORTS_DARK_THEME = 1 << 1;

    private final Color mPrimary;
    private final Color mSecondary;
    private final Color mTertiary;
    private final int mHints;

    public WallpaperColors(Color primaryColor, Color secondaryColor, Color tertiaryColor) {
        this(primaryColor, secondaryColor, tertiaryColor, 0);
    }

    public WallpaperColors(Color primaryColor, Color secondaryColor, Color tertiaryColor, int colorHints) {
        if (primaryColor == null) throw new IllegalArgumentException("Primary color should never be null.");
        mPrimary = primaryColor;
        mSecondary = secondaryColor;
        mTertiary = tertiaryColor;
        mHints = colorHints;
    }

    public Color getPrimaryColor() { return mPrimary; }
    public Color getSecondaryColor() { return mSecondary; }
    public Color getTertiaryColor() { return mTertiary; }
    public int getColorHints() { return mHints; }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeValue(this); }

    public static final Creator<WallpaperColors> CREATOR = new Creator<WallpaperColors>() {
        @Override public WallpaperColors createFromParcel(android.os.Parcel in) { return (WallpaperColors) in.readValue(null); }
        @Override public WallpaperColors[] newArray(int size) { return new WallpaperColors[size]; }
    };
}
