package android.media.session;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.Rating;
import android.media.VolumeProvider;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.ResultReceiver;
import java.util.ArrayList;
import java.util.List;

/**
 * A media session. Apps set their playback state and metadata here and get transport commands
 * through the Callback. The commands come only from MediaControllers in this process: the Mac's
 * media keys and Now Playing are not connected, as on a device with no media buttons.
 */
public final class MediaSession {
    public static final int FLAG_HANDLES_MEDIA_BUTTONS = 1 << 0;
    public static final int FLAG_HANDLES_TRANSPORT_CONTROLS = 1 << 1;
    public static final int FLAG_EXCLUSIVE_GLOBAL_PRIORITY = 1 << 16;

    private final Token mToken = new Token(this);
    private final MediaController mController;
    private final String mTag;
    private Callback mCallback;
    private Handler mCallbackHandler;
    private boolean mActive;
    private boolean mReleased;
    private int mFlags;
    private int mRatingType;
    private PlaybackState mPlaybackState;
    private MediaMetadata mMetadata;
    private List<QueueItem> mQueue;
    private CharSequence mQueueTitle;
    private Bundle mExtras;
    private PendingIntent mSessionActivity;
    private VolumeProvider mVolumeProvider;
    private AudioAttributes mAudioAttributes;
    final List<Object[]> mControllerCallbacks = new ArrayList<>();  // {MediaController.Callback, Handler}

    public MediaSession(Context context, String tag) {
        this(context, tag, null);
    }

    public MediaSession(Context context, String tag, Bundle sessionInfo) {
        if (context == null) throw new IllegalArgumentException("context cannot be null.");
        if (tag == null || tag.isEmpty()) throw new IllegalArgumentException("tag cannot be null or empty");
        mTag = tag;
        mController = new MediaController(context, mToken);
    }

    public void setCallback(Callback callback) { setCallback(callback, null); }

    public void setCallback(Callback callback, Handler handler) {
        if (callback != null && handler == null) {
            Looper looper = Looper.myLooper() != null ? Looper.myLooper() : Looper.getMainLooper();
            handler = new Handler(looper);
        }
        if (callback != null) callback.mSession = this;
        mCallback = callback;
        mCallbackHandler = handler;
    }

    public void setSessionActivity(PendingIntent pi) { mSessionActivity = pi; }
    public void setMediaButtonReceiver(PendingIntent mbr) {}
    public void setMediaButtonBroadcastReceiver(android.content.ComponentName broadcastReceiver) {}
    public void setFlags(int flags) { mFlags = flags; }
    public void setPlaybackToLocal(AudioAttributes attributes) { mAudioAttributes = attributes; mVolumeProvider = null; }
    public void setPlaybackToRemote(VolumeProvider volumeProvider) {
        if (volumeProvider == null) throw new IllegalArgumentException("volumeProvider may not be null!");
        mVolumeProvider = volumeProvider;
    }

    public void setActive(boolean active) { mActive = active; }
    public boolean isActive() { return mActive; }

    public void sendSessionEvent(String event, Bundle extras) {
        if (event == null || event.isEmpty()) throw new IllegalArgumentException("event cannot be null or empty");
        dispatchToControllers(cb -> cb.onSessionEvent(event, extras));
    }

    public void release() {
        if (mReleased) return;
        mReleased = true;
        mActive = false;
        dispatchToControllers(MediaController.Callback::onSessionDestroyed);
        mCallback = null;
    }

    public Token getSessionToken() { return mToken; }
    public MediaController getController() { return mController; }

    public void setPlaybackState(PlaybackState state) {
        mPlaybackState = state;
        dispatchToControllers(cb -> cb.onPlaybackStateChanged(state));
    }

    public void setMetadata(MediaMetadata metadata) {
        mMetadata = metadata;
        dispatchToControllers(cb -> cb.onMetadataChanged(metadata));
    }

    public void setQueue(List<QueueItem> queue) {
        mQueue = queue == null ? null : new ArrayList<>(queue);
        dispatchToControllers(cb -> cb.onQueueChanged(mQueue));
    }

    public void setQueueTitle(CharSequence title) {
        mQueueTitle = title;
        dispatchToControllers(cb -> cb.onQueueTitleChanged(title));
    }

    public void setRatingType(int type) { mRatingType = type; }

    public void setExtras(Bundle extras) {
        mExtras = extras;
        dispatchToControllers(cb -> cb.onExtrasChanged(extras));
    }

    public final android.media.session.MediaSessionManager.RemoteUserInfo getCurrentControllerInfo() {
        return new MediaSessionManager.RemoteUserInfo(mTag, android.os.Process.myPid(), android.os.Process.myUid());
    }

    public static boolean isActiveState(int state) {
        switch (state) {
            case PlaybackState.STATE_FAST_FORWARDING: case PlaybackState.STATE_REWINDING:
            case PlaybackState.STATE_SKIPPING_TO_PREVIOUS: case PlaybackState.STATE_SKIPPING_TO_NEXT:
            case PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM: case PlaybackState.STATE_BUFFERING:
            case PlaybackState.STATE_CONNECTING: case PlaybackState.STATE_PLAYING:
                return true;
            default:
                return false;
        }
    }

    // ---------------------------------------------------------------- for MediaController

    PlaybackState playbackState() { return mPlaybackState; }
    MediaMetadata metadata() { return mMetadata; }
    List<QueueItem> queue() { return mQueue; }
    CharSequence queueTitle() { return mQueueTitle; }
    Bundle extras() { return mExtras; }
    int flags() { return mFlags; }
    int ratingType() { return mRatingType; }
    PendingIntent sessionActivity() { return mSessionActivity; }
    VolumeProvider volumeProvider() { return mVolumeProvider; }
    AudioAttributes audioAttributes() { return mAudioAttributes; }

    /** Runs a command on the session's Callback, on its handler, as Android's binder thread would hand it over. */
    void dispatchToCallback(java.util.function.Consumer<Callback> command) {
        final Callback cb = mCallback;
        final Handler h = mCallbackHandler;
        if (cb == null || h == null || mReleased) return;
        h.post(() -> { if (mCallback == cb) command.accept(cb); });
    }

    private void dispatchToControllers(java.util.function.Consumer<MediaController.Callback> event) {
        List<Object[]> targets;
        synchronized (mControllerCallbacks) { targets = new ArrayList<>(mControllerCallbacks); }
        for (Object[] t : targets) {
            MediaController.Callback cb = (MediaController.Callback) t[0];
            ((Handler) t[1]).post(() -> event.accept(cb));
        }
    }

    /** Identifies a session to a MediaController. Here it carries the session itself (one process). */
    public static final class Token implements Parcelable {
        final MediaSession mSession;

        Token(MediaSession session) { mSession = session; }

        @Override public int describeContents() { return 0; }
        @Override public void writeToParcel(Parcel dest, int flags) { dest.writeValue(this); }
        @Override public int hashCode() { return System.identityHashCode(mSession); }
        @Override public boolean equals(Object obj) { return obj instanceof Token && ((Token) obj).mSession == mSession; }

        public static final Creator<Token> CREATOR = new Creator<Token>() {
            @Override public Token createFromParcel(Parcel in) { return (Token) in.readValue(null); }
            @Override public Token[] newArray(int size) { return new Token[size]; }
        };
    }

    /** One entry of the session's play queue. */
    public static final class QueueItem implements Parcelable {
        public static final int UNKNOWN_ID = -1;

        private final MediaDescription mDescription;
        private final long mId;

        public QueueItem(MediaDescription description, long id) {
            if (description == null) throw new IllegalArgumentException("Description cannot be null.");
            if (id == UNKNOWN_ID) throw new IllegalArgumentException("Id cannot be QueueItem.UNKNOWN_ID");
            mDescription = description;
            mId = id;
        }

        public MediaDescription getDescription() { return mDescription; }
        public long getQueueId() { return mId; }

        @Override public String toString() { return "MediaSession.QueueItem {Description=" + mDescription + ", Id=" + mId + " }"; }
        @Override public int describeContents() { return 0; }
        @Override public void writeToParcel(Parcel dest, int flags) { dest.writeValue(this); }

        public static final Creator<QueueItem> CREATOR = new Creator<QueueItem>() {
            @Override public QueueItem createFromParcel(Parcel in) { return (QueueItem) in.readValue(null); }
            @Override public QueueItem[] newArray(int size) { return new QueueItem[size]; }
        };
    }

    /** Transport commands for the session. */
    public abstract static class Callback {
        MediaSession mSession;

        public Callback() {}

        public void onCommand(String command, Bundle args, ResultReceiver cb) {}

        /** No media buttons reach the app here, so there is no key to handle. */
        public boolean onMediaButtonEvent(Intent mediaButtonIntent) {
            return false;
        }

        public void onPrepare() {}
        public void onPrepareFromMediaId(String mediaId, Bundle extras) {}
        public void onPrepareFromSearch(String query, Bundle extras) {}
        public void onPrepareFromUri(Uri uri, Bundle extras) {}
        public void onPlay() {}
        public void onPlayFromSearch(String query, Bundle extras) {}
        public void onPlayFromMediaId(String mediaId, Bundle extras) {}
        public void onPlayFromUri(Uri uri, Bundle extras) {}
        public void onSkipToQueueItem(long id) {}
        public void onPause() {}
        public void onSkipToNext() {}
        public void onSkipToPrevious() {}
        public void onFastForward() {}
        public void onRewind() {}
        public void onStop() {}
        public void onSeekTo(long pos) {}
        public void onSetRating(Rating rating) {}
        public void onSetPlaybackSpeed(float speed) {}
        public void onCustomAction(String action, Bundle extras) {}
    }
}
