package android.webkit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The JSON the JavaScript bridge passes: parsing a call's arguments (objects to maps, arrays
 * to lists, numbers to Double), writing a method's result, and converting a value to a Java
 * parameter type as Android's bridge does (numbers to int, long, double...; strings; booleans).
 */
final class Json {
    private final String mText;
    private int mPos;

    private Json(String text) {
        mText = text;
    }

    static Object parse(String text) {
        Json j = new Json(text);
        Object v = j.value();
        j.space();
        if (j.mPos != text.length()) throw j.error("trailing text");
        return v;
    }

    private IllegalArgumentException error(String what) {
        return new IllegalArgumentException(what + " at " + mPos + " in " + mText);
    }

    private void space() {
        while (mPos < mText.length() && Character.isWhitespace(mText.charAt(mPos))) mPos++;
    }

    private Object value() {
        space();
        if (mPos >= mText.length()) throw error("end of input");
        char c = mText.charAt(mPos);
        switch (c) {
            case '{': return object();
            case '[': return array();
            case '"': return string();
            case 't': return literal("true", Boolean.TRUE);
            case 'f': return literal("false", Boolean.FALSE);
            case 'n': return literal("null", null);
            default: return number();
        }
    }

    private Object literal(String word, Object v) {
        if (!mText.startsWith(word, mPos)) throw error("bad literal");
        mPos += word.length();
        return v;
    }

    private Map<String, Object> object() {
        Map<String, Object> m = new LinkedHashMap<>();
        mPos++;
        space();
        if (mText.charAt(mPos) == '}') {
            mPos++;
            return m;
        }
        while (true) {
            space();
            String key = string();
            space();
            if (mText.charAt(mPos++) != ':') throw error("expected ':'");
            m.put(key, value());
            space();
            char c = mText.charAt(mPos++);
            if (c == '}') return m;
            if (c != ',') throw error("expected ',' or '}'");
        }
    }

    private List<Object> array() {
        List<Object> list = new ArrayList<>();
        mPos++;
        space();
        if (mText.charAt(mPos) == ']') {
            mPos++;
            return list;
        }
        while (true) {
            list.add(value());
            space();
            char c = mText.charAt(mPos++);
            if (c == ']') return list;
            if (c != ',') throw error("expected ',' or ']'");
        }
    }

    private String string() {
        if (mText.charAt(mPos) != '"') throw error("expected a string");
        mPos++;
        StringBuilder sb = new StringBuilder();
        while (true) {
            char c = mText.charAt(mPos++);
            if (c == '"') return sb.toString();
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            char e = mText.charAt(mPos++);
            switch (e) {
                case 'n': sb.append('\n'); break;
                case 't': sb.append('\t'); break;
                case 'r': sb.append('\r'); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'u':
                    sb.append((char) Integer.parseInt(mText.substring(mPos, mPos + 4), 16));
                    mPos += 4;
                    break;
                default: sb.append(e); break;  // \" \\ \/
            }
        }
    }

    private Double number() {
        int start = mPos;
        while (mPos < mText.length() && "+-0123456789.eE".indexOf(mText.charAt(mPos)) >= 0) mPos++;
        if (start == mPos) throw error("unexpected character");
        return Double.valueOf(mText.substring(start, mPos));
    }

    /** A JavaScript string literal for s. */
    static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case ' ': sb.append("\\u2028"); break;
                case ' ': sb.append("\\u2029"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    /** JSON for a Java method's result: numbers and booleans as such, else a string, or null. */
    static String of(Object v) {
        if (v == null) return "null";
        if (v instanceof Boolean || v instanceof Integer || v instanceof Long || v instanceof Short
                || v instanceof Byte) {
            return v.toString();
        }
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            return Double.isNaN(d) || Double.isInfinite(d) ? "null" : v.toString();
        }
        return quote(v.toString());
    }

    /** A JSON value as an argument of type t. */
    static Object toJava(Object v, Class<?> t) {
        if (t == String.class) return v == null ? null : v instanceof Double && (Double) v == Math.rint((Double) v)
                ? String.valueOf(((Double) v).longValue()) : String.valueOf(v);
        if (t == boolean.class || t == Boolean.class) return v instanceof Boolean ? v : Boolean.FALSE;
        double d = v instanceof Double ? (Double) v : 0;
        if (t == int.class || t == Integer.class) return (int) d;
        if (t == long.class || t == Long.class) return (long) d;
        if (t == double.class || t == Double.class) return d;
        if (t == float.class || t == Float.class) return (float) d;
        if (t == short.class || t == Short.class) return (short) d;
        if (t == byte.class || t == Byte.class) return (byte) d;
        if (t == char.class || t == Character.class) return (char) d;
        return null;  // objects other than strings do not cross the bridge, as on Android
    }
}
