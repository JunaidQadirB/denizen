package android.print;

/** A range of pages, inclusive. */
public final class PageRange {
    public static final PageRange ALL_PAGES = new PageRange(0, Integer.MAX_VALUE);

    private final int mStart;
    private final int mEnd;

    public PageRange(int start, int end) {
        if (start < 0 || end < start) throw new IllegalArgumentException("bad range " + start + "-" + end);
        mStart = start;
        mEnd = end;
    }

    public int getStart() { return mStart; }
    public int getEnd() { return mEnd; }
}
