package android.media;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.Set;

/** What is playing: title, artist, artwork and the like, as a media session reports it. */
public final class MediaMetadata implements Parcelable {
    public static final String METADATA_KEY_TITLE = "android.media.metadata.TITLE";
    public static final String METADATA_KEY_ARTIST = "android.media.metadata.ARTIST";
    public static final String METADATA_KEY_DURATION = "android.media.metadata.DURATION";
    public static final String METADATA_KEY_ALBUM = "android.media.metadata.ALBUM";
    public static final String METADATA_KEY_AUTHOR = "android.media.metadata.AUTHOR";
    public static final String METADATA_KEY_WRITER = "android.media.metadata.WRITER";
    public static final String METADATA_KEY_COMPOSER = "android.media.metadata.COMPOSER";
    public static final String METADATA_KEY_COMPILATION = "android.media.metadata.COMPILATION";
    public static final String METADATA_KEY_DATE = "android.media.metadata.DATE";
    public static final String METADATA_KEY_YEAR = "android.media.metadata.YEAR";
    public static final String METADATA_KEY_GENRE = "android.media.metadata.GENRE";
    public static final String METADATA_KEY_TRACK_NUMBER = "android.media.metadata.TRACK_NUMBER";
    public static final String METADATA_KEY_NUM_TRACKS = "android.media.metadata.NUM_TRACKS";
    public static final String METADATA_KEY_DISC_NUMBER = "android.media.metadata.DISC_NUMBER";
    public static final String METADATA_KEY_ALBUM_ARTIST = "android.media.metadata.ALBUM_ARTIST";
    public static final String METADATA_KEY_ART = "android.media.metadata.ART";
    public static final String METADATA_KEY_ART_URI = "android.media.metadata.ART_URI";
    public static final String METADATA_KEY_ALBUM_ART = "android.media.metadata.ALBUM_ART";
    public static final String METADATA_KEY_ALBUM_ART_URI = "android.media.metadata.ALBUM_ART_URI";
    public static final String METADATA_KEY_USER_RATING = "android.media.metadata.USER_RATING";
    public static final String METADATA_KEY_RATING = "android.media.metadata.RATING";
    public static final String METADATA_KEY_DISPLAY_TITLE = "android.media.metadata.DISPLAY_TITLE";
    public static final String METADATA_KEY_DISPLAY_SUBTITLE = "android.media.metadata.DISPLAY_SUBTITLE";
    public static final String METADATA_KEY_DISPLAY_DESCRIPTION = "android.media.metadata.DISPLAY_DESCRIPTION";
    public static final String METADATA_KEY_DISPLAY_ICON = "android.media.metadata.DISPLAY_ICON";
    public static final String METADATA_KEY_DISPLAY_ICON_URI = "android.media.metadata.DISPLAY_ICON_URI";
    public static final String METADATA_KEY_MEDIA_ID = "android.media.metadata.MEDIA_ID";
    public static final String METADATA_KEY_MEDIA_URI = "android.media.metadata.MEDIA_URI";
    public static final String METADATA_KEY_BT_FOLDER_TYPE = "android.media.metadata.BT_FOLDER_TYPE";

    private final java.util.HashMap<String, Object> mBundle;

    private MediaMetadata(java.util.Map<String, Object> bundle) {
        mBundle = new java.util.HashMap<>(bundle);
    }

    public boolean containsKey(String key) { return mBundle.containsKey(key); }

    public CharSequence getText(String key) {
        Object v = mBundle.get(key);
        return v instanceof CharSequence ? (CharSequence) v : null;
    }

    public String getString(String key) {
        CharSequence text = getText(key);
        return text != null ? text.toString() : null;
    }

    public long getLong(String key) { Object v = mBundle.get(key); return v instanceof Long ? (Long) v : 0; }

    public Rating getRating(String key) {
        Object v = mBundle.get(key);
        return v instanceof Rating ? (Rating) v : null;
    }

    public Bitmap getBitmap(String key) {
        Object v = mBundle.get(key);
        return v instanceof Bitmap ? (Bitmap) v : null;
    }

    public int size() { return mBundle.size(); }
    public Set<String> keySet() { return mBundle.keySet(); }

    public MediaDescription getDescription() {
        CharSequence title = getText(METADATA_KEY_DISPLAY_TITLE);
        if (title == null) title = getText(METADATA_KEY_TITLE);
        CharSequence subtitle = getText(METADATA_KEY_DISPLAY_SUBTITLE);
        if (subtitle == null) subtitle = getText(METADATA_KEY_ARTIST);
        Bitmap icon = getBitmap(METADATA_KEY_DISPLAY_ICON);
        if (icon == null) icon = getBitmap(METADATA_KEY_ART);
        if (icon == null) icon = getBitmap(METADATA_KEY_ALBUM_ART);
        return new MediaDescription.Builder()
                .setMediaId(getString(METADATA_KEY_MEDIA_ID))
                .setTitle(title)
                .setSubtitle(subtitle)
                .setDescription(getText(METADATA_KEY_DISPLAY_DESCRIPTION))
                .setIconBitmap(icon)
                .build();
    }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) { dest.writeValue(new java.util.HashMap<>(mBundle)); }

    public static final Creator<MediaMetadata> CREATOR = new Creator<MediaMetadata>() {
        @Override public MediaMetadata createFromParcel(Parcel in) {
            Object b = in.readValue(null);
            return new MediaMetadata(b instanceof java.util.Map ? (java.util.Map<String, Object>) b : new java.util.HashMap<>());
        }
        @Override public MediaMetadata[] newArray(int size) { return new MediaMetadata[size]; }
    };

    public static final class Builder {
        private final java.util.HashMap<String, Object> mBundle;

        public Builder() { mBundle = new java.util.HashMap<>(); }
        public Builder(MediaMetadata source) { mBundle = new java.util.HashMap<>(source.mBundle); }

        public Builder putText(String key, CharSequence value) { mBundle.put(key, value); return this; }
        public Builder putString(String key, String value) { mBundle.put(key, value); return this; }
        public Builder putLong(String key, long value) { mBundle.put(key, value); return this; }
        public Builder putRating(String key, Rating value) { mBundle.put(key, value); return this; }
        public Builder putBitmap(String key, Bitmap value) { mBundle.put(key, value); return this; }
        public MediaMetadata build() { return new MediaMetadata(mBundle); }
    }
}
