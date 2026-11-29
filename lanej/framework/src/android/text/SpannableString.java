package android.text;

/** Immutable text with changeable spans. */
public class SpannableString implements Spannable, GetChars {
    private final String mText;
    private final SpanSet mSpans = new SpanSet();

    public SpannableString(CharSequence source) {
        mText = source.toString();
        if (source instanceof Spanned) mSpans.copyFrom((Spanned) source, 0, source.length(), 0);
    }

    public static SpannableString valueOf(CharSequence source) {
        return source instanceof SpannableString ? (SpannableString) source : new SpannableString(source);
    }

    @Override public int length() { return mText.length(); }
    @Override public char charAt(int index) { return mText.charAt(index); }
    @Override public CharSequence subSequence(int start, int end) {
        SpannableString s = new SpannableString(mText.substring(start, end));
        s.mSpans.copyFrom(this, start, end, 0);
        return s;
    }
    @Override public String toString() { return mText; }
    @Override public void getChars(int start, int end, char[] dest, int destoff) { mText.getChars(start, end, dest, destoff); }
    @Override public void setSpan(Object what, int start, int end, int flags) { mSpans.set(what, start, end, flags); }
    @Override public void removeSpan(Object what) { mSpans.remove(what); }
    @Override public <T> T[] getSpans(int start, int end, Class<T> type) { return mSpans.get(start, end, type); }
    @Override public int getSpanStart(Object tag) { return mSpans.start(tag); }
    @Override public int getSpanEnd(Object tag) { return mSpans.end(tag); }
    @Override public int getSpanFlags(Object tag) { return mSpans.flags(tag); }
    @Override public int nextSpanTransition(int start, int limit, Class type) { return mSpans.nextTransition(start, limit, type); }
    @Override public boolean equals(Object o) { return o instanceof Spanned && o.toString().equals(mText); }
    @Override public int hashCode() { return mText.hashCode(); }
}
