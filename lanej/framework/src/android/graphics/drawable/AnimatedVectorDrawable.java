package android.graphics.drawable;

import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * An &lt;animated-vector&gt;: draws its vector in the start state. The
 * target animators are not run yet, so start() shows no motion.
 */
public class AnimatedVectorDrawable extends Drawable implements Animatable {
    private Drawable mVector;

    public AnimatedVectorDrawable() {}

    @Override
    public void inflate(Resources r, XmlPullParser parser, AttributeSet attrs, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        TypedArray a = obtain(r, theme, attrs, new int[] {Attrs.drawable});
        mVector = a.getDrawable(0);
        a.recycle();
        if (mVector != null) {
            mVector.setCallback(getCallback());
        }
        skipChildren(parser);
    }

    @Override public void draw(Canvas canvas) { if (mVector != null) mVector.draw(canvas); }
    @Override protected void onBoundsChange(Rect bounds) { if (mVector != null) mVector.setBounds(bounds); }
    @Override public int getIntrinsicWidth() { return mVector == null ? -1 : mVector.getIntrinsicWidth(); }
    @Override public int getIntrinsicHeight() { return mVector == null ? -1 : mVector.getIntrinsicHeight(); }
    @Override public boolean isStateful() { return mVector != null && mVector.isStateful(); }
    @Override protected boolean onStateChange(int[] state) { return mVector != null && mVector.setState(state); }
    @Override public void setTintList(ColorStateList tint) { if (mVector != null) mVector.setTintList(tint); }

    @Override
    public void setAlpha(int alpha) {
        super.setAlpha(alpha);
        if (mVector != null) mVector.setAlpha(alpha);
    }

    @Override public void start() {}
    @Override public void stop() {}
    @Override public boolean isRunning() { return false; }
}
