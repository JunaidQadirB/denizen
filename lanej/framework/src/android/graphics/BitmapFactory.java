package android.graphics;

import android.content.res.Resources;
import android.util.TypedValue;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Decodes images (PNG, JPEG, WebP, ... via ImageIO) into Bitmaps. */
public class BitmapFactory {
    /** Decoding options; only the density fields and inJustDecodeBounds are honoured. */
    public static class Options {
        public boolean inJustDecodeBounds;
        public int inSampleSize = 1;
        public int inDensity;
        public int inTargetDensity;
        public boolean inScaled = true;
        public Bitmap.Config inPreferredConfig = Bitmap.Config.ARGB_8888;
        public int outWidth;
        public int outHeight;
        public String outMimeType;
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length) {
        return decodeByteArray(data, offset, length, null);
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length, Options opts) {
        int[] size = new int[2];
        long image = Bitmap.nativeDecode(data, offset, length, size);
        if (image == 0) {
            return null;
        }
        Bitmap bitmap = new Bitmap(image, size[0], size[1]);
        bitmap.setNinePatchChunk(NinePatchChunk.find(data, offset, length));
        if (opts != null) {
            opts.outWidth = size[0];
            opts.outHeight = size[1];
            opts.outMimeType = "image/png";
            if (opts.inDensity != 0) {
                bitmap.setDensity(opts.inDensity);
            }
            if (opts.inJustDecodeBounds) {
                bitmap.recycle();
                return null;
            }
        }
        return bitmap;
    }

    public static Bitmap decodeStream(InputStream is) {
        return decodeStream(is, null, null);
    }

    public static Bitmap decodeStream(InputStream is, Rect outPadding, Options opts) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = is.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            byte[] data = out.toByteArray();
            return decodeByteArray(data, 0, data.length, opts);
        } catch (IOException e) {
            return null;
        }
    }

    public static Bitmap decodeFile(String pathName) {
        try (FileInputStream in = new FileInputStream(pathName)) {
            return decodeStream(in);
        } catch (IOException e) {
            return null;
        }
    }

    public static Bitmap decodeResource(Resources res, int id) {
        return decodeResource(res, id, null);
    }

    public static Bitmap decodeResource(Resources res, int id, Options opts) {
        TypedValue value = new TypedValue();
        res.getValue(id, value, true);
        try (InputStream in = res.openRawResource(id)) {
            Bitmap b = decodeStream(in, null, opts);
            if (b != null) {
                b.setDensity(value.density == TypedValue.DENSITY_DEFAULT ? 160
                        : value.density == TypedValue.DENSITY_NONE ? res.getDisplayMetrics().densityDpi
                        : value.density);
            }
            return b;
        } catch (IOException e) {
            return null;
        }
    }
}
