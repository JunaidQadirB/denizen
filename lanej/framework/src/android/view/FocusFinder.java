package android.view;

import android.graphics.Rect;
import java.util.ArrayList;

/**
 * Finds the view focus moves to from another. Forward and backward follow the
 * order of the focusable views in the tree. The four arrow directions pick the
 * nearest focusable view on that side, scored as Android does: 13 x (distance
 * along the direction)^2 + (distance across it)^2.
 */
public class FocusFinder {
    private static final FocusFinder INSTANCE = new FocusFinder();

    private final Rect mFocusedRect = new Rect();
    private final Rect mCandidateRect = new Rect();

    private FocusFinder() {}

    public static FocusFinder getInstance() {
        return INSTANCE;
    }

    public final View findNextFocus(ViewGroup root, View focused, int direction) {
        ArrayList<View> focusables = new ArrayList<>();
        root.addFocusables(focusables, direction);
        if (focused != null) {
            focused.getDrawingRect(mFocusedRect);
            root.offsetDescendantRectToMyCoords(focused, mFocusedRect);
        } else {
            startRect(root, direction, mFocusedRect);
        }
        return find(root, focused, mFocusedRect, direction, focusables);
    }

    public View findNextFocusFromRect(ViewGroup root, Rect focusedRect, int direction) {
        ArrayList<View> focusables = new ArrayList<>();
        root.addFocusables(focusables, direction);
        mFocusedRect.set(focusedRect);
        return find(root, null, mFocusedRect, direction, focusables);
    }

    /** With nothing focused, search from just outside the root's edge facing the direction. */
    private static void startRect(ViewGroup root, int direction, Rect out) {
        root.getDrawingRect(out);
        switch (direction) {
            case View.FOCUS_RIGHT:
            case View.FOCUS_DOWN:
            case View.FOCUS_FORWARD:
                out.set(out.left, out.top, out.left, out.top);  // the top-left corner
                out.offset(-1, -1);
                break;
            default:
                out.set(out.right, out.bottom, out.right, out.bottom);  // the bottom-right corner
                out.offset(1, 1);
                break;
        }
    }

    private View find(ViewGroup root, View focused, Rect focusedRect, int direction, ArrayList<View> focusables) {
        focusables.remove(focused);
        if (focusables.isEmpty()) return null;
        switch (direction) {
            case View.FOCUS_FORWARD:
            case View.FOCUS_BACKWARD: {
                ArrayList<View> all = new ArrayList<>();
                root.addFocusables(all, direction);
                int i = focused == null ? -1 : all.indexOf(focused);
                if (direction == View.FOCUS_FORWARD) {
                    return i + 1 < all.size() ? all.get(i + 1) : null;
                }
                if (i < 0) return all.get(all.size() - 1);
                return i > 0 ? all.get(i - 1) : null;
            }
            case View.FOCUS_UP:
            case View.FOCUS_DOWN:
            case View.FOCUS_LEFT:
            case View.FOCUS_RIGHT:
                return nearest(root, focusedRect, direction, focusables);
            default:
                throw new IllegalArgumentException("Unknown direction: " + direction);
        }
    }

    private View nearest(ViewGroup root, Rect from, int direction, ArrayList<View> focusables) {
        View best = null;
        long bestScore = Long.MAX_VALUE;
        for (View v : focusables) {
            v.getDrawingRect(mCandidateRect);
            root.offsetDescendantRectToMyCoords(v, mCandidateRect);
            if (!isCandidate(from, mCandidateRect, direction)) continue;
            long major = majorDistance(from, mCandidateRect, direction);
            long minor = minorDistance(from, mCandidateRect, direction);
            long score = 13 * major * major + minor * minor;
            if (score < bestScore) {
                bestScore = score;
                best = v;
            }
        }
        return best;
    }

    /** Whether {@code dest} lies on the {@code direction} side of {@code src}. */
    private static boolean isCandidate(Rect src, Rect dest, int direction) {
        switch (direction) {
            case View.FOCUS_LEFT:
                return (src.right > dest.right || src.left >= dest.right) && src.left > dest.left;
            case View.FOCUS_RIGHT:
                return (src.left < dest.left || src.right <= dest.left) && src.right < dest.right;
            case View.FOCUS_UP:
                return (src.bottom > dest.bottom || src.top >= dest.bottom) && src.top > dest.top;
            default:  // FOCUS_DOWN
                return (src.top < dest.top || src.bottom <= dest.top) && src.bottom < dest.bottom;
        }
    }

    private static long majorDistance(Rect src, Rect dest, int direction) {
        switch (direction) {
            case View.FOCUS_LEFT: return Math.max(0, src.left - dest.right);
            case View.FOCUS_RIGHT: return Math.max(0, dest.left - src.right);
            case View.FOCUS_UP: return Math.max(0, src.top - dest.bottom);
            default: return Math.max(0, dest.top - src.bottom);
        }
    }

    /** Distance between the centres across the direction of travel. */
    private static long minorDistance(Rect src, Rect dest, int direction) {
        if (direction == View.FOCUS_LEFT || direction == View.FOCUS_RIGHT) {
            return Math.abs((src.top + src.height() / 2) - (dest.top + dest.height() / 2));
        }
        return Math.abs((src.left + src.width() / 2) - (dest.left + dest.width() / 2));
    }
}
