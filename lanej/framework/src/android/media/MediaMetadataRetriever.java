package android.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;
import java.util.Map;

/**
 * Reads a media file's metadata and frames. Denizen does not parse media metadata yet: a data
 * source that exists is accepted (a missing one fails as on Android), every extractMetadata key
 * answers null and no frame or embedded picture is decoded, as for a file that carries none.
 */
public class MediaMetadataRetriever implements AutoCloseable {
    public static final int OPTION_PREVIOUS_SYNC = 0x00;
    public static final int OPTION_NEXT_SYNC = 0x01;
    public static final int OPTION_CLOSEST_SYNC = 0x02;
    public static final int OPTION_CLOSEST = 0x03;
    public static final int METADATA_KEY_CD_TRACK_NUMBER = 0;
    public static final int METADATA_KEY_ALBUM = 1;
    public static final int METADATA_KEY_ARTIST = 2;
    public static final int METADATA_KEY_AUTHOR = 3;
    public static final int METADATA_KEY_COMPOSER = 4;
    public static final int METADATA_KEY_DATE = 5;
    public static final int METADATA_KEY_GENRE = 6;
    public static final int METADATA_KEY_TITLE = 7;
    public static final int METADATA_KEY_YEAR = 8;
    public static final int METADATA_KEY_DURATION = 9;
    public static final int METADATA_KEY_NUM_TRACKS = 10;
    public static final int METADATA_KEY_WRITER = 11;
    public static final int METADATA_KEY_MIMETYPE = 12;
    public static final int METADATA_KEY_ALBUMARTIST = 13;
    public static final int METADATA_KEY_DISC_NUMBER = 14;
    public static final int METADATA_KEY_COMPILATION = 15;
    public static final int METADATA_KEY_HAS_AUDIO = 16;
    public static final int METADATA_KEY_HAS_VIDEO = 17;
    public static final int METADATA_KEY_VIDEO_WIDTH = 18;
    public static final int METADATA_KEY_VIDEO_HEIGHT = 19;
    public static final int METADATA_KEY_BITRATE = 20;
    public static final int METADATA_KEY_LOCATION = 23;
    public static final int METADATA_KEY_VIDEO_ROTATION = 24;
    public static final int METADATA_KEY_CAPTURE_FRAMERATE = 25;
    public static final int METADATA_KEY_HAS_IMAGE = 26;
    public static final int METADATA_KEY_IMAGE_COUNT = 27;
    public static final int METADATA_KEY_VIDEO_FRAME_COUNT = 32;
    public static final int METADATA_KEY_SAMPLERATE = 38;
    public static final int METADATA_KEY_BITS_PER_SAMPLE = 39;

    private boolean mHasSource;

    public MediaMetadataRetriever() {}

    public void setDataSource(String path) throws IllegalArgumentException {
        if (path == null) throw new IllegalArgumentException("null path");
        if (!path.contains("://") && !new File(path).isFile()) {
            throw new IllegalArgumentException("setDataSource failed: status = 0x80000000");
        }
        mHasSource = true;
    }

    public void setDataSource(String uri, Map<String, String> headers) throws IllegalArgumentException {
        setDataSource(uri);
    }

    public void setDataSource(FileDescriptor fd, long offset, long length) throws IllegalArgumentException {
        if (fd == null || !fd.valid()) throw new IllegalArgumentException("not a valid file descriptor");
        mHasSource = true;
    }

    public void setDataSource(FileDescriptor fd) throws IllegalArgumentException {
        setDataSource(fd, 0, 0x7ffffffffffffffL);
    }

    public void setDataSource(Context context, Uri uri) throws IllegalArgumentException, SecurityException {
        if (uri == null) throw new IllegalArgumentException("null uri");
        if ("file".equals(uri.getScheme()) || uri.getScheme() == null) {
            setDataSource(uri.getPath());
            return;
        }
        try (java.io.InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalArgumentException("could not open " + uri);
            mHasSource = true;
        } catch (IOException e) {
            throw new IllegalArgumentException("could not open " + uri, e);
        }
    }

    public void setDataSource(MediaDataSource dataSource) throws IllegalArgumentException {
        if (dataSource == null) throw new IllegalArgumentException("null MediaDataSource");
        mHasSource = true;
    }

    private void checkSource() {
        if (!mHasSource) throw new IllegalStateException("No data source set");
    }

    public String extractMetadata(int keyCode) {
        checkSource();
        return null;
    }

    public Bitmap getFrameAtTime(long timeUs, int option) { checkSource(); return null; }
    public Bitmap getFrameAtTime(long timeUs) { return getFrameAtTime(timeUs, OPTION_CLOSEST_SYNC); }
    public Bitmap getFrameAtTime() { return getFrameAtTime(-1, OPTION_CLOSEST_SYNC); }
    public Bitmap getScaledFrameAtTime(long timeUs, int option, int dstWidth, int dstHeight) { checkSource(); return null; }
    public Bitmap getFrameAtIndex(int frameIndex) { checkSource(); return null; }
    public Bitmap getImageAtIndex(int imageIndex) { checkSource(); return null; }
    public Bitmap getPrimaryImage() { checkSource(); return null; }
    public byte[] getEmbeddedPicture() { checkSource(); return null; }

    public void release() throws IOException { mHasSource = false; }

    @Override
    public void close() throws IOException { release(); }
}
