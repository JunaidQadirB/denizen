package android.util;

import android.content.res.Attrs;
import java.util.ArrayList;
import java.util.List;

/** Drawable state sets: attribute IDs, negative when the state must be absent. */
public class StateSet {
    public static final int[] WILD_CARD = new int[0];
    public static final int[] NOTHING = new int[] {0};

    private StateSet() {}

    /** The first newSize entries of states (a state array is sized ahead of what it holds). */
    public static int[] trimStateSet(int[] states, int newSize) {
        if (states.length == newSize) return states;
        int[] trimmed = new int[newSize];
        System.arraycopy(states, 0, trimmed, 0, newSize);
        return trimmed;
    }

    public static boolean isWildCard(int[] stateSetOrSpec) {
        return stateSetOrSpec.length == 0 || stateSetOrSpec[0] == 0;
    }

    /** Whether every state in spec holds in stateSet (negative entries must be absent). */
    public static boolean stateSetMatches(int[] spec, int[] stateSet) {
        for (int s : spec) {
            if (s == 0) {
                return true;
            }
            boolean want = s > 0;
            int state = want ? s : -s;
            boolean present = false;
            if (stateSet != null) {
                for (int x : stateSet) {
                    if (x == state) {
                        present = true;
                        break;
                    }
                }
            }
            if (present != want) {
                return false;
            }
        }
        return true;
    }

    /** The state_* attributes of the current element as a spec. */
    public static int[] extractStateSet(AttributeSet attrs) {
        List<Integer> states = new ArrayList<>();
        for (int i = 0; i < attrs.getAttributeCount(); i++) {
            int res = attrs.getAttributeNameResource(i);
            if (isStateAttr(res)) {
                boolean on = "true".equals(attrs.getAttributeValue(i));
                states.add(on ? res : -res);
            }
        }
        int[] out = new int[states.size()];
        for (int i = 0; i < out.length; i++) out[i] = states.get(i);
        return out;
    }

    private static boolean isStateAttr(int res) {
        return res == Attrs.state_pressed || res == Attrs.state_enabled
                || res == Attrs.state_focused || res == Attrs.state_checked
                || res == Attrs.state_activated || res == Attrs.state_window_focused
                || res == Attrs.state_selected;
    }
}
