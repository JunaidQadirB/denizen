package javax.microedition.khronos.egl;

import javax.microedition.khronos.opengles.GL;

/** An EGL rendering context. There is no EGL here, so getEGL and getGL have nothing to return. */
public abstract class EGLContext {
    public static EGL getEGL() {
        throw new UnsupportedOperationException("EGL is not available");
    }

    public abstract GL getGL();
}
