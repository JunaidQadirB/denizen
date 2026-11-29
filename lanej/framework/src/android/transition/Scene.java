package android.transition;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

/** A view hierarchy state a scene root can enter. */
public final class Scene {
    private final ViewGroup mSceneRoot;
    private final View mLayout;
    private final int mLayoutId;
    private final Context mContext;
    private Runnable mEnterAction;
    private Runnable mExitAction;

    public Scene(ViewGroup sceneRoot) { this(sceneRoot, null, 0, null); }
    public Scene(ViewGroup sceneRoot, View layout) { this(sceneRoot, layout, 0, null); }

    private Scene(ViewGroup sceneRoot, View layout, int layoutId, Context context) {
        mSceneRoot = sceneRoot;
        mLayout = layout;
        mLayoutId = layoutId;
        mContext = context;
    }

    public static Scene getSceneForLayout(ViewGroup sceneRoot, int layoutId, Context context) {
        return new Scene(sceneRoot, null, layoutId, context);
    }

    public ViewGroup getSceneRoot() { return mSceneRoot; }

    public void enter() {
        if (mLayoutId > 0 || mLayout != null) {
            mSceneRoot.removeAllViews();
            if (mLayoutId > 0) {
                LayoutInflater.from(mContext).inflate(mLayoutId, mSceneRoot);
            } else {
                mSceneRoot.addView(mLayout);
            }
        }
        if (mEnterAction != null) mEnterAction.run();
    }

    public void exit() {
        if (mExitAction != null) mExitAction.run();
    }

    public void setEnterAction(Runnable action) { mEnterAction = action; }
    public void setExitAction(Runnable action) { mExitAction = action; }
}
