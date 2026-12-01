package android.media.session;

import android.app.PendingIntent;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaMetadata;
import android.media.Rating;
import android.media.VolumeProvider;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ResultReceiver;
import android.view.KeyEvent;
import java.util.List;

/** Controls a MediaSession of this process: reads its state and sends it transport commands. */
public final class MediaController {
    private final Context mContext;
    private final MediaSession.Token mToken;
    private final TransportControls mTransportControls = new TransportControls();

    public MediaController(Context context, MediaSession.Token sessionToken) {
        if (context == null) throw new IllegalArgumentException("context shouldn't be null");
        if (sessionToken == null) throw new IllegalArgumentException("token shouldn't be null");
        mContext = context;
        mToken = sessionToken;
    }

    private MediaSession session() { return mToken.mSession; }

    public TransportControls getTransportControls() { return mTransportControls; }

    /** Key events have no media-button meaning here; nothing handles them. */
    public boolean dispatchMediaButtonEvent(KeyEvent keyEvent) {
        if (keyEvent == null) throw new IllegalArgumentException("KeyEvent may not be null");
        return false;
    }

    public PlaybackState getPlaybackState() { return session().playbackState(); }
    public MediaMetadata getMetadata() { return session().metadata(); }
    public List<MediaSession.QueueItem> getQueue() { return session().queue(); }
    public CharSequence getQueueTitle() { return session().queueTitle(); }
    public Bundle getExtras() { return session().extras(); }
    public Bundle getSessionInfo() { return new Bundle(); }
    public int getRatingType() { return session().ratingType(); }
    public long getFlags() { return session().flags(); }
    public PendingIntent getSessionActivity() { return session().sessionActivity(); }
    public MediaSession.Token getSessionToken() { return mToken; }
    public String getPackageName() { return mContext.getPackageName(); }
    public String getTag() { return "MediaController"; }

    public PlaybackInfo getPlaybackInfo() {
        VolumeProvider vp = session().volumeProvider();
        if (vp != null) {
            return new PlaybackInfo(PlaybackInfo.PLAYBACK_TYPE_REMOTE, vp.getVolumeControl(),
                    vp.getMaxVolume(), vp.getCurrentVolume(), null, vp.getVolumeControlId());
        }
        return new PlaybackInfo(PlaybackInfo.PLAYBACK_TYPE_LOCAL, VolumeProvider.VOLUME_CONTROL_ABSOLUTE,
                15, 15, session().audioAttributes(), null);
    }

    public void setVolumeTo(int value, int flags) {
        VolumeProvider vp = session().volumeProvider();
        if (vp != null) vp.onSetVolumeTo(value);
    }

    public void adjustVolume(int direction, int flags) {
        VolumeProvider vp = session().volumeProvider();
        if (vp != null) vp.onAdjustVolume(direction);
    }

    public void sendCommand(String command, Bundle args, ResultReceiver cb) {
        if (command == null || command.isEmpty()) throw new IllegalArgumentException("command cannot be null or empty");
        session().dispatchToCallback(c -> c.onCommand(command, args, cb));
    }

    public void registerCallback(Callback callback) { registerCallback(callback, null); }

    public void registerCallback(Callback callback, Handler handler) {
        if (callback == null) throw new IllegalArgumentException("callback must not be null");
        if (handler == null) {
            handler = new Handler(Looper.myLooper() != null ? Looper.myLooper() : Looper.getMainLooper());
        }
        synchronized (session().mControllerCallbacks) {
            session().mControllerCallbacks.add(new Object[] {callback, handler});
        }
    }

    public void unregisterCallback(Callback callback) {
        if (callback == null) throw new IllegalArgumentException("callback must not be null");
        synchronized (session().mControllerCallbacks) {
            session().mControllerCallbacks.removeIf(e -> e[0] == callback);
        }
    }

    /** Session events, delivered on the handler the callback was registered with. */
    public abstract static class Callback {
        public Callback() {}

        public void onSessionDestroyed() {}
        public void onSessionEvent(String event, Bundle extras) {}
        public void onPlaybackStateChanged(PlaybackState state) {}
        public void onMetadataChanged(MediaMetadata metadata) {}
        public void onQueueChanged(List<MediaSession.QueueItem> queue) {}
        public void onQueueTitleChanged(CharSequence title) {}
        public void onExtrasChanged(Bundle extras) {}
        public void onAudioInfoChanged(PlaybackInfo info) {}
    }

    /** Commands, run on the session's Callback on its handler. */
    public final class TransportControls {
        private TransportControls() {}

        public void prepare() { session().dispatchToCallback(MediaSession.Callback::onPrepare); }
        public void prepareFromMediaId(String mediaId, Bundle extras) { session().dispatchToCallback(c -> c.onPrepareFromMediaId(mediaId, extras)); }
        public void prepareFromSearch(String query, Bundle extras) { session().dispatchToCallback(c -> c.onPrepareFromSearch(query, extras)); }
        public void prepareFromUri(Uri uri, Bundle extras) { session().dispatchToCallback(c -> c.onPrepareFromUri(uri, extras)); }
        public void play() { session().dispatchToCallback(MediaSession.Callback::onPlay); }
        public void playFromMediaId(String mediaId, Bundle extras) { session().dispatchToCallback(c -> c.onPlayFromMediaId(mediaId, extras)); }
        public void playFromSearch(String query, Bundle extras) { session().dispatchToCallback(c -> c.onPlayFromSearch(query, extras)); }
        public void playFromUri(Uri uri, Bundle extras) { session().dispatchToCallback(c -> c.onPlayFromUri(uri, extras)); }
        public void skipToQueueItem(long id) { session().dispatchToCallback(c -> c.onSkipToQueueItem(id)); }
        public void pause() { session().dispatchToCallback(MediaSession.Callback::onPause); }
        public void stop() { session().dispatchToCallback(MediaSession.Callback::onStop); }
        public void seekTo(long pos) { session().dispatchToCallback(c -> c.onSeekTo(pos)); }
        public void fastForward() { session().dispatchToCallback(MediaSession.Callback::onFastForward); }
        public void skipToNext() { session().dispatchToCallback(MediaSession.Callback::onSkipToNext); }
        public void rewind() { session().dispatchToCallback(MediaSession.Callback::onRewind); }
        public void skipToPrevious() { session().dispatchToCallback(MediaSession.Callback::onSkipToPrevious); }
        public void setRating(Rating rating) { session().dispatchToCallback(c -> c.onSetRating(rating)); }
        public void setPlaybackSpeed(float speed) { session().dispatchToCallback(c -> c.onSetPlaybackSpeed(speed)); }

        public void sendCustomAction(PlaybackState.CustomAction customAction, Bundle args) {
            if (customAction == null) throw new IllegalArgumentException("CustomAction cannot be null.");
            sendCustomAction(customAction.getAction(), args);
        }

        public void sendCustomAction(String action, Bundle args) {
            if (action == null || action.isEmpty()) throw new IllegalArgumentException("CustomAction cannot be null.");
            session().dispatchToCallback(c -> c.onCustomAction(action, args));
        }
    }

    /** Where a session plays: on this device, or remotely with its own volume. */
    public static final class PlaybackInfo {
        public static final int PLAYBACK_TYPE_LOCAL = 1;
        public static final int PLAYBACK_TYPE_REMOTE = 2;

        private final int mPlaybackType;
        private final int mVolumeControl;
        private final int mMaxVolume;
        private final int mCurrentVolume;
        private final AudioAttributes mAudioAttrs;
        private final String mVolumeControlId;

        PlaybackInfo(int type, int control, int max, int current, AudioAttributes attrs, String volumeControlId) {
            mPlaybackType = type;
            mVolumeControl = control;
            mMaxVolume = max;
            mCurrentVolume = current;
            mAudioAttrs = attrs;
            mVolumeControlId = volumeControlId;
        }

        public int getPlaybackType() { return mPlaybackType; }
        public AudioAttributes getAudioAttributes() { return mAudioAttrs; }
        public int getVolumeControl() { return mVolumeControl; }
        public int getMaxVolume() { return mMaxVolume; }
        public int getCurrentVolume() { return mCurrentVolume; }
        public String getVolumeControlId() { return mVolumeControlId; }
    }
}
