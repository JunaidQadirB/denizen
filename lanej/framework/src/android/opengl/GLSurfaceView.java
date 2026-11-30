package android.opengl;

import android.content.Context;
import android.util.AttributeSet;
import android.util.Log;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLContext;
import javax.microedition.khronos.egl.EGLDisplay;
import javax.microedition.khronos.egl.EGLSurface;
import javax.microedition.khronos.opengles.GL;
import javax.microedition.khronos.opengles.GL10;

/**
 * A SurfaceView for an OpenGL ES renderer. There is no OpenGL ES here, so no
 * GL thread starts: the renderer and config chooser are kept but never
 * called, queued events are dropped, and the view lays out and draws black
 * like any opaque SurfaceView. The first setRenderer logs that once.
 */
public class GLSurfaceView extends SurfaceView implements SurfaceHolder.Callback2 {
    private static final String TAG = "GLSurfaceView";
    public static final int RENDERMODE_WHEN_DIRTY = 0;
    public static final int RENDERMODE_CONTINUOUSLY = 1;
    public static final int DEBUG_CHECK_GL_ERROR = 1;
    public static final int DEBUG_LOG_GL_CALLS = 2;

    private static boolean sLogged;

    /** Draws frames on the GL thread (never called here). */
    public interface Renderer {
        void onSurfaceCreated(GL10 gl, EGLConfig config);
        void onSurfaceChanged(GL10 gl, int width, int height);
        void onDrawFrame(GL10 gl);
    }

    public interface EGLContextFactory {
        EGLContext createContext(EGL10 egl, EGLDisplay display, EGLConfig eglConfig);
        void destroyContext(EGL10 egl, EGLDisplay display, EGLContext context);
    }

    public interface EGLWindowSurfaceFactory {
        EGLSurface createWindowSurface(EGL10 egl, EGLDisplay display, EGLConfig config, Object nativeWindow);
        void destroySurface(EGL10 egl, EGLDisplay display, EGLSurface surface);
    }

    public interface EGLConfigChooser {
        EGLConfig chooseConfig(EGL10 egl, EGLDisplay display);
    }

    public interface GLWrapper {
        GL wrap(GL gl);
    }

    private Renderer mRenderer;
    private int mRenderMode = RENDERMODE_CONTINUOUSLY;
    private int mDebugFlags;
    private boolean mPreserveEGLContextOnPause;

    public GLSurfaceView(Context context) {
        super(context);
        getHolder().addCallback(this);
    }

    public GLSurfaceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        getHolder().addCallback(this);
    }

    public void setGLWrapper(GLWrapper glWrapper) {}
    public void setDebugFlags(int debugFlags) { mDebugFlags = debugFlags; }
    public int getDebugFlags() { return mDebugFlags; }
    public void setPreserveEGLContextOnPause(boolean preserveOnPause) { mPreserveEGLContextOnPause = preserveOnPause; }
    public boolean getPreserveEGLContextOnPause() { return mPreserveEGLContextOnPause; }

    public void setRenderer(Renderer renderer) {
        if (mRenderer != null) {
            throw new IllegalStateException("setRenderer has already been called for this instance.");
        }
        mRenderer = renderer;
        if (!sLogged) {
            sLogged = true;
            Log.w(TAG, "OpenGL ES is not available: " + renderer.getClass().getName() + " will not be called");
        }
    }

    public void setEGLContextFactory(EGLContextFactory factory) { checkRenderThreadState(); }
    public void setEGLWindowSurfaceFactory(EGLWindowSurfaceFactory factory) { checkRenderThreadState(); }
    public void setEGLConfigChooser(EGLConfigChooser configChooser) { checkRenderThreadState(); }
    public void setEGLConfigChooser(boolean needDepth) { checkRenderThreadState(); }

    public void setEGLConfigChooser(int redSize, int greenSize, int blueSize, int alphaSize, int depthSize,
            int stencilSize) {
        checkRenderThreadState();
    }

    public void setEGLContextClientVersion(int version) {
        checkRenderThreadState();
    }

    public void setRenderMode(int renderMode) {
        if (renderMode != RENDERMODE_WHEN_DIRTY && renderMode != RENDERMODE_CONTINUOUSLY) {
            throw new IllegalArgumentException("renderMode");
        }
        mRenderMode = renderMode;
    }

    public int getRenderMode() { return mRenderMode; }
    public void requestRender() {}
    public void onPause() {}
    public void onResume() {}

    /** Events would run on the GL thread, which does not exist; they are dropped. */
    public void queueEvent(Runnable r) {
        if (r == null) throw new IllegalArgumentException("r must not be null");
    }

    @Override public void surfaceCreated(SurfaceHolder holder) {}
    @Override public void surfaceChanged(SurfaceHolder holder, int format, int w, int h) {}
    @Override public void surfaceDestroyed(SurfaceHolder holder) {}
    @Override public void surfaceRedrawNeeded(SurfaceHolder holder) {}

    /** As on Android: the EGL setters belong before setRenderer. */
    private void checkRenderThreadState() {
        if (mRenderer != null) {
            throw new IllegalStateException("setRenderer has already been called for this instance.");
        }
    }
}
