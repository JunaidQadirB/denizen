package android.view;

/** A notch; Mac windows have none. */
public final class DisplayCutout {
    private DisplayCutout() {}

    public int getSafeInsetTop() { return 0; }
    public int getSafeInsetBottom() { return 0; }
    public int getSafeInsetLeft() { return 0; }
    public int getSafeInsetRight() { return 0; }
}
