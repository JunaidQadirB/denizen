package android.widget;

import android.view.View;
import android.view.ViewGroup;

/**
 * On-screen zoom buttons that pop over a view on touch. A Mac has a trackpad and scroll wheel
 * for zooming, so the buttons are never shown here: setVisible(true) is accepted and isVisible
 * stays false, and the listener is never called. (Deprecated on Android since API 26.)
 */
@Deprecated
public class ZoomButtonsController {
    private final View mOwnerView;
    private OnZoomListener mListener;
    private boolean mZoomInEnabled = true;
    private boolean mZoomOutEnabled = true;
    private boolean mAutoDismissed = true;
    private FrameLayout mContainer;

    public ZoomButtonsController(View ownerView) {
        mOwnerView = ownerView;
    }

    public void setZoomInEnabled(boolean enabled) { mZoomInEnabled = enabled; }
    public void setZoomOutEnabled(boolean enabled) { mZoomOutEnabled = enabled; }
    public void setZoomSpeed(long speed) {}
    public void setOnZoomListener(OnZoomListener listener) { mListener = listener; }
    public void setFocusable(boolean focusable) {}
    public boolean isAutoDismissed() { return mAutoDismissed; }
    public void setAutoDismissed(boolean autoDismiss) { mAutoDismissed = autoDismiss; }
    public boolean isVisible() { return false; }
    public void setVisible(boolean visible) {}

    /** The (never attached) container the buttons would sit in. */
    public ViewGroup getContainer() {
        if (mContainer == null) mContainer = new FrameLayout(mOwnerView.getContext());
        return mContainer;
    }

    public View getZoomControls() { return getContainer(); }

    public boolean onTouch(View v, android.view.MotionEvent event) { return false; }

    public interface OnZoomListener {
        void onVisibilityChanged(boolean visible);
        void onZoom(boolean zoomIn);
    }
}
