package android.provider;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Set;

/**
 * The media provider's contract. The Mac's photo, video and music libraries are not shared with
 * apps, so the "media" authority answers as a device with no media: queries return empty cursors
 * (EmptySystemProvider) and inserts return null. The URIs and column names are Android's.
 */
public final class MediaStore {
    public static final String AUTHORITY = "media";
    public static final Uri AUTHORITY_URI = Uri.parse("content://" + AUTHORITY);

    public static final String VOLUME_INTERNAL = "internal";
    public static final String VOLUME_EXTERNAL = "external";
    public static final String VOLUME_EXTERNAL_PRIMARY = "external_primary";

    public static final String ACTION_IMAGE_CAPTURE = "android.media.action.IMAGE_CAPTURE";
    public static final String ACTION_IMAGE_CAPTURE_SECURE = "android.media.action.IMAGE_CAPTURE_SECURE";
    public static final String ACTION_VIDEO_CAPTURE = "android.media.action.VIDEO_CAPTURE";
    public static final String ACTION_PICK_IMAGES = "android.provider.action.PICK_IMAGES";
    public static final String INTENT_ACTION_STILL_IMAGE_CAMERA = "android.media.action.STILL_IMAGE_CAMERA";
    public static final String INTENT_ACTION_VIDEO_CAMERA = "android.media.action.VIDEO_CAMERA";
    public static final String INTENT_ACTION_MUSIC_PLAYER = "android.intent.action.MUSIC_PLAYER";
    public static final String INTENT_ACTION_MEDIA_SEARCH = "android.intent.action.MEDIA_SEARCH";
    public static final String INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH = "android.media.action.MEDIA_PLAY_FROM_SEARCH";
    public static final String INTENT_ACTION_TEXT_OPEN_FROM_SEARCH = "android.media.action.TEXT_OPEN_FROM_SEARCH";
    public static final String INTENT_ACTION_VIDEO_PLAY_FROM_SEARCH = "android.media.action.VIDEO_PLAY_FROM_SEARCH";
    public static final String EXTRA_OUTPUT = "output";
    public static final String EXTRA_VIDEO_QUALITY = "android.intent.extra.videoQuality";
    public static final String EXTRA_SIZE_LIMIT = "android.intent.extra.sizeLimit";
    public static final String EXTRA_DURATION_LIMIT = "android.intent.extra.durationLimit";
    public static final String EXTRA_SCREEN_ORIENTATION = "android.intent.extra.screenOrientation";
    public static final String EXTRA_FULL_SCREEN = "android.intent.extra.fullScreen";
    public static final String EXTRA_SHOW_ACTION_ICONS = "android.intent.extra.showActionIcons";
    public static final String EXTRA_FINISH_ON_COMPLETION = "android.intent.extra.finishOnCompletion";
    public static final String EXTRA_MEDIA_TITLE = "android.intent.extra.title";
    public static final String EXTRA_MEDIA_ARTIST = "android.intent.extra.artist";
    public static final String EXTRA_MEDIA_ALBUM = "android.intent.extra.album";
    public static final String EXTRA_MEDIA_FOCUS = "android.intent.extra.focus";
    public static final String EXTRA_PICK_IMAGES_MAX = "android.provider.extra.PICK_IMAGES_MAX";
    public static final String MEDIA_SCANNER_VOLUME = "volume";
    public static final String MEDIA_IGNORE_FILENAME = ".nomedia";
    public static final String UNKNOWN_STRING = "<unknown>";
    public static final String QUERY_ARG_MATCH_PENDING = "android:query-arg-match-pending";
    public static final String QUERY_ARG_MATCH_TRASHED = "android:query-arg-match-trashed";
    public static final String QUERY_ARG_MATCH_FAVORITE = "android:query-arg-match-favorite";
    public static final int MATCH_DEFAULT = 0;
    public static final int MATCH_INCLUDE = 1;
    public static final int MATCH_EXCLUDE = 2;
    public static final int MATCH_ONLY = 3;

    private MediaStore() {}

    /** The media library's version: it never changes, as there is nothing in it. */
    public static String getVersion(Context context) { return "1"; }
    public static String getVersion(Context context, String volumeName) { return "1"; }
    public static long getGeneration(Context context, String volumeName) { return 0; }

    public static Set<String> getExternalVolumeNames(Context context) {
        return Collections.singleton(VOLUME_EXTERNAL_PRIMARY);
    }

    public static Set<String> getRecentExternalVolumeNames(Context context) { return getExternalVolumeNames(context); }

    public static String getVolumeName(Uri uri) {
        java.util.List<String> segments = uri.getPathSegments();
        if (!AUTHORITY.equals(uri.getAuthority()) || segments == null || segments.isEmpty()) {
            throw new IllegalArgumentException("Missing volume name: " + uri);
        }
        return segments.get(0);
    }

    public static Uri getMediaUri(Context context, Uri documentUri) { return null; }
    public static Uri getDocumentUri(Context context, Uri mediaUri) { return null; }
    public static Uri getMediaScannerUri() { return AUTHORITY_URI.buildUpon().appendPath("none").appendPath("media_scanner").build(); }
    public static boolean canManageMedia(Context context) { return false; }
    public static Uri setIncludePending(Uri uri) { return uri; }
    public static Uri setRequireOriginal(Uri uri) { return uri; }

    static Uri contentUri(String volumeName, String... path) {
        Uri.Builder b = AUTHORITY_URI.buildUpon().appendPath(volumeName);
        for (String p : path) b.appendPath(p);
        return b.build();
    }

    /** Columns every media table has. */
    public interface MediaColumns extends BaseColumns {
        String DATA = "_data";
        String SIZE = "_size";
        String DISPLAY_NAME = "_display_name";
        String TITLE = "title";
        String DATE_ADDED = "date_added";
        String DATE_MODIFIED = "date_modified";
        String DATE_TAKEN = "datetaken";
        String DATE_EXPIRES = "date_expires";
        String MIME_TYPE = "mime_type";
        String WIDTH = "width";
        String HEIGHT = "height";
        String ORIENTATION = "orientation";
        String DURATION = "duration";
        String IS_PENDING = "is_pending";
        String IS_TRASHED = "is_trashed";
        String IS_FAVORITE = "is_favorite";
        String IS_DOWNLOAD = "is_download";
        String IS_DRM = "is_drm";
        String RELATIVE_PATH = "relative_path";
        String VOLUME_NAME = "volume_name";
        String OWNER_PACKAGE_NAME = "owner_package_name";
        String BUCKET_ID = "bucket_id";
        String BUCKET_DISPLAY_NAME = "bucket_display_name";
        String DOCUMENT_ID = "document_id";
        String INSTANCE_ID = "instance_id";
        String ALBUM = "album";
        String ARTIST = "artist";
        String AUTHOR = "author";
        String COMPOSER = "composer";
        String GENRE = "genre";
        String YEAR = "year";
        String RESOLUTION = "resolution";
        String GENERATION_ADDED = "generation_added";
        String GENERATION_MODIFIED = "generation_modified";
        String CD_TRACK_NUMBER = "cd_track_number";
        String NUM_TRACKS = "num_tracks";
        String BITRATE = "bitrate";
        String CAPTURE_FRAMERATE = "capture_framerate";
    }

    /** Every file the media provider indexes. */
    public static final class Files {
        private Files() {}

        public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "file"); }
        public static Uri getContentUri(String volumeName, long rowId) {
            return android.content.ContentUris.withAppendedId(getContentUri(volumeName), rowId);
        }

        public interface FileColumns extends MediaColumns {
            String MEDIA_TYPE = "media_type";
            String PARENT = "parent";
            String MIME_TYPE = "mime_type";
            int MEDIA_TYPE_NONE = 0;
            int MEDIA_TYPE_IMAGE = 1;
            int MEDIA_TYPE_AUDIO = 2;
            int MEDIA_TYPE_VIDEO = 3;
            int MEDIA_TYPE_PLAYLIST = 4;
            int MEDIA_TYPE_SUBTITLE = 5;
            int MEDIA_TYPE_DOCUMENT = 6;
        }
    }

    /** Downloaded files. */
    public static final class Downloads implements DownloadColumns {
        private Downloads() {}

        public static final Uri INTERNAL_CONTENT_URI = getContentUri(VOLUME_INTERNAL);
        public static final Uri EXTERNAL_CONTENT_URI = getContentUri(VOLUME_EXTERNAL);
        public static final String CONTENT_TYPE = "vnd.android.cursor.dir/download";

        public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "downloads"); }
        public static Uri getContentUri(String volumeName, long id) {
            return android.content.ContentUris.withAppendedId(getContentUri(volumeName), id);
        }
    }

    public interface DownloadColumns extends MediaColumns {
        String DOWNLOAD_URI = "_download_uri";
        String REFERER_URI = "_referer_uri";
    }

    public static final class Images {
        private Images() {}

        public interface ImageColumns extends MediaColumns {
            String DESCRIPTION = "description";
            String PICASA_ID = "picasa_id";
            String IS_PRIVATE = "isprivate";
            String LATITUDE = "latitude";
            String LONGITUDE = "longitude";
            String MINI_THUMB_MAGIC = "mini_thumb_magic";
            String EXPOSURE_TIME = "exposure_time";
            String F_NUMBER = "f_number";
            String ISO = "iso";
            String SCENE_CAPTURE_TYPE = "scene_capture_type";
        }

        public static final class Media implements ImageColumns {
            private Media() {}

            public static final Uri INTERNAL_CONTENT_URI = getContentUri(VOLUME_INTERNAL);
            public static final Uri EXTERNAL_CONTENT_URI = getContentUri(VOLUME_EXTERNAL);
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/image";
            public static final String DEFAULT_SORT_ORDER = BUCKET_DISPLAY_NAME;

            public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "images", "media"); }
            public static Uri getContentUri(String volumeName, long id) {
                return android.content.ContentUris.withAppendedId(getContentUri(volumeName), id);
            }

            public static Cursor query(ContentResolver cr, Uri uri, String[] projection) {
                return cr.query(uri, projection, null, null, DEFAULT_SORT_ORDER);
            }

            public static Cursor query(ContentResolver cr, Uri uri, String[] projection, String where, String orderBy) {
                return cr.query(uri, projection, where, null, orderBy == null ? DEFAULT_SORT_ORDER : orderBy);
            }

            public static Cursor query(ContentResolver cr, Uri uri, String[] projection, String selection,
                    String[] selectionArgs, String orderBy) {
                return cr.query(uri, projection, selection, selectionArgs, orderBy == null ? DEFAULT_SORT_ORDER : orderBy);
            }

            /** Decodes the image at url (any URI the resolver can open). */
            public static Bitmap getBitmap(ContentResolver cr, Uri url) throws FileNotFoundException, IOException {
                try (InputStream input = cr.openInputStream(url)) {
                    return BitmapFactory.decodeStream(input);
                }
            }

            /** There is no photo library to add to: null, as Android returns when the insert fails. */
            public static String insertImage(ContentResolver cr, String imagePath, String name, String description)
                    throws FileNotFoundException {
                return null;
            }

            public static String insertImage(ContentResolver cr, Bitmap source, String title, String description) {
                return null;
            }
        }

        public static class Thumbnails implements BaseColumns {
            public static final Uri INTERNAL_CONTENT_URI = getContentUri(VOLUME_INTERNAL);
            public static final Uri EXTERNAL_CONTENT_URI = getContentUri(VOLUME_EXTERNAL);
            public static final String DATA = "_data";
            public static final String IMAGE_ID = "image_id";
            public static final String KIND = "kind";
            public static final String WIDTH = "width";
            public static final String HEIGHT = "height";
            public static final String THUMB_DATA = "thumb_data";
            public static final String DEFAULT_SORT_ORDER = "image_id ASC";
            public static final int MINI_KIND = 1;
            public static final int FULL_SCREEN_KIND = 2;
            public static final int MICRO_KIND = 3;

            public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "images", "thumbnails"); }

            public static Cursor queryMiniThumbnails(ContentResolver cr, Uri uri, int kind, String[] projection) {
                return cr.query(uri, projection, "kind = " + kind, null, DEFAULT_SORT_ORDER);
            }

            public static Bitmap getThumbnail(ContentResolver cr, long origId, int kind, BitmapFactory.Options options) {
                return null;
            }

            public static void cancelThumbnailRequest(ContentResolver cr, long origId) {}
        }
    }

    public static final class Video {
        private Video() {}

        public static final String DEFAULT_SORT_ORDER = MediaColumns.DISPLAY_NAME;

        public static Cursor query(ContentResolver cr, Uri uri, String[] projection) {
            return cr.query(uri, projection, null, null, DEFAULT_SORT_ORDER);
        }

        public interface VideoColumns extends MediaColumns {
            String DESCRIPTION = "description";
            String LANGUAGE = "language";
            String CATEGORY = "category";
            String TAGS = "tags";
            String IS_PRIVATE = "isprivate";
            String LATITUDE = "latitude";
            String LONGITUDE = "longitude";
            String BOOKMARK = "bookmark";
            String COLOR_STANDARD = "color_standard";
            String COLOR_TRANSFER = "color_transfer";
            String COLOR_RANGE = "color_range";
            String MINI_THUMB_MAGIC = "mini_thumb_magic";
        }

        public static final class Media implements VideoColumns {
            private Media() {}

            public static final Uri INTERNAL_CONTENT_URI = getContentUri(VOLUME_INTERNAL);
            public static final Uri EXTERNAL_CONTENT_URI = getContentUri(VOLUME_EXTERNAL);
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/video";
            public static final String DEFAULT_SORT_ORDER = TITLE;

            public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "video", "media"); }
            public static Uri getContentUri(String volumeName, long id) {
                return android.content.ContentUris.withAppendedId(getContentUri(volumeName), id);
            }
        }

        public static class Thumbnails implements BaseColumns {
            public static final Uri INTERNAL_CONTENT_URI = getContentUri(VOLUME_INTERNAL);
            public static final Uri EXTERNAL_CONTENT_URI = getContentUri(VOLUME_EXTERNAL);
            public static final String DATA = "_data";
            public static final String VIDEO_ID = "video_id";
            public static final String KIND = "kind";
            public static final String WIDTH = "width";
            public static final String HEIGHT = "height";
            public static final String DEFAULT_SORT_ORDER = "video_id ASC";
            public static final int MINI_KIND = 1;
            public static final int FULL_SCREEN_KIND = 2;
            public static final int MICRO_KIND = 3;

            public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "video", "thumbnails"); }

            public static Bitmap getThumbnail(ContentResolver cr, long origId, int kind, BitmapFactory.Options options) {
                return null;
            }

            public static void cancelThumbnailRequest(ContentResolver cr, long origId) {}
        }
    }

    public static final class Audio {
        private Audio() {}

        public interface AudioColumns extends MediaColumns {
            String TITLE_KEY = "title_key";
            String BOOKMARK = "bookmark";
            String ARTIST_ID = "artist_id";
            String ARTIST_KEY = "artist_key";
            String ALBUM_ID = "album_id";
            String ALBUM_KEY = "album_key";
            String ALBUM_ARTIST = "album_artist";
            String TRACK = "track";
            String IS_MUSIC = "is_music";
            String IS_PODCAST = "is_podcast";
            String IS_RINGTONE = "is_ringtone";
            String IS_ALARM = "is_alarm";
            String IS_NOTIFICATION = "is_notification";
            String IS_AUDIOBOOK = "is_audiobook";
            String IS_RECORDING = "is_recording";
            String GENRE_ID = "genre_id";
            String GENRE_KEY = "genre_key";
            String TITLE_RESOURCE_URI = "title_resource_uri";
        }

        public static String keyFor(String name) { return name; }

        public static final class Media implements AudioColumns {
            private Media() {}

            public static final Uri INTERNAL_CONTENT_URI = getContentUri(VOLUME_INTERNAL);
            public static final Uri EXTERNAL_CONTENT_URI = getContentUri(VOLUME_EXTERNAL);
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/audio";
            public static final String ENTRY_CONTENT_TYPE = "vnd.android.cursor.item/audio";
            public static final String DEFAULT_SORT_ORDER = TITLE_KEY;
            public static final String RECORD_SOUND_ACTION = "android.provider.MediaStore.RECORD_SOUND";
            public static final String EXTRA_MAX_BYTES = "android.provider.MediaStore.extra.MAX_BYTES";

            public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "audio", "media"); }
            public static Uri getContentUri(String volumeName, long id) {
                return android.content.ContentUris.withAppendedId(getContentUri(volumeName), id);
            }
            public static Uri getContentUriForPath(String path) { return EXTERNAL_CONTENT_URI; }
        }

        public interface AlbumColumns {
            String ALBUM_ID = "album_id";
            String ALBUM = "album";
            String ARTIST = "artist";
            String ARTIST_ID = "artist_id";
            String ARTIST_KEY = "artist_key";
            String NUMBER_OF_SONGS = "numsongs";
            String NUMBER_OF_SONGS_FOR_ARTIST = "numsongs_by_artist";
            String FIRST_YEAR = "minyear";
            String LAST_YEAR = "maxyear";
            String ALBUM_KEY = "album_key";
            String ALBUM_ART = "album_art";
        }

        public static final class Albums implements BaseColumns, AlbumColumns {
            private Albums() {}

            public static final Uri INTERNAL_CONTENT_URI = getContentUri(VOLUME_INTERNAL);
            public static final Uri EXTERNAL_CONTENT_URI = getContentUri(VOLUME_EXTERNAL);
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/albums";
            public static final String ENTRY_CONTENT_TYPE = "vnd.android.cursor.item/album";
            public static final String DEFAULT_SORT_ORDER = ALBUM_KEY;

            public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "audio", "albums"); }
        }

        public interface ArtistColumns {
            String ARTIST = "artist";
            String ARTIST_KEY = "artist_key";
            String NUMBER_OF_ALBUMS = "number_of_albums";
            String NUMBER_OF_TRACKS = "number_of_tracks";
        }

        public static final class Artists implements BaseColumns, ArtistColumns {
            private Artists() {}

            public static final Uri INTERNAL_CONTENT_URI = getContentUri(VOLUME_INTERNAL);
            public static final Uri EXTERNAL_CONTENT_URI = getContentUri(VOLUME_EXTERNAL);
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/artists";
            public static final String ENTRY_CONTENT_TYPE = "vnd.android.cursor.item/artist";
            public static final String DEFAULT_SORT_ORDER = ARTIST_KEY;

            public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "audio", "artists"); }
        }

        public interface GenresColumns {
            String NAME = "name";
        }

        public static final class Genres implements BaseColumns, GenresColumns {
            private Genres() {}

            public static final Uri INTERNAL_CONTENT_URI = getContentUri(VOLUME_INTERNAL);
            public static final Uri EXTERNAL_CONTENT_URI = getContentUri(VOLUME_EXTERNAL);
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/genre";
            public static final String ENTRY_CONTENT_TYPE = "vnd.android.cursor.item/genre";
            public static final String DEFAULT_SORT_ORDER = NAME;

            public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "audio", "genres"); }
            public static Uri getContentUriForAudioId(String volumeName, int audioId) {
                return contentUri(volumeName, "audio", "media", Integer.toString(audioId), "genres");
            }
        }

        public interface PlaylistsColumns extends MediaColumns {
            String NAME = "name";
        }

        public static final class Playlists implements BaseColumns, PlaylistsColumns {
            private Playlists() {}

            public static final Uri INTERNAL_CONTENT_URI = getContentUri(VOLUME_INTERNAL);
            public static final Uri EXTERNAL_CONTENT_URI = getContentUri(VOLUME_EXTERNAL);
            public static final String CONTENT_TYPE = "vnd.android.cursor.dir/playlist";
            public static final String ENTRY_CONTENT_TYPE = "vnd.android.cursor.item/playlist";
            public static final String DEFAULT_SORT_ORDER = NAME;

            public static Uri getContentUri(String volumeName) { return contentUri(volumeName, "audio", "playlists"); }
        }
    }
}
