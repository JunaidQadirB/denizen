package android.text;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;

/** The spans of a text: what, start, end, flags; kept in insertion order. @hide */
final class SpanSet {
    final List<Object> what = new ArrayList<>();
    final List<int[]> range = new ArrayList<>();  // {start, end, flags}

    void set(Object w, int start, int end, int flags) {
        int i = what.indexOf(w);
        if (i >= 0) {
            range.set(i, new int[] {start, end, flags});
        } else {
            what.add(w);
            range.add(new int[] {start, end, flags});
        }
    }

    void remove(Object w) {
        int i = what.indexOf(w);
        if (i >= 0) {
            what.remove(i);
            range.remove(i);
        }
    }

    @SuppressWarnings("unchecked")
    <T> T[] get(int start, int end, Class<T> type) {
        List<Object> out = new ArrayList<>();
        for (int i = 0; i < what.size(); i++) {
            int[] r = range.get(i);
            Object w = what.get(i);
            if ((type == null || type.isInstance(w)) && r[0] <= end && r[1] >= start
                    && !(r[0] != r[1] && start != end && (r[0] == end || r[1] == start))) {
                out.add(w);
            }
        }
        T[] arr = (T[]) Array.newInstance(type == null ? Object.class : type, out.size());
        return out.toArray(arr);
    }

    int start(Object w) { int i = what.indexOf(w); return i < 0 ? -1 : range.get(i)[0]; }
    int end(Object w) { int i = what.indexOf(w); return i < 0 ? -1 : range.get(i)[1]; }
    int flags(Object w) { int i = what.indexOf(w); return i < 0 ? 0 : range.get(i)[2]; }

    int nextTransition(int start, int limit, Class<?> type) {
        int next = limit;
        for (int i = 0; i < what.size(); i++) {
            if (type != null && !type.isInstance(what.get(i))) continue;
            int[] r = range.get(i);
            if (r[0] > start && r[0] < next) next = r[0];
            if (r[1] > start && r[1] < next) next = r[1];
        }
        return next;
    }

    /**
     * Shifts spans for a replacement of [st, en) by a text of length len. An
     * endpoint sitting exactly at a pure insertion point follows its flag: a
     * POINT moves past the new text, a MARK stays before it (so an
     * EXCLUSIVE_EXCLUSIVE span does not grow when text is typed at its ends).
     */
    void replaced(int st, int en, int len) {
        int delta = len - (en - st);
        for (int i = what.size() - 1; i >= 0; i--) {
            int[] r = range.get(i);
            int flags = r[2];
            r[0] = shift(r[0], st, en, len, delta, ((flags & Spanned.SPAN_POINT_MARK_MASK) >> 4) == 2);
            r[1] = shift(r[1], st, en, len, delta, (flags & 0x0f) == 2);
            if (r[1] < r[0]) r[1] = r[0];
        }
    }

    private static int shift(int p, int st, int en, int len, int delta, boolean point) {
        if (st == en && p == st) return point ? p + len : p;
        if (p >= en) return p + delta;
        if (p > st) return st + Math.min(len, p - st);
        return p;
    }

    void copyFrom(Spanned src, int start, int end, int offset) {
        Object[] spans = src.getSpans(start, end, Object.class);
        for (Object s : spans) {
            int ss = Math.max(start, src.getSpanStart(s)) - start + offset;
            int se = Math.min(end, src.getSpanEnd(s)) - start + offset;
            set(s, ss, se, src.getSpanFlags(s));
        }
    }
}
