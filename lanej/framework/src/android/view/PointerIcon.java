package android.view;

import android.content.Context;

/** A mouse pointer shape. */
public final class PointerIcon {
    public static final int TYPE_NULL = 0;
    public static final int TYPE_ARROW = 1000;
    public static final int TYPE_HAND = 1002;
    public static final int TYPE_TEXT = 1008;

    private final int mType;

    private PointerIcon(int type) {
        mType = type;
    }

    public static PointerIcon getSystemIcon(Context context, int type) { return new PointerIcon(type); }
    public static PointerIcon load(android.content.res.Resources resources, int resourceId) { return new PointerIcon(TYPE_ARROW); }
    public static PointerIcon create(android.graphics.Bitmap bitmap, float hotSpotX, float hotSpotY) { return new PointerIcon(TYPE_ARROW); }

    /** @hide */
    public int getType() { return mType; }
}
