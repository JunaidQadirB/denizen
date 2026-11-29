package android.hardware;

/** The deprecated camera API. A Mac's camera is not offered through it: there are no cameras. */
@Deprecated
public class Camera {
    private Camera() {}

    public static int getNumberOfCameras() { return 0; }

    /** As Android when the camera service has no camera. */
    public static Camera open() { throw new RuntimeException("Fail to connect to camera service"); }

    public static Camera open(int cameraId) { return open(); }

    public interface AutoFocusCallback {
        void onAutoFocus(boolean success, Camera camera);
    }

    public interface PreviewCallback {
        void onPreviewFrame(byte[] data, Camera camera);
    }

    public final void release() {}
}
