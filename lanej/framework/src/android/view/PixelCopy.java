package android.view;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;

/** Copies a window's or surface's pixels into a Bitmap. Not available here: every request fails. */
public final class PixelCopy {
    public static final int SUCCESS = 0;
    public static final int ERROR_UNKNOWN = 1;
    public static final int ERROR_TIMEOUT = 2;
    public static final int ERROR_SOURCE_NO_DATA = 3;
    public static final int ERROR_SOURCE_INVALID = 4;
    public static final int ERROR_DESTINATION_INVALID = 5;

    public interface OnPixelCopyFinishedListener {
        void onPixelCopyFinished(int copyResult);
    }

    private PixelCopy() {}

    public static void request(Window source, Bitmap dest, OnPixelCopyFinishedListener listener, Handler listenerThread) {
        listenerThread.post(() -> listener.onPixelCopyFinished(ERROR_SOURCE_INVALID));
    }

    public static void request(Window source, Rect srcRect, Bitmap dest, OnPixelCopyFinishedListener listener,
            Handler listenerThread) {
        request(source, dest, listener, listenerThread);
    }

    public static void request(Surface source, Bitmap dest, OnPixelCopyFinishedListener listener, Handler listenerThread) {
        listenerThread.post(() -> listener.onPixelCopyFinished(ERROR_SOURCE_INVALID));
    }
}
