package android.graphics;

/** Porter-Duff compositing modes (tint modes and color filters name them). */
public class PorterDuff {
    /** A compositing rule. */
    public enum Mode {
        CLEAR, SRC, DST, SRC_OVER, DST_OVER, SRC_IN, DST_IN, SRC_OUT, DST_OUT, SRC_ATOP, DST_ATOP,
        XOR, DARKEN, LIGHTEN, MULTIPLY, SCREEN, ADD, OVERLAY
    }
}
