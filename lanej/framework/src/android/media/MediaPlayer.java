package android.media;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.io.FileDescriptor;

/**
 * Audio and video playback. Not wired to the Mac's media player yet: preparing a source fails,
 * reported through OnErrorListener as Android reports an unplayable source.
 */
public class MediaPlayer {
    public static final int MEDIA_ERROR_UNKNOWN = 1;
    public static final int MEDIA_ERROR_UNSUPPORTED = -1010;

    public interface OnCompletionListener {
        void onCompletion(MediaPlayer mp);
    }

    public interface OnErrorListener {
        boolean onError(MediaPlayer mp, int what, int extra);
    }

    public interface OnPreparedListener {
        void onPrepared(MediaPlayer mp);
    }

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private OnCompletionListener mOnCompletion;
    private OnErrorListener mOnError;
    private OnPreparedListener mOnPrepared;

    public MediaPlayer() {}

    /** As Android when the source cannot be played: null. */
    public static MediaPlayer create(Context context, int resid) { return null; }

    public static MediaPlayer create(Context context, Uri uri) { return null; }

    public void setDataSource(String path) {}
    public void setDataSource(Context context, Uri uri) {}
    public void setDataSource(FileDescriptor fd) {}
    public void setDataSource(MediaDataSource dataSource) {}
    public void setAudioAttributes(AudioAttributes attributes) {}
    public void setAudioStreamType(int streamtype) {}
    public void setLooping(boolean looping) {}
    public void setVolume(float leftVolume, float rightVolume) {}

    public void prepare() throws java.io.IOException {
        throw new java.io.IOException("Prepare failed.: status=0x1 (media playback is not supported yet)");
    }

    public void prepareAsync() {
        mHandler.post(() -> {
            if (mOnError != null) mOnError.onError(this, MEDIA_ERROR_UNKNOWN, MEDIA_ERROR_UNSUPPORTED);
        });
    }

    public void start() {}
    public void pause() {}
    public void stop() {}
    public void reset() {}
    public void release() {}
    public void seekTo(int msec) {}
    public boolean isPlaying() { return false; }
    public boolean isLooping() { return false; }
    public int getDuration() { return -1; }
    public int getCurrentPosition() { return 0; }
    public void setOnCompletionListener(OnCompletionListener listener) { mOnCompletion = listener; }
    public void setOnErrorListener(OnErrorListener listener) { mOnError = listener; }
    public void setOnPreparedListener(OnPreparedListener listener) { mOnPrepared = listener; }
}
