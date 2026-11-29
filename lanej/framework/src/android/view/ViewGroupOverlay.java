package android.view;

/** A ViewOverlay that can also hold views (they are drawn with their own bounds). */
public class ViewGroupOverlay extends ViewOverlay {
    ViewGroupOverlay(View host) {
        super(host);
    }

    public void add(View view) {}
    public void remove(View view) {}
}
