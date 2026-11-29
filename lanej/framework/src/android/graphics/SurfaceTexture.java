package android.graphics;

/** Frames from a producer (camera, video) as a GL texture. Not available here: no frames arrive. */
public class SurfaceTexture {
    public interface OnFrameAvailableListener {
        void onFrameAvailable(SurfaceTexture surfaceTexture);
    }

    public SurfaceTexture(int texName) {}
    public SurfaceTexture(boolean singleBufferMode) {}

    public void setDefaultBufferSize(int width, int height) {}
    public void setOnFrameAvailableListener(OnFrameAvailableListener listener) {}
    public void updateTexImage() {}
    public long getTimestamp() { return 0; }
    public void release() {}
    public boolean isReleased() { return false; }
}
