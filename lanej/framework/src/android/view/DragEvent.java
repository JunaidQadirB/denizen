package android.view;

/** A drag-and-drop event (drag and drop is not supported yet). */
public class DragEvent {
    public static final int ACTION_DRAG_STARTED = 1;
    public static final int ACTION_DROP = 3;
    public static final int ACTION_DRAG_ENDED = 4;

    private DragEvent() {}

    public int getAction() { return 0; }
    public float getX() { return 0; }
    public float getY() { return 0; }
}
