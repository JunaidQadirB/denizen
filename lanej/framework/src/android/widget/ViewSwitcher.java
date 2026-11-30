package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/** A ViewAnimator with exactly two children, which a ViewFactory can make. */
public class ViewSwitcher extends ViewAnimator {
    /** Makes the switcher's two children. */
    public interface ViewFactory {
        View makeView();
    }

    ViewFactory mFactory;

    public ViewSwitcher(Context context) {
        super(context);
    }

    public ViewSwitcher(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public void addView(View child, int index, ViewGroup.LayoutParams params) {
        if (getChildCount() >= 2) {
            throw new IllegalStateException("Can't add more than 2 views to a ViewSwitcher");
        }
        super.addView(child, index, params);
    }

    /** The child that is not showing: the one the next switch shows. */
    public View getNextView() {
        int which = mWhichChild == 0 ? 1 : 0;
        return getChildAt(which);
    }

    private View obtainView() {
        View child = mFactory.makeView();
        ViewGroup.LayoutParams lp = child.getLayoutParams();
        FrameLayout.LayoutParams flp = lp == null
                ? new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                : lp instanceof FrameLayout.LayoutParams ? (FrameLayout.LayoutParams) lp : new FrameLayout.LayoutParams(lp);
        addView(child, flp);
        return child;
    }

    /** Makes both children with factory. */
    public void setFactory(ViewFactory factory) {
        mFactory = factory;
        obtainView();
        obtainView();
    }

    /** Hides both children; the next switch shows its view without the in animation's first-time rule. */
    public void reset() {
        mFirstTime = true;
        View v = getChildAt(0);
        if (v != null) v.setVisibility(View.GONE);
        v = getChildAt(1);
        if (v != null) v.setVisibility(View.GONE);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return ViewSwitcher.class.getName();
    }
}
