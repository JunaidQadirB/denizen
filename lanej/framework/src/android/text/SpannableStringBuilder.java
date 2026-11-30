package android.text;

/** Mutable text with spans; spans move with edits. Input filters run on every change. */
public class SpannableStringBuilder implements Editable {
    private static final InputFilter[] NO_FILTERS = new InputFilter[0];

    private final StringBuilder mText;
    private final SpanSet mSpans = new SpanSet();
    private InputFilter[] mFilters = NO_FILTERS;

    public SpannableStringBuilder() {
        mText = new StringBuilder();
    }

    public SpannableStringBuilder(CharSequence source) {
        this(source, 0, source == null ? 0 : source.length());
    }

    public SpannableStringBuilder(CharSequence source, int start, int end) {
        // append(CharSequence, int, int) copies chars; subSequence would recurse for a builder source.
        mText = new StringBuilder(Math.max(0, end - start));
        if (source != null) mText.append(source, start, end);
        if (source instanceof Spanned) mSpans.copyFrom((Spanned) source, start, end, 0);
    }

    public static SpannableStringBuilder valueOf(CharSequence source) {
        return source instanceof SpannableStringBuilder ? (SpannableStringBuilder) source : new SpannableStringBuilder(source);
    }

    @Override public int length() { return mText.length(); }
    @Override public char charAt(int index) { return mText.charAt(index); }
    @Override public String toString() { return mText.toString(); }
    @Override public void getChars(int start, int end, char[] dest, int destoff) { mText.getChars(start, end, dest, destoff); }

    @Override
    public CharSequence subSequence(int start, int end) {
        return new SpannableStringBuilder(this, start, end);
    }

    @Override
    public SpannableStringBuilder replace(int st, int en, CharSequence source, int start, int end) {
        CharSequence with = source.subSequence(start, end);
        for (InputFilter f : mFilters) {
            CharSequence r = f.filter(with, 0, with.length(), this, st, en);
            if (r != null) with = r;
        }
        mText.replace(st, en, with.toString());
        mSpans.replaced(st, en, with.length());
        if (with instanceof Spanned) mSpans.copyFrom((Spanned) with, 0, with.length(), st);
        return this;
    }

    @Override public SpannableStringBuilder replace(int st, int en, CharSequence text) { return replace(st, en, text, 0, text.length()); }
    @Override public SpannableStringBuilder insert(int where, CharSequence text, int start, int end) { return replace(where, where, text, start, end); }
    @Override public SpannableStringBuilder insert(int where, CharSequence text) { return replace(where, where, text, 0, text.length()); }
    @Override public SpannableStringBuilder delete(int st, int en) { return replace(st, en, "", 0, 0); }
    @Override public SpannableStringBuilder append(CharSequence text) { return replace(length(), length(), text, 0, text.length()); }
    @Override public SpannableStringBuilder append(CharSequence text, int start, int end) { return replace(length(), length(), text, start, end); }
    @Override public SpannableStringBuilder append(char c) { return append(String.valueOf(c)); }

    public SpannableStringBuilder append(CharSequence text, Object what, int flags) {
        int start = length();
        append(text);
        setSpan(what, start, length(), flags);
        return this;
    }

    @Override public void clear() { replace(0, length(), "", 0, 0); }

    @Override
    public void clearSpans() {
        mSpans.what.clear();
        mSpans.range.clear();
    }

    @Override public void setFilters(InputFilter[] filters) { mFilters = filters == null ? NO_FILTERS : filters.clone(); }
    @Override public InputFilter[] getFilters() { return mFilters; }
    @Override public void setSpan(Object what, int start, int end, int flags) { mSpans.set(what, start, end, flags); }
    @Override public void removeSpan(Object what) { mSpans.remove(what); }
    @Override public <T> T[] getSpans(int start, int end, Class<T> type) { return mSpans.get(start, end, type); }
    @Override public int getSpanStart(Object tag) { return mSpans.start(tag); }
    @Override public int getSpanEnd(Object tag) { return mSpans.end(tag); }
    @Override public int getSpanFlags(Object tag) { return mSpans.flags(tag); }
    @Override public int nextSpanTransition(int start, int limit, Class type) { return mSpans.nextTransition(start, limit, type); }
    @Override public boolean equals(Object o) { return o instanceof Spanned && o.toString().equals(toString()); }
    @Override public int hashCode() { return toString().hashCode(); }
}
