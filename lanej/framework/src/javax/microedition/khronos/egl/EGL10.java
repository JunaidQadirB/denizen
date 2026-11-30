package javax.microedition.khronos.egl;

/**
 * EGL 1.0 (JSR 239), declared so apps' config choosers and renderers link.
 * Nothing implements it: GLSurfaceView does not start a GL thread here.
 */
public interface EGL10 extends EGL {
    Object EGL_DEFAULT_DISPLAY = null;
    EGLContext EGL_NO_CONTEXT = null;
    EGLDisplay EGL_NO_DISPLAY = null;
    EGLSurface EGL_NO_SURFACE = null;

    boolean eglChooseConfig(EGLDisplay display, int[] attribList, EGLConfig[] configs, int configSize, int[] numConfig);
    boolean eglCopyBuffers(EGLDisplay display, EGLSurface surface, Object nativePixmap);
    EGLContext eglCreateContext(EGLDisplay display, EGLConfig config, EGLContext shareContext, int[] attribList);
    EGLSurface eglCreatePbufferSurface(EGLDisplay display, EGLConfig config, int[] attribList);
    EGLSurface eglCreatePixmapSurface(EGLDisplay display, EGLConfig config, Object nativePixmap, int[] attribList);
    EGLSurface eglCreateWindowSurface(EGLDisplay display, EGLConfig config, Object nativeWindow, int[] attribList);
    boolean eglDestroyContext(EGLDisplay display, EGLContext context);
    boolean eglDestroySurface(EGLDisplay display, EGLSurface surface);
    boolean eglGetConfigAttrib(EGLDisplay display, EGLConfig config, int attribute, int[] value);
    boolean eglGetConfigs(EGLDisplay display, EGLConfig[] configs, int configSize, int[] numConfig);
    EGLContext eglGetCurrentContext();
    EGLDisplay eglGetCurrentDisplay();
    EGLSurface eglGetCurrentSurface(int readdraw);
    EGLDisplay eglGetDisplay(Object nativeDisplay);
    int eglGetError();
    boolean eglInitialize(EGLDisplay display, int[] majorMinor);
    boolean eglMakeCurrent(EGLDisplay display, EGLSurface draw, EGLSurface read, EGLContext context);
    boolean eglQueryContext(EGLDisplay display, EGLContext context, int attribute, int[] value);
    String eglQueryString(EGLDisplay display, int name);
    boolean eglQuerySurface(EGLDisplay display, EGLSurface surface, int attribute, int[] value);
    boolean eglSwapBuffers(EGLDisplay display, EGLSurface surface);
    boolean eglTerminate(EGLDisplay display);
    boolean eglWaitGL();
    boolean eglWaitNative(int engine, Object bindTarget);
}
