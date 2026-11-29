package android.text;

/** Told when spans are added to, removed from or moved in a Spannable it is attached to. */
public interface SpanWatcher extends NoCopySpan {
    void onSpanAdded(Spannable text, Object what, int start, int end);
    void onSpanRemoved(Spannable text, Object what, int start, int end);
    void onSpanChanged(Spannable text, Object what, int ostart, int oend, int nstart, int nend);
}
