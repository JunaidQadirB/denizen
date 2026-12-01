package android.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import java.io.IOException;
import java.io.InputStream;

/**
 * The system wallpaper. An app's window on the Mac has no Android wallpaper behind it, so this
 * answers as a device that does not support wallpapers (isWallpaperSupported false): there is
 * no wallpaper to read, setting one is not allowed and does nothing, and no live wallpaper runs.
 */
public class WallpaperManager {
    public static final String ACTION_CHANGE_LIVE_WALLPAPER = "android.service.wallpaper.CHANGE_LIVE_WALLPAPER";
    public static final String ACTION_LIVE_WALLPAPER_CHOOSER = "android.service.wallpaper.LIVE_WALLPAPER_CHOOSER";
    public static final String ACTION_CROP_AND_SET_WALLPAPER = "android.service.wallpaper.CROP_AND_SET_WALLPAPER";
    public static final String EXTRA_LIVE_WALLPAPER_COMPONENT = "android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT";
    public static final String WALLPAPER_PREVIEW_META_DATA = "android.wallpaper.preview";
    public static final String COMMAND_TAP = "android.wallpaper.tap";
    public static final String COMMAND_SECONDARY_TAP = "android.wallpaper.secondaryTap";
    public static final String COMMAND_DROP = "android.home.drop";
    public static final int FLAG_SYSTEM = 1;
    public static final int FLAG_LOCK = 2;

    private static WallpaperManager sInstance;

    /** @hide Created by ContextImpl. */
    public WallpaperManager() {}

    public static synchronized WallpaperManager getInstance(Context context) {
        if (sInstance == null) sInstance = new WallpaperManager();
        return sInstance;
    }

    public boolean isWallpaperSupported() { return false; }
    public boolean isSetWallpaperAllowed() { return false; }

    /** No wallpaper to show: null, as peekDrawable returns when there is none. */
    public Drawable getDrawable() { return null; }
    public Drawable getDrawable(int which) { return null; }
    public Drawable peekDrawable() { return null; }
    public Drawable peekDrawable(int which) { return null; }
    public Drawable getFastDrawable() { return null; }
    public Drawable peekFastDrawable() { return null; }
    public Drawable getBuiltInDrawable() { return null; }
    public Drawable getBuiltInDrawable(int which) { return null; }
    public android.os.ParcelFileDescriptor getWallpaperFile(int which) { return null; }
    public WallpaperInfo getWallpaperInfo() { return null; }
    public int getWallpaperId(int which) { return -1; }
    public int getDesiredMinimumWidth() { return 0; }
    public int getDesiredMinimumHeight() { return 0; }
    public WallpaperColors getWallpaperColors(int which) { return null; }

    /** Not allowed here: the call does nothing, as on a device where wallpapers are unsupported. */
    public void setBitmap(Bitmap bitmap) throws IOException {}
    public int setBitmap(Bitmap fullImage, Rect visibleCropHint, boolean allowBackup) throws IOException { return 0; }
    public int setBitmap(Bitmap fullImage, Rect visibleCropHint, boolean allowBackup, int which) throws IOException { return 0; }
    public void setResource(int resid) throws IOException {}
    public int setResource(int resid, int which) throws IOException { return 0; }
    public void setStream(InputStream bitmapData) throws IOException {}
    public int setStream(InputStream bitmapData, Rect visibleCropHint, boolean allowBackup) throws IOException { return 0; }
    public int setStream(InputStream bitmapData, Rect visibleCropHint, boolean allowBackup, int which) throws IOException { return 0; }
    public void clear() throws IOException {}
    public void clear(int which) throws IOException {}
    public void suggestDesiredDimensions(int minimumWidth, int minimumHeight) {}
    public void setDisplayPadding(Rect padding) {}
    public void setWallpaperOffsets(android.os.IBinder windowToken, float xOffset, float yOffset) {}
    public void setWallpaperOffsetSteps(float xStep, float yStep) {}
    public void sendWallpaperCommand(android.os.IBinder windowToken, String action, int x, int y, int z, android.os.Bundle extras) {}
    public void clearWallpaperOffsets(android.os.IBinder windowToken) {}
    public void forgetLoadedWallpaper() {}

    /** No crop activity is installed. */
    public Intent getCropAndSetWallpaperIntent(android.net.Uri imageUri) {
        throw new IllegalArgumentException("Cannot use passed URI to set wallpaper; check that the type returned by ContentProvider matches image/*");
    }

    public void addOnColorsChangedListener(OnColorsChangedListener listener, android.os.Handler handler) {}
    public void removeOnColorsChangedListener(OnColorsChangedListener callback) {}

    public interface OnColorsChangedListener {
        void onColorsChanged(WallpaperColors colors, int which);
    }

}
