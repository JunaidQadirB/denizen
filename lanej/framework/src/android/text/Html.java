package android.text;

import android.graphics.Typeface;
import android.text.style.StyleSpan;
import android.text.style.URLSpan;
import android.text.style.UnderlineSpan;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * HTML to styled text: b/strong, i/em, u, a href, br, p, div, h1-h6 and
 * character entities; other tags are dropped and their text kept.
 */
public class Html {
    public static final int FROM_HTML_MODE_LEGACY = 0;
    public static final int FROM_HTML_MODE_COMPACT = 63;
    public static final int TO_HTML_PARAGRAPH_LINES_CONSECUTIVE = 0;

    /** Supplies images for img tags. */
    public interface ImageGetter {
        android.graphics.drawable.Drawable getDrawable(String source);
    }

    /** Handles tags Html does not know. */
    public interface TagHandler {
        void handleTag(boolean opening, String tag, Editable output, org.xml.sax.XMLReader xmlReader);
    }

    private Html() {}

    @Deprecated
    public static Spanned fromHtml(String source) { return fromHtml(source, FROM_HTML_MODE_LEGACY, null, null); }
    public static Spanned fromHtml(String source, int flags) { return fromHtml(source, flags, null, null); }
    @Deprecated
    public static Spanned fromHtml(String source, ImageGetter imageGetter, TagHandler tagHandler) { return fromHtml(source, FROM_HTML_MODE_LEGACY, imageGetter, tagHandler); }

    public static Spanned fromHtml(String source, int flags, ImageGetter imageGetter, TagHandler tagHandler) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        Deque<Object[]> open = new ArrayDeque<>();  // {tag, start, href}
        int i = 0;
        String s = source == null ? "" : source;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '<') {
                int close = s.indexOf('>', i);
                if (close < 0) break;
                String tag = s.substring(i + 1, close).trim();
                i = close + 1;
                boolean ending = tag.startsWith("/");
                String name = (ending ? tag.substring(1) : tag).split("[\\s/]")[0].toLowerCase(java.util.Locale.ROOT);
                if (name.equals("br")) {
                    out.append('\n');
                } else if (!ending) {
                    if ((name.equals("p") || name.equals("div") || name.matches("h[1-6]")) && out.length() > 0
                            && out.charAt(out.length() - 1) != '\n') {
                        out.append('\n');
                    }
                    String href = null;
                    int h = tag.indexOf("href=");
                    if (h >= 0) {
                        char q = tag.charAt(h + 5);
                        int end = q == '"' || q == '\'' ? tag.indexOf(q, h + 6) : tag.indexOf(' ', h + 5);
                        href = tag.substring(q == '"' || q == '\'' ? h + 6 : h + 5, end < 0 ? tag.length() : end);
                    }
                    if (!tag.endsWith("/")) open.push(new Object[] {name, out.length(), href});
                } else {
                    for (Object[] o : open) {
                        if (o[0].equals(name)) {
                            open.remove(o);
                            apply(out, name, (Integer) o[1], (String) o[2]);
                            break;
                        }
                    }
                    if (name.equals("p") || name.equals("div") || name.matches("h[1-6]")) out.append('\n');
                }
            } else if (c == '&') {
                int semi = s.indexOf(';', i);
                if (semi > i && semi - i < 10) {
                    out.append(entity(s.substring(i + 1, semi)));
                    i = semi + 1;
                } else {
                    out.append(c);
                    i++;
                }
            } else if (Character.isWhitespace(c)) {
                if (out.length() > 0 && !Character.isWhitespace(out.charAt(out.length() - 1))) out.append(' ');
                i++;
            } else {
                out.append(c);
                i++;
            }
        }
        while (out.length() > 0 && Character.isWhitespace(out.charAt(out.length() - 1))) out.delete(out.length() - 1, out.length());
        return out;
    }

    private static void apply(SpannableStringBuilder out, String name, int start, String href) {
        int end = out.length();
        if (start >= end) return;
        switch (name) {
            case "b": case "strong": out.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); break;
            case "i": case "em": case "cite": case "dfn": out.setSpan(new StyleSpan(Typeface.ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); break;
            case "u": out.setSpan(new UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); break;
            case "a": if (href != null) out.setSpan(new URLSpan(href), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); break;
            default: if (name.matches("h[1-6]")) out.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static String entity(String e) {
        switch (e) {
            case "amp": return "&";
            case "lt": return "<";
            case "gt": return ">";
            case "quot": return "\"";
            case "apos": return "'";
            case "nbsp": return " ";
            case "copy": return "©";
            default:
                try {
                    if (e.startsWith("#x")) return new String(Character.toChars(Integer.parseInt(e.substring(2), 16)));
                    if (e.startsWith("#")) return new String(Character.toChars(Integer.parseInt(e.substring(1))));
                } catch (NumberFormatException ignored) {
                    // Not a numeric entity: keep it as written.
                }
                return "&" + e + ";";
        }
    }

    public static String escapeHtml(CharSequence text) { return TextUtils.htmlEncode(text.toString()); }
    public static String toHtml(Spanned text) { return escapeHtml(text); }
    public static String toHtml(Spanned text, int option) { return escapeHtml(text); }
}
