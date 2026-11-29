package android.view;

import java.util.ArrayList;
import java.util.List;

/** Global layout, draw and focus notifications for a view tree. */
public final class ViewTreeObserver {
    /** Told after a layout pass. */
    public interface OnGlobalLayoutListener { void onGlobalLayout(); }
    /** Told before a frame is drawn; false cancels it. */
    public interface OnPreDrawListener { boolean onPreDraw(); }
    /** Told when a frame is drawn. */
    public interface OnDrawListener { void onDraw(); }
    /** Told when scrolling happened. */
    public interface OnScrollChangedListener { void onScrollChanged(); }
    /** Told when focus moves. */
    public interface OnGlobalFocusChangeListener { void onGlobalFocusChanged(View oldFocus, View newFocus); }
    /** Told when touch mode changes. */
    public interface OnTouchModeChangeListener { void onTouchModeChanged(boolean isInTouchMode); }
    /** Told when the window gains or loses focus. */
    public interface OnWindowFocusChangeListener { void onWindowFocusChanged(boolean hasFocus); }
    /** Told when the window attaches or detaches. */
    public interface OnWindowAttachListener { void onWindowAttached(); void onWindowDetached(); }

    private final List<OnGlobalLayoutListener> mGlobalLayout = new ArrayList<>();
    private final List<OnPreDrawListener> mPreDraw = new ArrayList<>();
    private final List<OnDrawListener> mDraw = new ArrayList<>();
    private final List<OnScrollChangedListener> mScroll = new ArrayList<>();

    ViewTreeObserver() {}

    public boolean isAlive() { return true; }
    public void addOnGlobalLayoutListener(OnGlobalLayoutListener l) { mGlobalLayout.add(l); }
    public void removeOnGlobalLayoutListener(OnGlobalLayoutListener l) { mGlobalLayout.remove(l); }
    @Deprecated public void removeGlobalOnLayoutListener(OnGlobalLayoutListener l) { mGlobalLayout.remove(l); }
    public void addOnPreDrawListener(OnPreDrawListener l) { mPreDraw.add(l); }
    public void removeOnPreDrawListener(OnPreDrawListener l) { mPreDraw.remove(l); }
    public void addOnDrawListener(OnDrawListener l) { mDraw.add(l); }
    public void removeOnDrawListener(OnDrawListener l) { mDraw.remove(l); }
    public void addOnScrollChangedListener(OnScrollChangedListener l) { mScroll.add(l); }
    public void removeOnScrollChangedListener(OnScrollChangedListener l) { mScroll.remove(l); }
    public void addOnGlobalFocusChangeListener(OnGlobalFocusChangeListener l) {}
    public void removeOnGlobalFocusChangeListener(OnGlobalFocusChangeListener l) {}
    public void addOnTouchModeChangeListener(OnTouchModeChangeListener l) {}
    public void removeOnTouchModeChangeListener(OnTouchModeChangeListener l) {}
    public void addOnWindowFocusChangeListener(OnWindowFocusChangeListener l) {}
    public void removeOnWindowFocusChangeListener(OnWindowFocusChangeListener l) {}
    public void addOnWindowAttachListener(OnWindowAttachListener l) {}
    public void removeOnWindowAttachListener(OnWindowAttachListener l) {}

    /** @hide */
    public void dispatchOnGlobalLayout() {
        for (OnGlobalLayoutListener l : new ArrayList<>(mGlobalLayout)) l.onGlobalLayout();
    }

    /** @hide False when a listener cancels the frame. */
    public boolean dispatchOnPreDraw() {
        boolean cancel = false;
        for (OnPreDrawListener l : new ArrayList<>(mPreDraw)) cancel |= !l.onPreDraw();
        return !cancel;
    }

    /** @hide */
    public void dispatchOnDraw() {
        for (OnDrawListener l : new ArrayList<>(mDraw)) l.onDraw();
    }

    /** @hide */
    public void dispatchOnScrollChanged() {
        for (OnScrollChangedListener l : new ArrayList<>(mScroll)) l.onScrollChanged();
    }
}
