package android.print;

/** What a document to print is: its name, type and page count. */
public final class PrintDocumentInfo {
    public static final int PAGE_COUNT_UNKNOWN = -1;
    public static final int CONTENT_TYPE_UNKNOWN = -1;
    public static final int CONTENT_TYPE_DOCUMENT = 0;
    public static final int CONTENT_TYPE_PHOTO = 1;

    private final String mName;
    private final int mContentType;
    private final int mPageCount;

    PrintDocumentInfo(String name, int contentType, int pageCount) {
        mName = name;
        mContentType = contentType;
        mPageCount = pageCount;
    }

    public String getName() { return mName; }
    public int getContentType() { return mContentType; }
    public int getPageCount() { return mPageCount; }

    public static final class Builder {
        private final String mName;
        private int mContentType = CONTENT_TYPE_UNKNOWN;
        private int mPageCount = PAGE_COUNT_UNKNOWN;

        public Builder(String name) { mName = name; }

        public Builder setContentType(int type) { mContentType = type; return this; }
        public Builder setPageCount(int pageCount) { mPageCount = pageCount; return this; }
        public PrintDocumentInfo build() { return new PrintDocumentInfo(mName, mContentType, mPageCount); }
    }
}
