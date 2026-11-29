package android.view;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;

/**
 * Turns a stream of motion events into gestures: down, show-press, single tap,
 * long press, scroll, fling and double tap, with Android's timeouts and slops
 * (ViewConfiguration). Feed it every event from onTouchEvent or an
 * OnTouchListener. One pointer.
 */
public class GestureDetector {
    public interface OnGestureListener {
        boolean onDown(MotionEvent e);
        void onShowPress(MotionEvent e);
        boolean onSingleTapUp(MotionEvent e);
        boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY);
        void onLongPress(MotionEvent e);
        boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY);
    }

    public interface OnDoubleTapListener {
        boolean onSingleTapConfirmed(MotionEvent e);
        boolean onDoubleTap(MotionEvent e);
        boolean onDoubleTapEvent(MotionEvent e);
    }

    public interface OnContextClickListener {
        boolean onContextClick(MotionEvent e);
    }

    public static class SimpleOnGestureListener
            implements OnGestureListener, OnDoubleTapListener, OnContextClickListener {
        public boolean onSingleTapUp(MotionEvent e) { return false; }
        public void onLongPress(MotionEvent e) {}
        public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) { return false; }
        public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) { return false; }
        public void onShowPress(MotionEvent e) {}
        public boolean onDown(MotionEvent e) { return false; }
        public boolean onDoubleTap(MotionEvent e) { return false; }
        public boolean onDoubleTapEvent(MotionEvent e) { return false; }
        public boolean onSingleTapConfirmed(MotionEvent e) { return false; }
        public boolean onContextClick(MotionEvent e) { return false; }
    }

    private static final int SHOW_PRESS = 1;
    private static final int LONG_PRESS = 2;
    private static final int TAP = 3;
    private static final int DOUBLE_TAP_MIN_TIME = 40;

    private final OnGestureListener mListener;
    private OnDoubleTapListener mDoubleTapListener;
    private OnContextClickListener mContextClickListener;
    private final Handler mHandler;

    private final int mTouchSlopSquare;
    private final int mDoubleTapTouchSlopSquare;
    private final int mDoubleTapSlopSquare;
    private final int mMinimumFlingVelocity;
    private final int mMaximumFlingVelocity;

    private boolean mIsLongpressEnabled = true;
    private boolean mStillDown;
    private boolean mDeferConfirmSingleTap;
    private boolean mInLongPress;
    private boolean mAlwaysInTapRegion;
    private boolean mAlwaysInBiggerTapRegion;
    private boolean mIgnoreNextUpEvent;
    private boolean mIsDoubleTapping;
    private MotionEvent mCurrentDownEvent;
    private MotionEvent mPreviousUpEvent;
    private float mLastFocusX;
    private float mLastFocusY;
    private float mDownFocusX;
    private float mDownFocusY;
    private VelocityTracker mVelocityTracker;

    public GestureDetector(Context context, OnGestureListener listener) {
        this(context, listener, null);
    }

    public GestureDetector(Context context, OnGestureListener listener, Handler handler) {
        if (listener == null) throw new NullPointerException("OnGestureListener must not be null");
        mListener = listener;
        mHandler = new Handler(handler != null ? handler.getLooper() : Looper.myLooper(), this::handle);
        if (listener instanceof OnDoubleTapListener) mDoubleTapListener = (OnDoubleTapListener) listener;
        if (listener instanceof OnContextClickListener) mContextClickListener = (OnContextClickListener) listener;
        ViewConfiguration config = ViewConfiguration.get(context);
        int touchSlop = config.getScaledTouchSlop();
        int doubleTapSlop = config.getScaledDoubleTapSlop();
        mTouchSlopSquare = touchSlop * touchSlop;
        mDoubleTapTouchSlopSquare = touchSlop * touchSlop;
        mDoubleTapSlopSquare = doubleTapSlop * doubleTapSlop;
        mMinimumFlingVelocity = config.getScaledMinimumFlingVelocity();
        mMaximumFlingVelocity = config.getScaledMaximumFlingVelocity();
    }

    public GestureDetector(Context context, OnGestureListener listener, Handler handler, boolean unused) {
        this(context, listener, handler);
    }

    @Deprecated
    public GestureDetector(OnGestureListener listener, Handler handler) {
        this(android.app.ActivityThread.currentApplication(), listener, handler);
    }

    @Deprecated
    public GestureDetector(OnGestureListener listener) {
        this(listener, null);
    }

    public void setOnDoubleTapListener(OnDoubleTapListener listener) { mDoubleTapListener = listener; }
    public void setContextClickListener(OnContextClickListener listener) { mContextClickListener = listener; }
    public void setIsLongpressEnabled(boolean enabled) { mIsLongpressEnabled = enabled; }
    public boolean isLongpressEnabled() { return mIsLongpressEnabled; }

    private boolean handle(Message msg) {
        switch (msg.what) {
            case SHOW_PRESS:
                mListener.onShowPress(mCurrentDownEvent);
                return true;
            case LONG_PRESS:
                mHandler.removeMessages(TAP);
                mDeferConfirmSingleTap = false;
                mInLongPress = true;
                mListener.onLongPress(mCurrentDownEvent);
                return true;
            case TAP:
                if (mDoubleTapListener != null) {
                    if (!mStillDown) {
                        mDoubleTapListener.onSingleTapConfirmed(mCurrentDownEvent);
                    } else {
                        mDeferConfirmSingleTap = true;
                    }
                }
                return true;
            default:
                return false;
        }
    }

    /** Schedules {@code what} for an uptime given in the events' time base. */
    private void sendAt(int what, long uptimeMillis) {
        mHandler.sendEmptyMessageDelayed(what, Math.max(0, uptimeMillis - SystemClock.uptimeMillis()));
    }

    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (mVelocityTracker == null) mVelocityTracker = VelocityTracker.obtain();
        mVelocityTracker.addMovement(ev);
        float x = ev.getX();
        float y = ev.getY();
        boolean handled = false;
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                if (mDoubleTapListener != null) {
                    boolean hadTapMessage = mHandler.hasMessages(TAP);
                    if (hadTapMessage) mHandler.removeMessages(TAP);
                    if (mCurrentDownEvent != null && mPreviousUpEvent != null && hadTapMessage
                            && isConsideredDoubleTap(mCurrentDownEvent, mPreviousUpEvent, ev)) {
                        mIsDoubleTapping = true;
                        handled |= mDoubleTapListener.onDoubleTap(mCurrentDownEvent);
                        handled |= mDoubleTapListener.onDoubleTapEvent(ev);
                    } else {
                        sendAt(TAP, ev.getEventTime() + ViewConfiguration.getDoubleTapTimeout());
                    }
                }
                mDownFocusX = mLastFocusX = x;
                mDownFocusY = mLastFocusY = y;
                mCurrentDownEvent = MotionEvent.obtain(ev);
                mAlwaysInTapRegion = true;
                mAlwaysInBiggerTapRegion = true;
                mStillDown = true;
                mInLongPress = false;
                mDeferConfirmSingleTap = false;
                if (mIsLongpressEnabled) {
                    mHandler.removeMessages(LONG_PRESS);
                    sendAt(LONG_PRESS, ev.getDownTime() + ViewConfiguration.getLongPressTimeout());
                }
                sendAt(SHOW_PRESS, ev.getDownTime() + ViewConfiguration.getTapTimeout());
                handled |= mListener.onDown(ev);
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                if (mInLongPress) break;
                float scrollX = mLastFocusX - x;
                float scrollY = mLastFocusY - y;
                if (mIsDoubleTapping) {
                    handled |= mDoubleTapListener.onDoubleTapEvent(ev);
                } else if (mAlwaysInTapRegion) {
                    int dx = (int) (x - mDownFocusX);
                    int dy = (int) (y - mDownFocusY);
                    int distance = dx * dx + dy * dy;
                    if (distance > mTouchSlopSquare) {
                        handled = mListener.onScroll(mCurrentDownEvent, ev, scrollX, scrollY);
                        mLastFocusX = x;
                        mLastFocusY = y;
                        mAlwaysInTapRegion = false;
                        mHandler.removeMessages(TAP);
                        mHandler.removeMessages(SHOW_PRESS);
                        mHandler.removeMessages(LONG_PRESS);
                    }
                    if (distance > mDoubleTapTouchSlopSquare) mAlwaysInBiggerTapRegion = false;
                } else if (Math.abs(scrollX) >= 1 || Math.abs(scrollY) >= 1) {
                    handled = mListener.onScroll(mCurrentDownEvent, ev, scrollX, scrollY);
                    mLastFocusX = x;
                    mLastFocusY = y;
                }
                break;
            }
            case MotionEvent.ACTION_UP: {
                mStillDown = false;
                MotionEvent currentUpEvent = MotionEvent.obtain(ev);
                if (mIsDoubleTapping) {
                    handled |= mDoubleTapListener.onDoubleTapEvent(ev);
                } else if (mInLongPress) {
                    mHandler.removeMessages(TAP);
                    mInLongPress = false;
                } else if (mAlwaysInTapRegion && !mIgnoreNextUpEvent) {
                    handled = mListener.onSingleTapUp(ev);
                    if (mDeferConfirmSingleTap && mDoubleTapListener != null) {
                        mDoubleTapListener.onSingleTapConfirmed(ev);
                    }
                } else if (!mIgnoreNextUpEvent) {
                    mVelocityTracker.computeCurrentVelocity(1000, mMaximumFlingVelocity);
                    float vx = mVelocityTracker.getXVelocity();
                    float vy = mVelocityTracker.getYVelocity();
                    if (Math.abs(vx) > mMinimumFlingVelocity || Math.abs(vy) > mMinimumFlingVelocity) {
                        handled = mListener.onFling(mCurrentDownEvent, ev, vx, vy);
                    }
                }
                mPreviousUpEvent = currentUpEvent;
                mVelocityTracker.recycle();
                mVelocityTracker = null;
                mIsDoubleTapping = false;
                mDeferConfirmSingleTap = false;
                mIgnoreNextUpEvent = false;
                mHandler.removeMessages(SHOW_PRESS);
                mHandler.removeMessages(LONG_PRESS);
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                cancel();
                break;
            default:
                break;  // hover and scroll-wheel events make no touch gesture
        }
        return handled;
    }

    /** A right click (a mouse's secondary button) is a context click. */
    public boolean onGenericMotionEvent(MotionEvent ev) {
        if (mContextClickListener != null && ev.getActionMasked() == MotionEvent.ACTION_BUTTON_PRESS
                && (ev.getButtonState() & MotionEvent.BUTTON_SECONDARY) != 0) {
            mIgnoreNextUpEvent = true;
            return mContextClickListener.onContextClick(ev);
        }
        return false;
    }

    private void cancel() {
        mHandler.removeMessages(SHOW_PRESS);
        mHandler.removeMessages(LONG_PRESS);
        mHandler.removeMessages(TAP);
        if (mVelocityTracker != null) {
            mVelocityTracker.recycle();
            mVelocityTracker = null;
        }
        mIsDoubleTapping = false;
        mStillDown = false;
        mAlwaysInTapRegion = false;
        mAlwaysInBiggerTapRegion = false;
        mDeferConfirmSingleTap = false;
        mInLongPress = false;
        mIgnoreNextUpEvent = false;
    }

    private boolean isConsideredDoubleTap(MotionEvent firstDown, MotionEvent firstUp, MotionEvent secondDown) {
        if (!mAlwaysInBiggerTapRegion) return false;
        long deltaTime = secondDown.getEventTime() - firstUp.getEventTime();
        if (deltaTime > ViewConfiguration.getDoubleTapTimeout() || deltaTime < DOUBLE_TAP_MIN_TIME) return false;
        int dx = (int) firstDown.getX() - (int) secondDown.getX();
        int dy = (int) firstDown.getY() - (int) secondDown.getY();
        return dx * dx + dy * dy < mDoubleTapSlopSquare;
    }
}
