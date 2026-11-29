package android.text;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Iterator;
import java.util.Locale;
import java.util.regex.Pattern;

/** Text helpers commonly used by apps and AndroidX. */
public class TextUtils {
    public static final int CAP_MODE_CHARACTERS = 0x1000;
    public static final int CAP_MODE_WORDS = 0x2000;
    public static final int CAP_MODE_SENTENCES = 0x4000;

    /** Where to put an ellipsis in text that does not fit. */
    public enum TruncateAt { START, MIDDLE, END, MARQUEE, END_SMALL }

    /** Splits strings for TextUtils.SimpleStringSplitter. */
    public interface StringSplitter extends Iterable<String> {
        void setString(String string);
    }

    /** Splits on one character. */
    public static class SimpleStringSplitter implements StringSplitter, Iterator<String> {
        private final char mDelimiter;
        private String mString;
        private int mPosition;
        private int mLength;

        public SimpleStringSplitter(char delimiter) {
            mDelimiter = delimiter;
        }

        @Override public void setString(String string) { mString = string; mPosition = 0; mLength = string.length(); }
        @Override public Iterator<String> iterator() { return this; }
        @Override public boolean hasNext() { return mPosition < mLength; }

        @Override
        public String next() {
            int end = mString.indexOf(mDelimiter, mPosition);
            if (end == -1) end = mLength;
            String s = mString.substring(mPosition, end);
            mPosition = end + 1;
            return s;
        }
    }

    public static final Parcelable.Creator<CharSequence> CHAR_SEQUENCE_CREATOR = new Parcelable.Creator<CharSequence>() {
        @Override public CharSequence createFromParcel(Parcel p) { return p.readCharSequence(); }
        @Override public CharSequence[] newArray(int size) { return new CharSequence[size]; }
    };

    private TextUtils() {}

    public static boolean isEmpty(CharSequence str) { return str == null || str.length() == 0; }
    /** @hide */
    public static String emptyIfNull(String str) { return str == null ? "" : str; }
    public static int getTrimmedLength(CharSequence s) { return s.toString().trim().length(); }
    public static String substring(CharSequence source, int start, int end) { return source.subSequence(start, end).toString(); }
    public static boolean isGraphic(CharSequence str) { return !str.toString().trim().isEmpty(); }

    public static boolean equals(CharSequence a, CharSequence b) {
        if (a == b) return true;
        if (a == null || b == null || a.length() != b.length()) return false;
        return a.toString().equals(b.toString());
    }

    public static boolean isDigitsOnly(CharSequence str) {
        for (int i = 0; i < str.length(); i++) if (!Character.isDigit(str.charAt(i))) return false;
        return true;
    }

    public static int indexOf(CharSequence s, char ch) { return s.toString().indexOf(ch); }
    public static int indexOf(CharSequence s, char ch, int start) { return s.toString().indexOf(ch, start); }
    public static int indexOf(CharSequence s, char ch, int start, int end) {
        int i = s.toString().indexOf(ch, start);
        return i < end ? i : -1;
    }
    public static int indexOf(CharSequence s, CharSequence needle) { return s.toString().indexOf(needle.toString()); }
    public static int lastIndexOf(CharSequence s, char ch) { return s.toString().lastIndexOf(ch); }

    public static String join(CharSequence delimiter, Iterable<?> tokens) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Object t : tokens) {
            if (!first) sb.append(delimiter);
            sb.append(t);
            first = false;
        }
        return sb.toString();
    }

    public static String join(CharSequence delimiter, Object[] tokens) { return join(delimiter, java.util.Arrays.asList(tokens)); }
    public static String[] split(String text, String expression) { return text.isEmpty() ? new String[0] : text.split(expression, -1); }
    public static String[] split(String text, Pattern pattern) { return text.isEmpty() ? new String[0] : pattern.split(text, -1); }

    public static CharSequence concat(CharSequence... text) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (CharSequence t : text) if (t != null) sb.append(t);
        return text.length > 0 && !(text[0] instanceof Spanned) ? sb.toString() : sb;
    }

    public static String htmlEncode(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '&': sb.append("&amp;"); break;
                case '\'': sb.append("&#39;"); break;
                case '"': sb.append("&quot;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    public static CharSequence stringOrSpannedString(CharSequence source) {
        if (source == null) return null;
        return source instanceof Spanned ? new SpannedString(source) : source.toString();
    }

    public static int getLayoutDirectionFromLocale(Locale locale) { return 0; }
    public static int getCapsMode(CharSequence cs, int off, int reqModes) { return 0; }
    public static void writeToParcel(CharSequence cs, Parcel p, int parcelableFlags) { p.writeCharSequence(cs); }
    public static void copySpansFrom(Spanned source, int start, int end, Class kind, Spannable dest, int destoff) {
        for (Object s : source.getSpans(start, end, kind == null ? Object.class : kind)) {
            dest.setSpan(s, Math.max(start, source.getSpanStart(s)) - start + destoff,
                    Math.min(end, source.getSpanEnd(s)) - start + destoff, source.getSpanFlags(s));
        }
    }

    /** text shortened with an ellipsis to fit avail pixels in paint. */
    public static CharSequence ellipsize(CharSequence text, TextPaint paint, float avail, TruncateAt where) {
        String s = text.toString();
        if (paint.measureText(s) <= avail) return text;
        String ell = "…";
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            String cand = where == TruncateAt.START ? ell + s.substring(s.length() - mid) : s.substring(0, mid) + ell;
            if (paint.measureText(cand) <= avail) lo = mid;
            else hi = mid - 1;
        }
        return where == TruncateAt.START ? ell + s.substring(s.length() - lo) : s.substring(0, lo) + ell;
    }
}
