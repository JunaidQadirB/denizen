package android.text.style;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;

/** Draws an image in place of the text it covers. */
public class ImageSpan extends DynamicDrawableSpan {
    private Drawable mDrawable;
    private final Context mContext;
    private final int mResourceId;
    private final String mSource;

    public ImageSpan(Context context, Bitmap bitmap) { this(context, bitmap, ALIGN_BOTTOM); }

    public ImageSpan(Context context, Bitmap bitmap, int verticalAlignment) {
        this(context, new BitmapDrawable(context == null ? null : context.getResources(), bitmap), verticalAlignment, null, 0);
        mDrawable.setBounds(0, 0, mDrawable.getIntrinsicWidth(), mDrawable.getIntrinsicHeight());
    }

    public ImageSpan(Drawable drawable) { this(null, drawable, ALIGN_BOTTOM, null, 0); }
    public ImageSpan(Drawable drawable, int verticalAlignment) { this(null, drawable, verticalAlignment, null, 0); }
    public ImageSpan(Drawable drawable, String source) { this(null, drawable, ALIGN_BOTTOM, source, 0); }
    public ImageSpan(Drawable drawable, String source, int verticalAlignment) { this(null, drawable, verticalAlignment, source, 0); }
    public ImageSpan(Context context, Uri uri) { this(context, null, ALIGN_BOTTOM, uri.toString(), 0); }
    public ImageSpan(Context context, Uri uri, int verticalAlignment) { this(context, null, verticalAlignment, uri.toString(), 0); }
    public ImageSpan(Context context, int resourceId) { this(context, null, ALIGN_BOTTOM, null, resourceId); }
    public ImageSpan(Context context, int resourceId, int verticalAlignment) { this(context, null, verticalAlignment, null, resourceId); }

    private ImageSpan(Context context, Drawable drawable, int verticalAlignment, String source, int resourceId) {
        super(verticalAlignment);
        mContext = context;
        mDrawable = drawable;
        mSource = source;
        mResourceId = resourceId;
    }

    @Override
    public Drawable getDrawable() {
        if (mDrawable == null && mContext != null && mResourceId != 0) {
            mDrawable = mContext.getDrawable(mResourceId);
            if (mDrawable != null) mDrawable.setBounds(0, 0, mDrawable.getIntrinsicWidth(), mDrawable.getIntrinsicHeight());
        }
        if (mDrawable == null) {
            mDrawable = new android.graphics.drawable.ColorDrawable(0);  // an image that could not be read draws nothing
        }
        return mDrawable;
    }

    public String getSource() { return mSource; }
}
