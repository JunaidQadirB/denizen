package android.graphics;

import android.content.ContentResolver;
import android.content.res.Resources;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.Size;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Decodes images (API 28). Sources are read in full and decoded with BitmapFactory; the header
 * listener sees the image's size and may not resize it (the decode is always at full size).
 */
public final class ImageDecoder implements AutoCloseable {
    public static final int ALLOCATOR_DEFAULT = 0;
    public static final int ALLOCATOR_SOFTWARE = 1;

    /** Where an image comes from. */
    public abstract static class Source {
        Source() {}

        abstract byte[] readAll() throws IOException;

        Resources resources() { return null; }
    }

    private static final class BytesSource extends Source {
        private final byte[] mBytes;

        BytesSource(byte[] bytes) { mBytes = bytes; }

        @Override
        byte[] readAll() { return mBytes; }
    }

    private static final class StreamSource extends Source {
        private final java.util.concurrent.Callable<InputStream> mOpen;
        private final Resources mResources;

        StreamSource(java.util.concurrent.Callable<InputStream> open, Resources resources) {
            mOpen = open;
            mResources = resources;
        }

        @Override
        byte[] readAll() throws IOException {
            try (InputStream in = mOpen.call()) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[16384];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                return out.toByteArray();
            } catch (IOException e) {
                throw e;
            } catch (Exception e) {
                throw new IOException(e);
            }
        }

        @Override
        Resources resources() { return mResources; }
    }

    /** What the header says about the image. */
    public static class ImageInfo {
        private final Size mSize;
        private final String mMimeType;

        ImageInfo(Size size, String mimeType) {
            mSize = size;
            mMimeType = mimeType;
        }

        public Size getSize() { return mSize; }
        public String getMimeType() { return mMimeType; }
        public boolean isAnimated() { return false; }
    }

    public static final class DecodeException extends IOException {
        public static final int SOURCE_EXCEPTION = 1;
        public static final int SOURCE_INCOMPLETE = 2;
        public static final int SOURCE_MALFORMED_DATA = 3;

        private final int mError;
        private final Source mSource;

        DecodeException(int error, String msg, Throwable cause, Source source) {
            super(msg, cause);
            mError = error;
            mSource = source;
        }

        public int getError() { return mError; }
        public Source getSource() { return mSource; }
    }

    public interface OnHeaderDecodedListener {
        void onHeaderDecoded(ImageDecoder decoder, ImageInfo info, Source source);
    }

    public interface OnPartialImageListener {
        boolean onPartialImage(DecodeException exception);
    }

    private ImageDecoder() {}

    public static Source createSource(byte[] data) { return new BytesSource(data); }

    public static Source createSource(byte[] data, int offset, int length) {
        return new BytesSource(java.util.Arrays.copyOfRange(data, offset, offset + length));
    }

    public static Source createSource(ByteBuffer buffer) {
        ByteBuffer b = buffer.slice();
        byte[] bytes = new byte[b.remaining()];
        b.get(bytes);
        return new BytesSource(bytes);
    }

    public static Source createSource(File file) { return new StreamSource(() -> new java.io.FileInputStream(file), null); }

    public static Source createSource(ContentResolver cr, Uri uri) { return new StreamSource(() -> cr.openInputStream(uri), null); }

    public static Source createSource(Resources res, int resId) {
        return new StreamSource(() -> res.openRawResource(resId), res);
    }

    public static Bitmap decodeBitmap(Source src) throws IOException { return decodeBitmap(src, null); }

    public static Bitmap decodeBitmap(Source src, OnHeaderDecodedListener listener) throws IOException {
        byte[] bytes = src.readAll();
        if (listener != null) {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            ImageDecoder decoder = new ImageDecoder();
            listener.onHeaderDecoded(decoder, new ImageInfo(new Size(bounds.outWidth, bounds.outHeight), bounds.outMimeType), src);
        }
        Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        if (bitmap == null) throw new DecodeException(DecodeException.SOURCE_MALFORMED_DATA, "Failed to decode image", null, src);
        return bitmap;
    }

    public static Drawable decodeDrawable(Source src) throws IOException { return decodeDrawable(src, null); }

    public static Drawable decodeDrawable(Source src, OnHeaderDecodedListener listener) throws IOException {
        return new BitmapDrawable(src.resources(), decodeBitmap(src, listener));
    }

    public void setTargetSize(int width, int height) {}
    public void setAllocator(int allocator) {}
    public void setMutableRequired(boolean mutable) {}
    public void setOnPartialImageListener(OnPartialImageListener listener) {}

    @Override
    public void close() {}
}
