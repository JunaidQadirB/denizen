package android.widget;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.util.AttributeSet;
import android.util.Log;
import android.view.SurfaceView;
import java.util.Map;

/**
 * A view that plays a video. Video playback is not supported here: the view
 * lays out as Android's does before a video's size is known and draws black,
 * the URI is kept, start() logs once, and no listener is called (the video
 * never prepares, completes or fails).
 */
public class VideoView extends SurfaceView implements MediaController.MediaPlayerControl {
    private static final String TAG = "VideoView";
    private static boolean sLogged;

    private Uri mUri;

    public VideoView(Context context) {
        super(context);
    }

    public VideoView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public VideoView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public VideoView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public void setVideoPath(String path) {
        setVideoURI(Uri.parse(path));
    }

    public void setVideoURI(Uri uri) {
        mUri = uri;
    }

    public void setVideoURI(Uri uri, Map<String, String> headers) {
        setVideoURI(uri);
    }

    public void setAudioAttributes(AudioAttributes attributes) {}
    public void setAudioFocusRequest(int focusGain) {}

    public void setMediaController(MediaController controller) {
        if (controller != null) {
            controller.setMediaPlayer(this);
            controller.setAnchorView(this);
        }
    }

    public void setOnPreparedListener(MediaPlayer.OnPreparedListener l) {}
    public void setOnCompletionListener(MediaPlayer.OnCompletionListener l) {}
    public void setOnErrorListener(MediaPlayer.OnErrorListener l) {}

    public void stopPlayback() {}
    public void suspend() {}
    public void resume() {}

    @Override
    public void start() {
        if (!sLogged) {
            sLogged = true;
            Log.w(TAG, "video playback is not supported: " + mUri);
        }
    }

    @Override public void pause() {}
    @Override public int getDuration() { return -1; }
    @Override public int getCurrentPosition() { return 0; }
    @Override public void seekTo(int msec) {}
    @Override public boolean isPlaying() { return false; }
    @Override public int getBufferPercentage() { return 0; }
    @Override public boolean canPause() { return false; }
    @Override public boolean canSeekBackward() { return false; }
    @Override public boolean canSeekForward() { return false; }
    @Override public int getAudioSessionId() { return 0; }

    @Override
    public CharSequence getAccessibilityClassName() {
        return VideoView.class.getName();
    }
}
