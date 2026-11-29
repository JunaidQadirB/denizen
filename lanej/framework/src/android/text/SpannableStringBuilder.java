package android.text;

/** Editable text backed by a StringBuilder (no spans yet). */
public class SpannableStringBuilder implements Editable {
    private final StringBuilder text;

    public SpannableStringBuilder() {
        text = new StringBuilder();
    }

    public SpannableStringBuilder(CharSequence source) {
        text = new StringBuilder(source == null ? "" : source);
    }

    @Override public int length() { return text.length(); }
    @Override public char charAt(int index) { return text.charAt(index); }
    @Override public CharSequence subSequence(int start, int end) { return text.substring(start, end); }
    @Override public String toString() { return text.toString(); }

    @Override
    public Editable replace(int st, int en, CharSequence tb) {
        text.replace(st, en, tb.toString());
        return this;
    }

    @Override
    public Editable insert(int where, CharSequence tb) {
        text.insert(where, tb);
        return this;
    }

    @Override
    public Editable delete(int st, int en) {
        text.delete(st, en);
        return this;
    }

    @Override
    public Editable append(CharSequence tb) {
        text.append(tb);
        return this;
    }

    @Override
    public Editable append(CharSequence tb, int start, int end) {
        text.append(tb, start, end);
        return this;
    }

    @Override
    public Editable append(char c) {
        text.append(c);
        return this;
    }

    @Override
    public void clear() {
        text.setLength(0);
    }
}
