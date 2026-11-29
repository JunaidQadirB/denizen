package android.view;

import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.List;

/** Drawables drawn above a view's content (the host draws them after its children). */
public class ViewOverlay {
    final View mHost;
    final List<Drawable> mDrawables = new ArrayList<>();

    ViewOverlay(View host) {
        mHost = host;
    }

    public void add(Drawable drawable) {
        if (!mDrawables.contains(drawable)) {
            mDrawables.add(drawable);
            drawable.setCallback(mHost);
            mHost.invalidate();
        }
    }

    public void remove(Drawable drawable) {
        if (mDrawables.remove(drawable)) {
            drawable.setCallback(null);
            mHost.invalidate();
        }
    }

    public void clear() {
        mDrawables.clear();
        mHost.invalidate();
    }

    void draw(Canvas canvas) {
        for (Drawable d : mDrawables) d.draw(canvas);
    }
}
