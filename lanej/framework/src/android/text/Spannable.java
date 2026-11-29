package android.text;

/** Text whose spans can be changed. */
public interface Spannable extends Spanned {
    void setSpan(Object what, int start, int end, int flags);
    void removeSpan(Object what);

    /** Makes Spannables (TextView.setSpannableFactory). */
    class Factory {
        private static final Factory INSTANCE = new Factory();

        public static Factory getInstance() { return INSTANCE; }

        public Spannable newSpannable(CharSequence source) { return new SpannableString(source); }
    }
}
