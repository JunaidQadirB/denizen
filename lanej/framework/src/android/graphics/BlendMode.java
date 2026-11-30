package android.graphics;

/** Blend modes (API 29). Drawn through the Porter-Duff mode closest to each. */
public enum BlendMode {
    CLEAR, SRC, DST, SRC_OVER, DST_OVER, SRC_IN, DST_IN, SRC_OUT, DST_OUT, SRC_ATOP, DST_ATOP, XOR,
    PLUS, MODULATE, SCREEN, OVERLAY, DARKEN, LIGHTEN, COLOR_DODGE, COLOR_BURN, HARD_LIGHT, SOFT_LIGHT,
    DIFFERENCE, EXCLUSION, MULTIPLY, HUE, SATURATION, COLOR, LUMINOSITY;

    /** @hide */
    PorterDuff.Mode toPorterDuffMode() {
        switch (this) {
            case CLEAR: return PorterDuff.Mode.CLEAR;
            case SRC: return PorterDuff.Mode.SRC;
            case DST: return PorterDuff.Mode.DST;
            case DST_OVER: return PorterDuff.Mode.DST_OVER;
            case SRC_IN: return PorterDuff.Mode.SRC_IN;
            case DST_IN: return PorterDuff.Mode.DST_IN;
            case SRC_OUT: return PorterDuff.Mode.SRC_OUT;
            case DST_OUT: return PorterDuff.Mode.DST_OUT;
            case SRC_ATOP: return PorterDuff.Mode.SRC_ATOP;
            case DST_ATOP: return PorterDuff.Mode.DST_ATOP;
            case XOR: return PorterDuff.Mode.XOR;
            case PLUS: return PorterDuff.Mode.ADD;
            case MODULATE: case MULTIPLY: return PorterDuff.Mode.MULTIPLY;
            case SCREEN: return PorterDuff.Mode.SCREEN;
            case OVERLAY: return PorterDuff.Mode.OVERLAY;
            case DARKEN: return PorterDuff.Mode.DARKEN;
            case LIGHTEN: return PorterDuff.Mode.LIGHTEN;
            default: return PorterDuff.Mode.SRC_OVER;
        }
    }
}
