package android.view;

/** Access to the content: URIs a drop carries. Drops come from this app only here, so it needs none. */
public final class DragAndDropPermissions {
    DragAndDropPermissions() {}

    public void release() {}

    /** @hide */
    public static DragAndDropPermissions empty() { return new DragAndDropPermissions(); }
}
