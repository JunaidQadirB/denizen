package android.text;

import java.util.Locale;

/** Changes text as it is entered into an Editable. */
public interface InputFilter {
    /** Returns the replacement for source[start, end), or null to keep it. */
    CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend);

    /** Limits the text's length. */
    class LengthFilter implements InputFilter {
        private final int mMax;

        public LengthFilter(int max) {
            mMax = max;
        }

        public int getMax() { return mMax; }

        @Override
        public CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend) {
            int keep = mMax - (dest.length() - (dend - dstart));
            if (keep <= 0) return "";
            if (keep >= end - start) return null;
            return source.subSequence(start, start + keep);
        }
    }

    /** Upper-cases entered text. */
    class AllCaps implements InputFilter {
        public AllCaps() {}
        public AllCaps(Locale locale) {}

        @Override
        public CharSequence filter(CharSequence source, int start, int end, Spanned dest, int dstart, int dend) {
            String s = source.subSequence(start, end).toString();
            String upper = s.toUpperCase(Locale.getDefault());
            return upper.equals(s) ? null : upper;
        }
    }
}
