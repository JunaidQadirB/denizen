package android.view;

import android.graphics.Point;
import android.graphics.Rect;

/** One long-screenshot capture of a scrolling view. */
public class ScrollCaptureSession {
    private final Surface mSurface;
    private final Rect mScrollBounds;
    private final Point mPositionInWindow;

    public ScrollCaptureSession(Surface surface, Rect scrollBounds, Point positionInWindow) {
        mSurface = surface;
        mScrollBounds = scrollBounds;
        mPositionInWindow = positionInWindow;
    }

    public Surface getSurface() { return mSurface; }
    public Rect getScrollBounds() { return mScrollBounds; }
    public Point getPositionInWindow() { return mPositionInWindow; }
}
