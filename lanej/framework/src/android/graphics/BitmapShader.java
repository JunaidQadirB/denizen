package android.graphics;

/** Fills with a bitmap, its top-left at the origin (move it with the local matrix). */
public class BitmapShader extends Shader {
    final Bitmap mBitmap;
    final TileMode mTileX, mTileY;

    public BitmapShader(Bitmap bitmap, TileMode tileX, TileMode tileY) {
        mBitmap = bitmap;
        mTileX = tileX;
        mTileY = tileY;
    }

    @Override
    void fill(Canvas canvas) {
        boolean tiles = mTileX == TileMode.REPEAT || mTileX == TileMode.MIRROR
                || mTileY == TileMode.REPEAT || mTileY == TileMode.MIRROR;
        if (tiles) {
            canvas.drawTiledBitmap(mBitmap);
        } else {
            canvas.drawBitmap(mBitmap, 0, 0, null);
        }
    }
}
