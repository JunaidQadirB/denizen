package android.view;

import android.graphics.Rect;

/**
 * Gives a view's touches in a larger area (bounds, in the parent's coordinates) to that view,
 * usually to enlarge a small target. The area grows by the touch slop once a touch has started.
 */
public class TouchDelegate {
    public static final int ABOVE = 1;
    public static final int BELOW = 2;
    public static final int TO_LEFT = 4;
    public static final int TO_RIGHT = 8;

    private final View mDelegateView;
    private final Rect mBounds;
    private final Rect mSlopBounds;
    private boolean mDelegateTargeted;
    private final int mSlop;

    public TouchDelegate(Rect bounds, View delegateView) {
        mBounds = bounds;
        mSlop = ViewConfiguration.get(delegateView.getContext()).getScaledTouchSlop();
        mSlopBounds = new Rect(bounds);
        mSlopBounds.inset(-mSlop, -mSlop);
        mDelegateView = delegateView;
    }

    /** From the parent's onTouchEvent: whether the delegate took the event. */
    public boolean onTouchEvent(MotionEvent event) {
        int x = (int) event.getX();
        int y = (int) event.getY();
        boolean sendToDelegate = false;
        boolean hit = true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDelegateTargeted = mBounds.contains(x, y);
                sendToDelegate = mDelegateTargeted;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_MOVE:
                sendToDelegate = mDelegateTargeted;
                if (sendToDelegate && !mSlopBounds.contains(x, y)) hit = false;
                break;
            case MotionEvent.ACTION_CANCEL:
                sendToDelegate = mDelegateTargeted;
                mDelegateTargeted = false;
                break;
            default:
                break;
        }
        if (!sendToDelegate) return false;
        MotionEvent forwarded = MotionEvent.obtain(event);
        if (hit) {
            forwarded.setLocation(mDelegateView.getWidth() / 2f, mDelegateView.getHeight() / 2f);
        } else {
            // Outside the slop: put the event outside the view, so it cancels a press there.
            int slop = mSlop;
            forwarded.setLocation(-(slop * 2), -(slop * 2));
        }
        boolean handled = mDelegateView.dispatchTouchEvent(forwarded);
        forwarded.recycle();
        return handled;
    }

    public boolean onTouchExplorationHoverEvent(MotionEvent event) { return false; }
}
