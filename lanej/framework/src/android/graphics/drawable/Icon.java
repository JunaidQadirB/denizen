package android.graphics.drawable;

import android.content.Context;
import android.graphics.Bitmap;

/** An image reference: a resource or a bitmap. */
public final class Icon {
    private final int mResId;
    private final Bitmap mBitmap;

    private Icon(int resId, Bitmap bitmap) {
        mResId = resId;
        mBitmap = bitmap;
    }

    public static Icon createWithResource(Context context, int resId) { return new Icon(resId, null); }
    public static Icon createWithResource(String resPackage, int resId) { return new Icon(resId, null); }
    public static Icon createWithBitmap(Bitmap bits) { return new Icon(0, bits); }

    public Drawable loadDrawable(Context context) {
        return mBitmap != null ? new BitmapDrawable(context.getResources(), mBitmap) : context.getDrawable(mResId);
    }
}
