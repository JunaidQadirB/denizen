package android.graphics.drawable;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PorterDuff;
import android.net.Uri;

/** An image reference: a resource, a bitmap, encoded bytes or a content URI. */
public final class Icon {
    public static final int TYPE_BITMAP = 1;
    public static final int TYPE_RESOURCE = 2;
    public static final int TYPE_DATA = 3;
    public static final int TYPE_URI = 4;
    public static final int TYPE_ADAPTIVE_BITMAP = 5;
    public static final int TYPE_URI_ADAPTIVE_BITMAP = 6;

    private final int mType;
    private final int mResId;
    private final String mResPackage;
    private Bitmap mBitmap;
    private final Uri mUri;
    private ColorStateList mTint;
    private PorterDuff.Mode mTintMode = PorterDuff.Mode.SRC_IN;

    private Icon(int type, int resId, String resPackage, Bitmap bitmap, Uri uri) {
        mType = type;
        mResId = resId;
        mResPackage = resPackage;
        mBitmap = bitmap;
        mUri = uri;
    }

    public static Icon createWithResource(Context context, int resId) {
        return new Icon(TYPE_RESOURCE, resId, context.getPackageName(), null, null);
    }
    public static Icon createWithResource(String resPackage, int resId) {
        return new Icon(TYPE_RESOURCE, resId, resPackage, null, null);
    }
    public static Icon createWithBitmap(Bitmap bits) { return new Icon(TYPE_BITMAP, 0, null, bits, null); }
    public static Icon createWithAdaptiveBitmap(Bitmap bits) { return new Icon(TYPE_ADAPTIVE_BITMAP, 0, null, bits, null); }
    public static Icon createWithData(byte[] data, int offset, int length) {
        return new Icon(TYPE_DATA, 0, null, BitmapFactory.decodeByteArray(data, offset, length), null);
    }
    public static Icon createWithContentUri(String uri) { return new Icon(TYPE_URI, 0, null, null, Uri.parse(uri)); }
    public static Icon createWithContentUri(Uri uri) { return new Icon(TYPE_URI, 0, null, null, uri); }
    public static Icon createWithAdaptiveBitmapContentUri(Uri uri) {
        return new Icon(TYPE_URI_ADAPTIVE_BITMAP, 0, null, null, uri);
    }
    public static Icon createWithAdaptiveBitmapContentUri(String uri) {
        return createWithAdaptiveBitmapContentUri(Uri.parse(uri));
    }

    public int getType() { return mType; }
    public int getResId() { return mResId; }
    public String getResPackage() { return mResPackage; }
    public Uri getUri() { return mUri; }

    public Icon setTint(int tint) { return setTintList(ColorStateList.valueOf(tint)); }
    public Icon setTintList(ColorStateList tintList) { mTint = tintList; return this; }
    public Icon setTintMode(PorterDuff.Mode mode) { mTintMode = mode; return this; }

    public Drawable loadDrawable(Context context) {
        Drawable d;
        if (mBitmap != null) {
            d = new BitmapDrawable(context.getResources(), mBitmap);
        } else if (mType == TYPE_RESOURCE) {
            d = context.getDrawable(mResId);
        } else {
            return null;  // content URIs aren't resolved here
        }
        if (d != null && mTint != null) {
            d = d.mutate();
            d.setTintList(mTint);
            d.setTintMode(mTintMode);
        }
        return d;
    }
}
