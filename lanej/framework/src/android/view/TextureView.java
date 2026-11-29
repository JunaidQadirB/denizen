package android.view;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.util.AttributeSet;

/**
 * A view showing a producer's frames (video, camera) as part of the view tree. No producer
 * draws here yet, so the surface never becomes available and the view shows nothing.
 */
public class TextureView extends View {
    public interface SurfaceTextureListener {
        void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height);
        void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height);
        boolean onSurfaceTextureDestroyed(SurfaceTexture surface);
        void onSurfaceTextureUpdated(SurfaceTexture surface);
    }

    private SurfaceTextureListener mListener;

    public TextureView(Context context) { this(context, null); }
    public TextureView(Context context, AttributeSet attrs) { super(context, attrs); }
    public TextureView(Context context, AttributeSet attrs, int defStyleAttr) { super(context, attrs); }
    public TextureView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) { super(context, attrs); }

    public void setSurfaceTextureListener(SurfaceTextureListener listener) { mListener = listener; }
    public SurfaceTextureListener getSurfaceTextureListener() { return mListener; }
    public boolean isAvailable() { return false; }
    public SurfaceTexture getSurfaceTexture() { return null; }
    public void setSurfaceTexture(SurfaceTexture surfaceTexture) {}
    public Bitmap getBitmap() { return null; }
    public Bitmap getBitmap(int width, int height) { return null; }
    public void setOpaque(boolean opaque) {}
}
