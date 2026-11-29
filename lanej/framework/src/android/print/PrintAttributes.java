package android.print;

/** Paper size, resolution and colour mode for a print job. */
public final class PrintAttributes {
    private final MediaSize mMediaSize;

    PrintAttributes(MediaSize mediaSize) { mMediaSize = mediaSize; }

    public MediaSize getMediaSize() { return mMediaSize; }

    /** A paper size, in mils (thousandths of an inch). */
    public static final class MediaSize {
        public static final MediaSize ISO_A4 = new MediaSize("ISO_A4", 8270, 11690);
        public static final MediaSize NA_LETTER = new MediaSize("NA_LETTER", 8500, 11000);

        private final String mId;
        private final int mWidthMils;
        private final int mHeightMils;

        public MediaSize(String id, String label, int widthMils, int heightMils) { this(id, widthMils, heightMils); }

        private MediaSize(String id, int widthMils, int heightMils) {
            mId = id;
            mWidthMils = widthMils;
            mHeightMils = heightMils;
        }

        public String getId() { return mId; }
        public int getWidthMils() { return mWidthMils; }
        public int getHeightMils() { return mHeightMils; }
    }

    public static final class Builder {
        private MediaSize mMediaSize = MediaSize.NA_LETTER;

        public Builder() {}

        public Builder setMediaSize(MediaSize mediaSize) { mMediaSize = mediaSize; return this; }
        public PrintAttributes build() { return new PrintAttributes(mMediaSize); }
    }
}
