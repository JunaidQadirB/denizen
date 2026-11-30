package android.media;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.ParcelFileDescriptor;
import android.view.Surface;
import android.view.SurfaceHolder;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.Map;

/**
 * Audio playback on Core Audio (denizen_media.mm): Ogg Vorbis, WAV, MP3, AAC/M4A, FLAC, AMR and
 * the audio track of an MP4. Sources are files, descriptors (with an offset and length, as an
 * AssetFileDescriptor gives), raw resources, assets and content: URIs. Video frames are not
 * drawn: a video plays its sound only. Network URLs and MIDI are not supported; preparing one
 * fails as an unplayable source does on Android.
 *
 * The state machine and its errors are Android's: calls that throw IllegalStateException there
 * (setDataSource, prepare, prepareAsync in the wrong state) throw here; start, pause, stop, seekTo
 * and the getters in the wrong state report error (-38, 0) through OnErrorListener instead.
 */
public class MediaPlayer {
    public static final int MEDIA_ERROR_UNKNOWN = 1;
    public static final int MEDIA_ERROR_SERVER_DIED = 100;
    public static final int MEDIA_ERROR_NOT_VALID_FOR_PROGRESSIVE_PLAYBACK = 200;
    public static final int MEDIA_ERROR_IO = -1004;
    public static final int MEDIA_ERROR_MALFORMED = -1007;
    public static final int MEDIA_ERROR_UNSUPPORTED = -1010;
    public static final int MEDIA_ERROR_TIMED_OUT = -110;
    public static final int MEDIA_ERROR_SYSTEM = -2147483648;

    public static final int MEDIA_INFO_UNKNOWN = 1;
    public static final int MEDIA_INFO_STARTED_AS_NEXT = 2;
    public static final int MEDIA_INFO_VIDEO_RENDERING_START = 3;
    public static final int MEDIA_INFO_VIDEO_TRACK_LAGGING = 700;
    public static final int MEDIA_INFO_BUFFERING_START = 701;
    public static final int MEDIA_INFO_BUFFERING_END = 702;
    public static final int MEDIA_INFO_BAD_INTERLEAVING = 800;
    public static final int MEDIA_INFO_NOT_SEEKABLE = 801;
    public static final int MEDIA_INFO_METADATA_UPDATE = 802;
    public static final int MEDIA_INFO_AUDIO_NOT_PLAYING = 804;
    public static final int MEDIA_INFO_VIDEO_NOT_PLAYING = 805;

    public static final int SEEK_PREVIOUS_SYNC = 0;
    public static final int SEEK_NEXT_SYNC = 1;
    public static final int SEEK_CLOSEST_SYNC = 2;
    public static final int SEEK_CLOSEST = 3;

    public static final int VIDEO_SCALING_MODE_SCALE_TO_FIT = 1;
    public static final int VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING = 2;

    /** What a native error in the wrong state reports: Android's INVALID_OPERATION. */
    private static final int INVALID_OPERATION = -38;

    // Events, as Android's native player posts them.
    private static final int MEDIA_PREPARED = 1;
    private static final int MEDIA_PLAYBACK_COMPLETE = 2;
    private static final int MEDIA_SEEK_COMPLETE = 4;
    private static final int MEDIA_ERROR = 100;
    private static final int MEDIA_INFO = 200;

    public interface OnPreparedListener {
        void onPrepared(MediaPlayer mp);
    }

    public interface OnCompletionListener {
        void onCompletion(MediaPlayer mp);
    }

    public interface OnErrorListener {
        boolean onError(MediaPlayer mp, int what, int extra);
    }

    public interface OnInfoListener {
        boolean onInfo(MediaPlayer mp, int what, int extra);
    }

    public interface OnSeekCompleteListener {
        void onSeekComplete(MediaPlayer mp);
    }

    public interface OnBufferingUpdateListener {
        void onBufferingUpdate(MediaPlayer mp, int percent);
    }

    public interface OnVideoSizeChangedListener {
        void onVideoSizeChanged(MediaPlayer mp, int width, int height);
    }

    // The states of Android's state diagram.
    private static final int IDLE = 0;
    private static final int INITIALIZED = 1;
    private static final int PREPARING = 2;
    private static final int PREPARED = 3;
    private static final int STARTED = 4;
    private static final int PAUSED = 5;
    private static final int STOPPED = 6;
    private static final int COMPLETED = 7;
    private static final int ERROR = 8;
    private static final int END = 9;

    private static int sNextSession = 1;

    private final EventHandler mHandler;
    private final Object mNativeLock = new Object();  // an async prepare against reset and release
    private volatile long mNative;
    private int mState = IDLE;
    private volatile int mPrepareGeneration;  // an async prepare that finishes after reset/release is dropped
    private boolean mLooping;
    private MediaPlayer mNext;  // setNextMediaPlayer
    private float mLeftVolume = 1f;
    private float mRightVolume = 1f;
    private AudioAttributes mAttributes;
    private int mStreamType = AudioManager.STREAM_MUSIC;
    private int mSessionId;
    private OnPreparedListener mOnPrepared;
    private OnCompletionListener mOnCompletion;
    private OnErrorListener mOnError;
    private OnInfoListener mOnInfo;
    private OnSeekCompleteListener mOnSeekComplete;
    private OnBufferingUpdateListener mOnBufferingUpdate;
    private OnVideoSizeChangedListener mOnVideoSizeChanged;

    public MediaPlayer() {
        Looper looper = Looper.myLooper();
        if (looper == null) looper = Looper.getMainLooper();
        mHandler = new EventHandler(this, looper);
        mNative = nativeCreate(new WeakReference<MediaPlayer>(this));
        synchronized (MediaPlayer.class) {
            mSessionId = sNextSession++;
        }
    }

    public MediaPlayer(Context context) {
        this();
    }

    // ---------------------------------------------------------------- creating

    /** A prepared player for a raw resource, or null when it can't be played (as on Android). */
    public static MediaPlayer create(Context context, int resid) {
        return create(context, resid, null, 0);
    }

    public static MediaPlayer create(Context context, int resid, AudioAttributes audioAttributes, int audioSessionId) {
        try (AssetFileDescriptor afd = context.getResources().openRawResourceFd(resid)) {
            if (afd == null) return null;
            MediaPlayer mp = new MediaPlayer();
            if (audioAttributes != null) mp.setAudioAttributes(audioAttributes);
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            mp.prepare();
            return mp;
        } catch (IOException | RuntimeException e) {
            android.util.Log.d("MediaPlayer", "create failed:", e);
            return null;
        }
    }

    public static MediaPlayer create(Context context, Uri uri) {
        return create(context, uri, null);
    }

    public static MediaPlayer create(Context context, Uri uri, SurfaceHolder holder) {
        return create(context, uri, holder, null, 0);
    }

    public static MediaPlayer create(Context context, Uri uri, SurfaceHolder holder,
            AudioAttributes audioAttributes, int audioSessionId) {
        try {
            MediaPlayer mp = new MediaPlayer();
            if (audioAttributes != null) mp.setAudioAttributes(audioAttributes);
            mp.setDataSource(context, uri);
            mp.prepare();
            return mp;
        } catch (IOException | RuntimeException e) {
            android.util.Log.d("MediaPlayer", "create failed:", e);
            return null;
        }
    }

    // ---------------------------------------------------------------- data sources

    public void setDataSource(String path) throws IOException {
        if (path == null) throw new IllegalArgumentException("path is null");
        Uri uri = Uri.parse(path);
        String scheme = uri.getScheme();
        if ("file".equals(scheme)) {
            path = uri.getPath();
        } else if (scheme != null && !path.startsWith("/")) {
            // http(s), rtsp and the like: there is no network player here. Android accepts the
            // source and fails at prepare.
            checkIdle();
            mState = INITIALIZED;
            android.util.Log.w("MediaPlayer", "streaming from " + scheme + ": URLs is not supported: " + path);
            return;
        }
        try (FileInputStream in = new FileInputStream(new File(path))) {
            setDataSource(in.getFD());
        }
    }

    public void setDataSource(String path, Map<String, String> headers) throws IOException {
        setDataSource(path);
    }

    public void setDataSource(Context context, Uri uri) throws IOException {
        setDataSource(context, uri, null);
    }

    public void setDataSource(Context context, Uri uri, Map<String, String> headers) throws IOException {
        if (context == null || uri == null) throw new IllegalArgumentException("context or uri is null");
        String scheme = uri.getScheme();
        if (scheme == null || ContentResolver.SCHEME_FILE.equals(scheme)) {
            setDataSource(uri.getPath());
            return;
        }
        if (ContentResolver.SCHEME_ANDROID_RESOURCE.equals(scheme)) {
            int id = resourceId(context, uri);
            try (AssetFileDescriptor afd = context.getResources().openRawResourceFd(id)) {
                setDataSource(afd);
            }
            return;
        }
        if (ContentResolver.SCHEME_CONTENT.equals(scheme)) {
            if ("settings".equals(uri.getAuthority())) {
                // The default ringtone, alarm and notification sounds: there are none here.
                throw new IOException("no system sound for " + uri);
            }
            try (ParcelFileDescriptor pfd = context.getContentResolver().openFileDescriptor(uri, "r")) {
                setDataSource(pfd.getFileDescriptor());
            }
            return;
        }
        setDataSource(uri.toString());
    }

    public void setDataSource(Context context, Uri uri, Map<String, String> headers,
            java.util.List<java.net.HttpCookie> cookies) throws IOException {
        setDataSource(context, uri, headers);
    }

    public void setDataSource(AssetFileDescriptor afd) throws IOException {
        if (afd == null) throw new IllegalArgumentException("afd is null");
        if (afd.getDeclaredLength() < 0) {
            setDataSource(afd.getFileDescriptor());
        } else {
            setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getDeclaredLength());
        }
    }

    public void setDataSource(FileDescriptor fd) throws IOException {
        setDataSource(fd, 0, 0x7ffffffffffffffL);
    }

    public void setDataSource(FileDescriptor fd, long offset, long length) throws IOException {
        if (fd == null || !fd.valid()) throw new IllegalArgumentException("invalid file descriptor");
        checkIdle();
        long h = handle();
        if (nativeSetSource(h, fd.getInt$(), offset, length) != 0) {
            throw new IOException("setDataSource failed.: status=0x80000000");
        }
        mState = INITIALIZED;
    }

    /** The app's own bytes: copied to a cache file, which the player reads. */
    public void setDataSource(MediaDataSource dataSource) throws IOException {
        if (dataSource == null) throw new IllegalArgumentException("dataSource is null");
        File tmp = File.createTempFile("mediadata", null);
        try {
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[65536];
                long size = dataSource.getSize();
                long pos = 0;
                while (size < 0 || pos < size) {
                    int want = size < 0 ? buf.length : (int) Math.min(buf.length, size - pos);
                    int n = dataSource.readAt(pos, buf, 0, want);
                    if (n <= 0) break;
                    out.write(buf, 0, n);
                    pos += n;
                }
            }
            try (FileInputStream in = new FileInputStream(tmp)) {
                setDataSource(in.getFD());
            }
        } finally {
            tmp.delete();  // the player's descriptor keeps the data
            dataSource.close();
        }
    }

    /** The id an android.resource: URI names: android.resource://pkg/123 or android.resource://pkg/raw/name. */
    private static int resourceId(Context context, Uri uri) throws FileNotFoundException {
        java.util.List<String> segments = uri.getPathSegments();
        try {
            if (segments.size() == 1) return Integer.parseInt(segments.get(0));
            if (segments.size() == 2) {
                int id = context.getResources().getIdentifier(segments.get(1), segments.get(0), uri.getAuthority());
                if (id != 0) return id;
            }
        } catch (NumberFormatException e) {
            // fall through: not a resource URI we can read
        }
        throw new FileNotFoundException("No resource found for: " + uri);
    }

    // ---------------------------------------------------------------- preparing

    public void prepare() throws IOException {
        if (mState != INITIALIZED && mState != STOPPED) throw new IllegalStateException("prepare called in state " + mState);
        String error;
        synchronized (mNativeLock) {
            error = nativePrepare(handle());
        }
        if (error != null) {
            mState = ERROR;
            throw new IOException("Prepare failed.: status=0x1 (" + error + ")");
        }
        mState = PREPARED;
        // Android posts MEDIA_PREPARED for a synchronous prepare too.
        mHandler.sendMessage(mHandler.obtainMessage(MEDIA_PREPARED, mPrepareGeneration, 0));
    }

    public void prepareAsync() {
        if (mState != INITIALIZED && mState != STOPPED) {
            throw new IllegalStateException("prepareAsync called in state " + mState);
        }
        handle();
        mState = PREPARING;
        final int generation;
        synchronized (mNativeLock) {
            generation = ++mPrepareGeneration;
        }
        Thread t = new Thread(() -> {
            String error;
            // Under the lock, so reset() or release() waits for the decoder to open rather than
            // freeing the player under it; one made before this ran makes it a no-op.
            synchronized (mNativeLock) {
                if (generation != mPrepareGeneration || mNative == 0) return;
                error = nativePrepare(mNative);
            }
            if (error == null) {
                mHandler.sendMessage(mHandler.obtainMessage(MEDIA_PREPARED, generation, 0));
            } else {
                mHandler.sendMessage(mHandler.obtainMessage(MEDIA_ERROR, generation, 0, MEDIA_ERROR_UNSUPPORTED));
            }
        }, "MediaPlayer-prepare");
        t.setDaemon(true);
        t.start();
    }

    // ---------------------------------------------------------------- playback

    public void start() {
        switch (mState) {
            case COMPLETED:
                nativeSeek(handle(), 0);
                // fall through
            case PREPARED:
            case PAUSED:
            case STARTED:
                if (nativeStart(handle()) != 0) {
                    error(MEDIA_ERROR_UNKNOWN, MEDIA_ERROR_IO);
                    return;
                }
                mState = STARTED;
                return;
            default:
                invalid("start");
        }
    }

    public void pause() {
        if (mState == PAUSED) return;
        if (mState != STARTED && mState != COMPLETED) {
            invalid("pause");
            return;
        }
        nativePause(handle());
        mState = PAUSED;
    }

    public void stop() {
        if (mState == STOPPED) return;
        if (mState != PREPARED && mState != STARTED && mState != PAUSED && mState != COMPLETED) {
            invalid("stop");
            return;
        }
        nativeStop(handle());
        mState = STOPPED;
    }

    public void seekTo(int msec) {
        if (mState != PREPARED && mState != STARTED && mState != PAUSED && mState != COMPLETED) {
            invalid("seekTo");
            return;
        }
        nativeSeek(handle(), msec);
        if (mState == COMPLETED) mState = PAUSED;  // Android leaves PlaybackCompleted on a seek
        mHandler.sendEmptyMessage(MEDIA_SEEK_COMPLETE);
    }

    public void seekTo(long msec, int mode) {
        seekTo((int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, msec)));
    }

    public void reset() {
        synchronized (mNativeLock) {
            mPrepareGeneration++;
            if (mNative != 0) nativeReset(mNative);
        }
        mHandler.removeCallbacksAndMessages(null);
        mState = IDLE;
        mNext = null;
    }

    public void release() {
        long h;
        synchronized (mNativeLock) {
            mPrepareGeneration++;
            h = mNative;
            mNative = 0;
        }
        mHandler.removeCallbacksAndMessages(null);
        mState = END;
        mNext = null;
        mOnPrepared = null;
        mOnCompletion = null;
        mOnError = null;
        mOnInfo = null;
        mOnSeekComplete = null;
        mOnBufferingUpdate = null;
        mOnVideoSizeChanged = null;
        if (h != 0) nativeRelease(h);
    }

    public boolean isPlaying() {
        if (mState == END) throw new IllegalStateException("isPlaying on a released MediaPlayer");
        return mState == STARTED;
    }

    public int getCurrentPosition() {
        if (mState == IDLE || mState == ERROR || mState == END) {
            invalid("getCurrentPosition");
            return 0;
        }
        return nativePosition(mNative);
    }

    public int getDuration() {
        if (mState != PREPARED && mState != STARTED && mState != PAUSED && mState != STOPPED && mState != COMPLETED) {
            invalid("getDuration");
            return 0;
        }
        return nativeDuration(mNative);
    }

    public void setLooping(boolean looping) {
        mLooping = looping;
        if (mNative != 0) nativeSetLooping(mNative, looping);
    }

    public boolean isLooping() { return mLooping; }

    public void setVolume(float leftVolume, float rightVolume) {
        mLeftVolume = leftVolume;
        mRightVolume = rightVolume;
        if (mNative != 0) nativeSetVolume(mNative, leftVolume, rightVolume);
    }

    /** @hide */
    public void setVolume(float volume) { setVolume(volume, volume); }

    public void setAudioAttributes(AudioAttributes attributes) {
        if (attributes == null) throw new IllegalArgumentException("Cannot set AudioAttributes to null");
        mAttributes = attributes;
    }

    public void setAudioStreamType(int streamtype) { mStreamType = streamtype; }
    public void setAudioSessionId(int sessionId) { mSessionId = sessionId; }
    public int getAudioSessionId() { return mSessionId; }
    public void attachAuxEffect(int effectId) {}
    public void setAuxEffectSendLevel(float level) {}
    public void setWakeMode(Context context, int mode) {}
    public void setScreenOnWhilePlaying(boolean screenOn) {}
    /** Video frames are not drawn here: the surface is accepted and left alone. */
    public void setDisplay(SurfaceHolder sh) {}
    public void setSurface(Surface surface) {}
    public void setVideoScalingMode(int mode) {}
    public int getVideoWidth() { return 0; }
    public int getVideoHeight() { return 0; }
    /** Starts next when this player reaches its end (games chain two players to loop music). */
    public void setNextMediaPlayer(MediaPlayer next) {
        if (next == this) throw new IllegalArgumentException("Next player can't be this player");
        if (next != null && next.mState != PREPARED && next.mState != PAUSED && next.mState != COMPLETED) {
            throw new IllegalStateException("next player is not prepared");
        }
        mNext = next;
    }
    public boolean setPreferredDevice(AudioDeviceInfo deviceInfo) { return false; }
    public AudioDeviceInfo getPreferredDevice() { return null; }
    public AudioDeviceInfo getRoutedDevice() { return null; }

    // ---------------------------------------------------------------- listeners

    public void setOnPreparedListener(OnPreparedListener listener) { mOnPrepared = listener; }
    public void setOnCompletionListener(OnCompletionListener listener) { mOnCompletion = listener; }
    public void setOnErrorListener(OnErrorListener listener) { mOnError = listener; }
    public void setOnInfoListener(OnInfoListener listener) { mOnInfo = listener; }
    public void setOnSeekCompleteListener(OnSeekCompleteListener listener) { mOnSeekComplete = listener; }
    public void setOnBufferingUpdateListener(OnBufferingUpdateListener listener) { mOnBufferingUpdate = listener; }
    public void setOnVideoSizeChangedListener(OnVideoSizeChangedListener listener) { mOnVideoSizeChanged = listener; }

    // ---------------------------------------------------------------- internals

    private long handle() {
        if (mNative == 0) throw new IllegalStateException("MediaPlayer has been released");
        return mNative;
    }

    private void checkIdle() {
        if (mState != IDLE) throw new IllegalStateException("setDataSource called in state " + mState);
    }

    /** A call in the wrong state: error (-38, 0) and the Error state, as Android's native player. */
    private void invalid(String what) {
        // A released player has no native side: Android throws instead.
        if (mState == END) throw new IllegalStateException(what + " called on a released MediaPlayer");
        android.util.Log.e("MediaPlayer", what + " called in state " + mState);
        error(INVALID_OPERATION, 0);
    }

    private void error(int what, int extra) {
        if (mState == END) return;
        mState = ERROR;
        mHandler.sendMessage(mHandler.obtainMessage(MEDIA_ERROR, mPrepareGeneration, extra, what));
    }

    private void handleMessage(Message msg) {
        if (mState == END) return;
        switch (msg.what) {
            case MEDIA_PREPARED:
                if (msg.arg1 != mPrepareGeneration) return;
                if (mState == PREPARING) mState = PREPARED;
                if (mOnPrepared != null) mOnPrepared.onPrepared(this);
                return;
            case MEDIA_PLAYBACK_COMPLETE:
                if (mState != STARTED) return;  // paused, stopped or seeked since the end was reached
                mState = COMPLETED;
                MediaPlayer next = mNext;
                mNext = null;
                if (next != null && (next.mState == PREPARED || next.mState == PAUSED || next.mState == COMPLETED)) {
                    next.start();
                    next.mHandler.sendMessage(next.mHandler.obtainMessage(MEDIA_INFO, MEDIA_INFO_STARTED_AS_NEXT, 0));
                }
                if (mOnCompletion != null) mOnCompletion.onCompletion(this);
                return;
            case MEDIA_INFO:
                if (mOnInfo != null) mOnInfo.onInfo(this, msg.arg1, msg.arg2);
                return;
            case MEDIA_SEEK_COMPLETE:
                if (mOnSeekComplete != null) mOnSeekComplete.onSeekComplete(this);
                return;
            case MEDIA_ERROR: {
                if (msg.arg1 != mPrepareGeneration) return;
                int what = (Integer) msg.obj;
                int extra = msg.arg2;
                if (what == MEDIA_ERROR_UNSUPPORTED) {  // a failed prepareAsync
                    what = MEDIA_ERROR_UNKNOWN;
                    extra = MEDIA_ERROR_UNSUPPORTED;
                }
                mState = ERROR;
                boolean handled = mOnError != null && mOnError.onError(this, what, extra);
                // Android calls OnCompletion when the error listener doesn't handle the error.
                if (!handled && mOnCompletion != null) mOnCompletion.onCompletion(this);
                return;
            }
            default:
        }
    }

    /** Events from the native player (on the main thread), to the looper this player posts to. */
    private static void postEventFromNative(Object ref, int what, int arg1, int arg2) {
        @SuppressWarnings("unchecked")
        MediaPlayer mp = ((WeakReference<MediaPlayer>) ref).get();
        if (mp == null) return;
        mp.mHandler.sendMessage(mp.mHandler.obtainMessage(what, arg1, arg2));
    }

    private static final class EventHandler extends Handler {
        private final WeakReference<MediaPlayer> mPlayer;

        EventHandler(MediaPlayer mp, Looper looper) {
            super(looper);
            mPlayer = new WeakReference<>(mp);
        }

        @Override
        public void handleMessage(Message msg) {
            MediaPlayer mp = mPlayer.get();
            if (mp != null) mp.handleMessage(msg);
        }
    }

    @Override
    protected void finalize() throws Throwable {
        try {
            release();
        } finally {
            super.finalize();
        }
    }

    private static native long nativeCreate(Object weakThis);
    private static native int nativeSetSource(long player, int fd, long offset, long length);
    private static native String nativePrepare(long player);
    private static native int nativeStart(long player);
    private static native void nativePause(long player);
    private static native void nativeSeek(long player, int msec);
    private static native void nativeStop(long player);
    private static native int nativePosition(long player);
    private static native int nativeDuration(long player);
    private static native void nativeSetLooping(long player, boolean looping);
    private static native void nativeSetVolume(long player, float left, float right);
    private static native void nativeReset(long player);
    private static native void nativeRelease(long player);
}
