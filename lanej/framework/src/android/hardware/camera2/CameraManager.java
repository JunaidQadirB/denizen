package android.hardware.camera2;

/**
 * Cameras through the camera2 API. Lane J apps see none yet (the Mac's camera is not
 * mapped onto camera2), as on a device without a camera.
 */
public final class CameraManager {
    public abstract static class AvailabilityCallback {
        public void onCameraAvailable(String cameraId) {}
        public void onCameraUnavailable(String cameraId) {}
        public void onCameraAccessPrioritiesChanged() {}
    }

    public abstract static class TorchCallback {
        public void onTorchModeUnavailable(String cameraId) {}
        public void onTorchModeChanged(String cameraId, boolean enabled) {}
    }

    public CameraManager() {}

    public String[] getCameraIdList() throws CameraAccessException { return new String[0]; }

    public void registerAvailabilityCallback(AvailabilityCallback callback, android.os.Handler handler) {}
    public void registerAvailabilityCallback(java.util.concurrent.Executor executor, AvailabilityCallback callback) {}
    public void unregisterAvailabilityCallback(AvailabilityCallback callback) {}
    public void registerTorchCallback(TorchCallback callback, android.os.Handler handler) {}
    public void registerTorchCallback(java.util.concurrent.Executor executor, TorchCallback callback) {}
    public void unregisterTorchCallback(TorchCallback callback) {}

    public void setTorchMode(String cameraId, boolean enabled) throws CameraAccessException {
        throw new IllegalArgumentException("no camera " + cameraId);
    }

    public Object getCameraCharacteristics(String cameraId) throws CameraAccessException {
        throw new IllegalArgumentException("no camera " + cameraId);
    }
}
