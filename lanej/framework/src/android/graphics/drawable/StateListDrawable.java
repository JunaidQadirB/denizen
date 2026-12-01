package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.util.StateSet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Shows the first child whose state spec matches the current state (a <selector>). */
public class StateListDrawable extends DrawableContainer {
    private final List<int[]> specs = new ArrayList<>();
    private final List<Drawable> drawables = new ArrayList<>();
    private int current = -1;

    public StateListDrawable() {}

    public void addState(int[] stateSet, Drawable drawable) {
        specs.add(stateSet);
        drawables.add(drawable);
        if (drawable != null) drawable.setCallback(this);
        onStateChange(getState());
    }

    @Override
    public Drawable getCurrent() {
        return current >= 0 ? drawables.get(current) : null;
    }

    @Override
    Drawable[] children() { return drawables.toArray(new Drawable[0]); }

    public int getStateCount() { return specs.size(); }
    public int[] getStateSet(int index) { return specs.get(index); }
    public Drawable getStateDrawable(int index) { return drawables.get(index); }

    public int findStateDrawableIndex(int[] stateSet) {
        for (int i = 0; i < specs.size(); i++) {
            if (StateSet.stateSetMatches(specs.get(i), stateSet)) return i;
        }
        return -1;
    }

    @Override public boolean isStateful() { return true; }

    @Override
    protected boolean onStateChange(int[] state) {
        int pick = -1;
        for (int i = 0; i < specs.size(); i++) {
            if (StateSet.stateSetMatches(specs.get(i), state)) {
                pick = i;
                break;
            }
        }
        boolean changed = pick != current;
        current = pick;
        Drawable d = getCurrent();
        if (d != null) {
            d.setBounds(getBounds());
            changed |= d.setState(state);
        }
        return changed;
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        Drawable d = getCurrent();
        if (d != null) d.setBounds(bounds);
    }

    @Override
    public void draw(Canvas canvas) {
        Drawable d = getCurrent();
        if (d != null) d.draw(canvas);
    }

    @Override
    public boolean getPadding(Rect padding) {
        Drawable d = getCurrent();
        if (d == null && !drawables.isEmpty()) d = drawables.get(0);
        return d != null ? d.getPadding(padding) : super.getPadding(padding);
    }

    @Override
    public int getIntrinsicWidth() {
        Drawable d = getCurrent();
        return d != null ? d.getIntrinsicWidth() : -1;
    }

    @Override
    public int getIntrinsicHeight() {
        Drawable d = getCurrent();
        return d != null ? d.getIntrinsicHeight() : -1;
    }

    @Override
    public void setAlpha(int alpha) {
        super.setAlpha(alpha);
        for (Drawable d : drawables) {
            if (d != null) d.setAlpha(alpha);
        }
    }

    @Override
    public void setTintList(ColorStateList tint) {
        for (Drawable d : drawables) {
            if (d != null) d.setTintList(tint);
        }
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        super.setColorFilter(colorFilter);
        for (Drawable d : drawables) {
            if (d != null) d.setColorFilter(colorFilter);
        }
    }

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type != XmlPullParser.START_TAG) {
                continue;
            }
            if (!"item".equals(parser.getName())) {
                skipChildren(parser);
                continue;
            }
            int[] spec = StateSet.extractStateSet(attrs);
            TypedArray a = obtain(r, theme, attrs, new int[] {Attrs.drawable});
            Drawable d = itemDrawable(r, parser, a, 0, theme);
            specs.add(spec);
            drawables.add(d);
            if (d != null) d.setCallback(this);
        }
        onStateChange(getState());
    }

    @Override public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    @Override public void scheduleDrawable(Drawable who, Runnable what, long when) {}
    @Override public void unscheduleDrawable(Drawable who, Runnable what) {}

    @Override
    public void getOutline(android.graphics.Outline outline) {
        Drawable d = getCurrent();
        if (d != null) d.getOutline(outline);
        else outline.setEmpty();
    }
}
