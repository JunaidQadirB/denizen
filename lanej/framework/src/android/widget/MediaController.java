package android.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

/**
 * Transport controls for a MediaPlayerControl. Video playback is not
 * supported here, so the controller keeps its player and anchor but never
 * shows a panel.
 */
public class MediaController extends FrameLayout {
    /** What a MediaController drives (VideoView implements it). */
    public interface MediaPlayerControl {
        void start();
        void pause();
        int getDuration();
        int getCurrentPosition();
        void seekTo(int pos);
        boolean isPlaying();
        int getBufferPercentage();
        boolean canPause();
        boolean canSeekBackward();
        boolean canSeekForward();
        int getAudioSessionId();
    }

    private MediaPlayerControl mPlayer;
    private View mAnchor;

    public MediaController(Context context) {
        super(context);
    }

    public MediaController(Context context, boolean useFastForward) {
        super(context);
    }

    public MediaController(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setMediaPlayer(MediaPlayerControl player) { mPlayer = player; }
    public void setAnchorView(View view) { mAnchor = view; }
    public void show() {}
    public void show(int timeout) {}
    public void hide() {}
    public boolean isShowing() { return false; }
    public void setPrevNextListeners(View.OnClickListener next, View.OnClickListener prev) {}

    @Override
    public CharSequence getAccessibilityClassName() {
        return MediaController.class.getName();
    }
}
