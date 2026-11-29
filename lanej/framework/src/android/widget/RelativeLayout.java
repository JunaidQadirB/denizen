package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Positions children relative to each other and to the parent, following
 * Android's RelativeLayout: children are sorted by their horizontal and then
 * their vertical dependencies, measured against the edges their rules fix, and
 * a wrap_content layout settles on the extent of its children. Left-to-right
 * only (start/end rules become left/right); android:gravity on the layout
 * itself is not applied.
 */
public class RelativeLayout extends ViewGroup {
    public static final int TRUE = -1;
    public static final int LEFT_OF = 0;
    public static final int RIGHT_OF = 1;
    public static final int ABOVE = 2;
    public static final int BELOW = 3;
    public static final int ALIGN_BASELINE = 4;
    public static final int ALIGN_LEFT = 5;
    public static final int ALIGN_TOP = 6;
    public static final int ALIGN_RIGHT = 7;
    public static final int ALIGN_BOTTOM = 8;
    public static final int ALIGN_PARENT_LEFT = 9;
    public static final int ALIGN_PARENT_TOP = 10;
    public static final int ALIGN_PARENT_RIGHT = 11;
    public static final int ALIGN_PARENT_BOTTOM = 12;
    public static final int CENTER_IN_PARENT = 13;
    public static final int CENTER_HORIZONTAL = 14;
    public static final int CENTER_VERTICAL = 15;
    public static final int START_OF = 16;
    public static final int END_OF = 17;
    public static final int ALIGN_START = 18;
    public static final int ALIGN_END = 19;
    public static final int ALIGN_PARENT_START = 20;
    public static final int ALIGN_PARENT_END = 21;
    private static final int VERB_COUNT = 22;

    private static final int NOT_SET = Integer.MIN_VALUE;
    private static final int[] RULES_HORIZONTAL = {LEFT_OF, RIGHT_OF, ALIGN_LEFT, ALIGN_RIGHT};
    private static final int[] RULES_VERTICAL = {ABOVE, BELOW, ALIGN_BASELINE, ALIGN_TOP, ALIGN_BOTTOM};

    // XML attribute -> verb; anchors are resource IDs, the rest booleans.
    private static final int[][] ATTR_VERBS = {
            {Attrs.layout_toLeftOf, LEFT_OF}, {Attrs.layout_toRightOf, RIGHT_OF},
            {Attrs.layout_above, ABOVE}, {Attrs.layout_below, BELOW},
            {Attrs.layout_alignBaseline, ALIGN_BASELINE}, {Attrs.layout_alignLeft, ALIGN_LEFT},
            {Attrs.layout_alignTop, ALIGN_TOP}, {Attrs.layout_alignRight, ALIGN_RIGHT},
            {Attrs.layout_alignBottom, ALIGN_BOTTOM}, {Attrs.layout_toStartOf, START_OF},
            {Attrs.layout_toEndOf, END_OF}, {Attrs.layout_alignStart, ALIGN_START},
            {Attrs.layout_alignEnd, ALIGN_END}};
    private static final int[][] ATTR_FLAGS = {
            {Attrs.layout_alignParentLeft, ALIGN_PARENT_LEFT}, {Attrs.layout_alignParentTop, ALIGN_PARENT_TOP},
            {Attrs.layout_alignParentRight, ALIGN_PARENT_RIGHT},
            {Attrs.layout_alignParentBottom, ALIGN_PARENT_BOTTOM},
            {Attrs.layout_centerInParent, CENTER_IN_PARENT},
            {Attrs.layout_centerHorizontal, CENTER_HORIZONTAL},
            {Attrs.layout_centerVertical, CENTER_VERTICAL},
            {Attrs.layout_alignParentStart, ALIGN_PARENT_START},
            {Attrs.layout_alignParentEnd, ALIGN_PARENT_END}};
    private static final int[] LP_ATTRS;

    static {
        int[] ids = new int[ATTR_VERBS.length + ATTR_FLAGS.length + 1];
        int n = 0;
        for (int[] p : ATTR_VERBS) ids[n++] = p[0];
        for (int[] p : ATTR_FLAGS) ids[n++] = p[0];
        ids[n] = Attrs.layout_alignWithParentIfMissing;
        LP_ATTRS = sorted(ids);
    }

    /** Per-child rules, plus the edges the measure pass computes. */
    public static class LayoutParams extends ViewGroup.MarginLayoutParams {
        private final int[] rules = new int[VERB_COUNT];
        public boolean alignWithParent;
        int mLeft = NOT_SET;
        int mTop = NOT_SET;
        int mRight = NOT_SET;
        int mBottom = NOT_SET;

        public LayoutParams(int w, int h) {
            super(w, h);
        }

        public LayoutParams(ViewGroup.LayoutParams source) {
            super(source);
            if (source instanceof LayoutParams) {
                System.arraycopy(((LayoutParams) source).rules, 0, rules, 0, VERB_COUNT);
                alignWithParent = ((LayoutParams) source).alignWithParent;
            }
        }

        public LayoutParams(Context c, AttributeSet attrs) {
            super(c, attrs);
            TypedArray a = c.obtainStyledAttributes(attrs, LP_ATTRS);
            for (int[] p : ATTR_VERBS) {
                rules[p[1]] = a.getResourceIdAttr(p[0], 0);
            }
            for (int[] p : ATTR_FLAGS) {
                rules[p[1]] = a.getBooleanAttr(p[0], false) ? TRUE : 0;
            }
            alignWithParent = a.getBooleanAttr(Attrs.layout_alignWithParentIfMissing, false);
            a.recycle();
        }

        public void addRule(int verb) { addRule(verb, TRUE); }
        public void addRule(int verb, int subject) { rules[verb] = subject; }
        public void removeRule(int verb) { rules[verb] = 0; }
        public int getRule(int verb) { return rules[verb]; }
        public int[] getRules() { return rules; }

        /** The rules with start/end folded into left/right (left-to-right). */
        int[] resolved() {
            int[] r = rules.clone();
            fold(r, START_OF, LEFT_OF);
            fold(r, END_OF, RIGHT_OF);
            fold(r, ALIGN_START, ALIGN_LEFT);
            fold(r, ALIGN_END, ALIGN_RIGHT);
            fold(r, ALIGN_PARENT_START, ALIGN_PARENT_LEFT);
            fold(r, ALIGN_PARENT_END, ALIGN_PARENT_RIGHT);
            return r;
        }

        private static void fold(int[] r, int relative, int absolute) {
            if (r[relative] != 0) r[absolute] = r[relative];
        }
    }

    public RelativeLayout(Context context) {
        super(context);
    }

    public RelativeLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public RelativeLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public RelativeLayout(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public void setGravity(int gravity) {}

    @Override
    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    @Override
    protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof LayoutParams ? p : new LayoutParams(p);
    }

    @Override
    protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
        return p instanceof LayoutParams;
    }

    // ---------------------------------------------------------------- measure

    private final Map<View, int[]> mResolved = new HashMap<>();

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int myWidth = widthMode == MeasureSpec.UNSPECIFIED ? -1 : MeasureSpec.getSize(widthMeasureSpec);
        int myHeight = heightMode == MeasureSpec.UNSPECIFIED ? -1 : MeasureSpec.getSize(heightMeasureSpec);
        boolean wrapWidth = widthMode != MeasureSpec.EXACTLY;
        boolean wrapHeight = heightMode != MeasureSpec.EXACTLY;
        int width = wrapWidth ? 0 : myWidth;
        int height = wrapHeight ? 0 : myHeight;

        mResolved.clear();
        List<View> children = new ArrayList<>();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            mResolved.put(child, ((LayoutParams) child.getLayoutParams()).resolved());
            children.add(child);
        }

        boolean offsetHorizontal = false;
        for (View child : sortByRules(children, RULES_HORIZONTAL)) {
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int[] rules = mResolved.get(child);
            applyHorizontalRules(lp, rules, myWidth);
            child.measure(childSpec(lp.mLeft, lp.mRight, lp.width, lp.leftMargin, lp.rightMargin,
                    mPaddingLeft, mPaddingRight, myWidth),
                    heightSpecBeforeVertical(lp, myHeight));
            offsetHorizontal |= positionHorizontal(child, lp, rules, myWidth, wrapWidth);
        }

        boolean offsetVertical = false;
        for (View child : sortByRules(children, RULES_VERTICAL)) {
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            int[] rules = mResolved.get(child);
            applyVerticalRules(lp, rules, myHeight);
            child.measure(childSpec(lp.mLeft, lp.mRight, lp.width, lp.leftMargin, lp.rightMargin,
                    mPaddingLeft, mPaddingRight, myWidth),
                    childSpec(lp.mTop, lp.mBottom, lp.height, lp.topMargin, lp.bottomMargin,
                            mPaddingTop, mPaddingBottom, myHeight));
            offsetVertical |= positionVertical(child, lp, rules, myHeight, wrapHeight);
            if (wrapWidth) width = Math.max(width, lp.mRight + lp.rightMargin);
            if (wrapHeight) height = Math.max(height, lp.mBottom + lp.bottomMargin);
        }

        if (wrapWidth) {
            width += mPaddingRight;
            width = Math.max(width, getSuggestedMinimumWidth());
            width = resolveSize(width, widthMeasureSpec);
            if (offsetHorizontal) {
                for (View child : children) {
                    if (child.getVisibility() == GONE) continue;
                    LayoutParams lp = (LayoutParams) child.getLayoutParams();
                    int[] rules = mResolved.get(child);
                    if (rules[CENTER_IN_PARENT] != 0 || rules[CENTER_HORIZONTAL] != 0) {
                        centerHorizontal(child, lp, width);
                    } else if (rules[ALIGN_PARENT_RIGHT] != 0) {
                        int cw = child.getMeasuredWidth();
                        lp.mLeft = width - mPaddingRight - lp.rightMargin - cw;
                        lp.mRight = lp.mLeft + cw;
                    }
                }
            }
        }
        if (wrapHeight) {
            height += mPaddingBottom;
            height = Math.max(height, getSuggestedMinimumHeight());
            height = resolveSize(height, heightMeasureSpec);
            if (offsetVertical) {
                for (View child : children) {
                    if (child.getVisibility() == GONE) continue;
                    LayoutParams lp = (LayoutParams) child.getLayoutParams();
                    int[] rules = mResolved.get(child);
                    if (rules[CENTER_IN_PARENT] != 0 || rules[CENTER_VERTICAL] != 0) {
                        centerVertical(child, lp, height);
                    } else if (rules[ALIGN_PARENT_BOTTOM] != 0) {
                        int ch = child.getMeasuredHeight();
                        lp.mTop = height - mPaddingBottom - lp.bottomMargin - ch;
                        lp.mBottom = lp.mTop + ch;
                    }
                }
            }
        }
        setMeasuredDimension(width, height);
    }

    /** Children ordered so that every anchor comes before the views that refer to it. */
    private List<View> sortByRules(List<View> children, int[] verbs) {
        Map<Integer, View> byId = new HashMap<>();
        for (View c : children) {
            if (c.getId() != NO_ID) byId.put(c.getId(), c);
        }
        List<View> out = new ArrayList<>();
        Map<View, Integer> state = new HashMap<>();  // 1 = visiting, 2 = done
        for (View c : children) {
            visit(c, verbs, byId, state, out);
        }
        return out;
    }

    private void visit(View v, int[] verbs, Map<Integer, View> byId, Map<View, Integer> state,
            List<View> out) {
        Integer s = state.get(v);
        if (s != null) {
            if (s == 1) {
                throw new IllegalStateException("Circular dependencies cannot exist in RelativeLayout");
            }
            return;
        }
        state.put(v, 1);
        int[] rules = mResolved.get(v);
        for (int verb : verbs) {
            View anchor = rules[verb] > 0 ? byId.get(rules[verb]) : null;
            if (anchor != null && anchor != v) {
                visit(anchor, verbs, byId, state, out);
            }
        }
        state.put(v, 2);
        out.add(v);
    }

    /** The visible view a rule points at, following GONE anchors through the same rule. */
    private LayoutParams related(int[] rules, int verb) {
        int id = rules[verb];
        for (int hops = 0; id != 0 && hops < getChildCount(); hops++) {
            View v = findDirectChild(id);
            if (v == null) return null;
            if (v.getVisibility() != GONE) return (LayoutParams) v.getLayoutParams();
            id = mResolved.get(v)[verb];
        }
        return null;
    }

    private View related(int[] rules, int verb, boolean view) {
        int id = rules[verb];
        for (int hops = 0; id != 0 && hops < getChildCount(); hops++) {
            View v = findDirectChild(id);
            if (v == null) return null;
            if (v.getVisibility() != GONE) return v;
            id = mResolved.get(v)[verb];
        }
        return null;
    }

    private View findDirectChild(int id) {
        for (int i = 0; i < getChildCount(); i++) {
            if (getChildAt(i).getId() == id) return getChildAt(i);
        }
        return null;
    }

    private void applyHorizontalRules(LayoutParams lp, int[] rules, int myWidth) {
        lp.mLeft = NOT_SET;
        lp.mRight = NOT_SET;
        LayoutParams anchor = related(rules, LEFT_OF);
        if (anchor != null) {
            lp.mRight = anchor.mLeft - (anchor.leftMargin + lp.rightMargin);
        } else if (lp.alignWithParent && rules[LEFT_OF] != 0 && myWidth >= 0) {
            lp.mRight = myWidth - mPaddingRight - lp.rightMargin;
        }
        anchor = related(rules, RIGHT_OF);
        if (anchor != null) {
            lp.mLeft = anchor.mRight + (anchor.rightMargin + lp.leftMargin);
        } else if (lp.alignWithParent && rules[RIGHT_OF] != 0) {
            lp.mLeft = mPaddingLeft + lp.leftMargin;
        }
        anchor = related(rules, ALIGN_LEFT);
        if (anchor != null) {
            lp.mLeft = anchor.mLeft + lp.leftMargin;
        } else if (lp.alignWithParent && rules[ALIGN_LEFT] != 0) {
            lp.mLeft = mPaddingLeft + lp.leftMargin;
        }
        anchor = related(rules, ALIGN_RIGHT);
        if (anchor != null) {
            lp.mRight = anchor.mRight - lp.rightMargin;
        } else if (lp.alignWithParent && rules[ALIGN_RIGHT] != 0 && myWidth >= 0) {
            lp.mRight = myWidth - mPaddingRight - lp.rightMargin;
        }
        if (rules[ALIGN_PARENT_LEFT] != 0) {
            lp.mLeft = mPaddingLeft + lp.leftMargin;
        }
        if (rules[ALIGN_PARENT_RIGHT] != 0 && myWidth >= 0) {
            lp.mRight = myWidth - mPaddingRight - lp.rightMargin;
        }
    }

    private void applyVerticalRules(LayoutParams lp, int[] rules, int myHeight) {
        lp.mTop = NOT_SET;
        lp.mBottom = NOT_SET;
        LayoutParams anchor = related(rules, ABOVE);
        if (anchor != null) {
            lp.mBottom = anchor.mTop - (anchor.topMargin + lp.bottomMargin);
        } else if (lp.alignWithParent && rules[ABOVE] != 0 && myHeight >= 0) {
            lp.mBottom = myHeight - mPaddingBottom - lp.bottomMargin;
        }
        anchor = related(rules, BELOW);
        if (anchor != null) {
            lp.mTop = anchor.mBottom + (anchor.bottomMargin + lp.topMargin);
        } else if (lp.alignWithParent && rules[BELOW] != 0) {
            lp.mTop = mPaddingTop + lp.topMargin;
        }
        anchor = related(rules, ALIGN_TOP);
        if (anchor != null) {
            lp.mTop = anchor.mTop + lp.topMargin;
        } else if (lp.alignWithParent && rules[ALIGN_TOP] != 0) {
            lp.mTop = mPaddingTop + lp.topMargin;
        }
        anchor = related(rules, ALIGN_BOTTOM);
        if (anchor != null) {
            lp.mBottom = anchor.mBottom - lp.bottomMargin;
        } else if (lp.alignWithParent && rules[ALIGN_BOTTOM] != 0 && myHeight >= 0) {
            lp.mBottom = myHeight - mPaddingBottom - lp.bottomMargin;
        }
        if (rules[ALIGN_PARENT_TOP] != 0) {
            lp.mTop = mPaddingTop + lp.topMargin;
        }
        if (rules[ALIGN_PARENT_BOTTOM] != 0 && myHeight >= 0) {
            lp.mBottom = myHeight - mPaddingBottom - lp.bottomMargin;
        }
    }

    /** RelativeLayout's getChildMeasureSpec: the size the rules leave for one axis. */
    private static int childSpec(int childStart, int childEnd, int childSize, int startMargin,
            int endMargin, int startPadding, int endPadding, int mySize) {
        if (mySize < 0) {
            if (childStart != NOT_SET && childEnd != NOT_SET) {
                return MeasureSpec.makeMeasureSpec(Math.max(0, childEnd - childStart), MeasureSpec.EXACTLY);
            }
            if (childSize >= 0) {
                return MeasureSpec.makeMeasureSpec(childSize, MeasureSpec.EXACTLY);
            }
            return MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        }
        int start = childStart != NOT_SET ? childStart : startPadding + startMargin;
        int end = childEnd != NOT_SET ? childEnd : mySize - endPadding - endMargin;
        int maxAvailable = end - start;
        if (childStart != NOT_SET && childEnd != NOT_SET) {
            return MeasureSpec.makeMeasureSpec(Math.max(0, maxAvailable), MeasureSpec.EXACTLY);
        }
        if (childSize >= 0) {
            return MeasureSpec.makeMeasureSpec(maxAvailable >= 0 ? Math.min(maxAvailable, childSize)
                    : childSize, MeasureSpec.EXACTLY);
        }
        if (childSize == LayoutParams.MATCH_PARENT) {
            return MeasureSpec.makeMeasureSpec(Math.max(0, maxAvailable), MeasureSpec.EXACTLY);
        }
        return maxAvailable >= 0 ? MeasureSpec.makeMeasureSpec(maxAvailable, MeasureSpec.AT_MOST)
                : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
    }

    private int heightSpecBeforeVertical(LayoutParams lp, int myHeight) {
        if (myHeight < 0) {
            return lp.height >= 0 ? MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY)
                    : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        }
        int max = Math.max(0, myHeight - mPaddingTop - mPaddingBottom - lp.topMargin - lp.bottomMargin);
        if (lp.height >= 0) return MeasureSpec.makeMeasureSpec(Math.min(max, lp.height), MeasureSpec.EXACTLY);
        if (lp.height == LayoutParams.MATCH_PARENT) return MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY);
        return MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST);
    }

    private boolean positionHorizontal(View child, LayoutParams lp, int[] rules, int myWidth,
            boolean wrap) {
        int w = child.getMeasuredWidth();
        if (lp.mLeft == NOT_SET && lp.mRight != NOT_SET) {
            lp.mLeft = lp.mRight - w;
        } else if (lp.mLeft != NOT_SET && lp.mRight == NOT_SET) {
            lp.mRight = lp.mLeft + w;
        } else if (lp.mLeft == NOT_SET) {
            if (rules[CENTER_IN_PARENT] != 0 || rules[CENTER_HORIZONTAL] != 0) {
                if (!wrap) {
                    centerHorizontal(child, lp, myWidth);
                } else {
                    lp.mLeft = mPaddingLeft + lp.leftMargin;
                    lp.mRight = lp.mLeft + w;
                }
                return true;
            }
            lp.mLeft = mPaddingLeft + lp.leftMargin;
            lp.mRight = lp.mLeft + w;
        }
        return rules[ALIGN_PARENT_RIGHT] != 0;
    }

    private boolean positionVertical(View child, LayoutParams lp, int[] rules, int myHeight,
            boolean wrap) {
        int h = child.getMeasuredHeight();
        View baselineAnchor = related(rules, ALIGN_BASELINE, true);
        if (baselineAnchor != null && lp.mTop == NOT_SET && lp.mBottom == NOT_SET) {
            LayoutParams alp = (LayoutParams) baselineAnchor.getLayoutParams();
            int ab = baselineAnchor.getBaseline();
            int cb = child.getBaseline();
            lp.mTop = alp.mTop + (ab >= 0 && cb >= 0 ? ab - cb : 0);
            lp.mBottom = lp.mTop + h;
            return false;
        }
        if (lp.mTop == NOT_SET && lp.mBottom != NOT_SET) {
            lp.mTop = lp.mBottom - h;
        } else if (lp.mTop != NOT_SET && lp.mBottom == NOT_SET) {
            lp.mBottom = lp.mTop + h;
        } else if (lp.mTop == NOT_SET) {
            if (rules[CENTER_IN_PARENT] != 0 || rules[CENTER_VERTICAL] != 0) {
                if (!wrap) {
                    centerVertical(child, lp, myHeight);
                } else {
                    lp.mTop = mPaddingTop + lp.topMargin;
                    lp.mBottom = lp.mTop + h;
                }
                return true;
            }
            lp.mTop = mPaddingTop + lp.topMargin;
            lp.mBottom = lp.mTop + h;
        }
        return rules[ALIGN_PARENT_BOTTOM] != 0;
    }

    private static void centerHorizontal(View child, LayoutParams lp, int myWidth) {
        int w = child.getMeasuredWidth();
        lp.mLeft = (myWidth - w) / 2;
        lp.mRight = lp.mLeft + w;
    }

    private static void centerVertical(View child, LayoutParams lp, int myHeight) {
        int h = child.getMeasuredHeight();
        lp.mTop = (myHeight - h) / 2;
        lp.mBottom = lp.mTop + h;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            child.layout(lp.mLeft, lp.mTop, lp.mRight, lp.mBottom);
        }
    }
}
