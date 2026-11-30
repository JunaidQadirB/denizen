package android.service.wallpaper;

/**
 * A live wallpaper. A Mac desktop does not host Android wallpapers: the service is never
 * bound, but apps that ship one (often with a settings screen) start and run.
 */
public abstract class WallpaperService extends android.app.Service {
    public static final String SERVICE_INTERFACE = "android.service.wallpaper.WallpaperService";
    public static final String SERVICE_META_DATA = "android.service.wallpaper";

    /** One wallpaper surface; never created here. */
    public class Engine {
        public Engine() {}
        public void onCreate(android.view.SurfaceHolder surfaceHolder) {}
        public void onDestroy() {}
        public void onVisibilityChanged(boolean visible) {}
        public void onSurfaceChanged(android.view.SurfaceHolder holder, int format, int width, int height) {}
        public void onSurfaceCreated(android.view.SurfaceHolder holder) {}
        public void onSurfaceDestroyed(android.view.SurfaceHolder holder) {}
        public void onOffsetsChanged(float xOffset, float yOffset, float xOffsetStep, float yOffsetStep,
                int xPixelOffset, int yPixelOffset) {}
        public void onTouchEvent(android.view.MotionEvent event) {}
        public android.view.SurfaceHolder getSurfaceHolder() { return null; }
        public boolean isVisible() { return false; }
        public boolean isPreview() { return false; }
        public int getDesiredMinimumWidth() { return 0; }
        public int getDesiredMinimumHeight() { return 0; }
        public void setTouchEventsEnabled(boolean enabled) {}
        public void setOffsetNotificationsEnabled(boolean enabled) {}
    }

    public abstract Engine onCreateEngine();

    @Override
    public final android.os.IBinder onBind(android.content.Intent intent) { return null; }
}
