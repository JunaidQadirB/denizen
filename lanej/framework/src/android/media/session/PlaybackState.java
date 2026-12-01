package android.media.session;

import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;

/** A media session's playback state: what an app reports; nothing on the Mac reads it. */
public final class PlaybackState implements Parcelable {
    public static final long ACTION_STOP = 1 << 0;
    public static final long ACTION_PAUSE = 1 << 1;
    public static final long ACTION_PLAY = 1 << 2;
    public static final long ACTION_REWIND = 1 << 3;
    public static final long ACTION_SKIP_TO_PREVIOUS = 1 << 4;
    public static final long ACTION_SKIP_TO_NEXT = 1 << 5;
    public static final long ACTION_FAST_FORWARD = 1 << 6;
    public static final long ACTION_SET_RATING = 1 << 7;
    public static final long ACTION_SEEK_TO = 1 << 8;
    public static final long ACTION_PLAY_PAUSE = 1 << 9;
    public static final long ACTION_PLAY_FROM_MEDIA_ID = 1 << 10;
    public static final long ACTION_PLAY_FROM_SEARCH = 1 << 11;
    public static final long ACTION_SKIP_TO_QUEUE_ITEM = 1 << 12;
    public static final long ACTION_PLAY_FROM_URI = 1 << 13;
    public static final long ACTION_PREPARE = 1 << 14;
    public static final long ACTION_PREPARE_FROM_MEDIA_ID = 1 << 15;
    public static final long ACTION_PREPARE_FROM_SEARCH = 1 << 16;
    public static final long ACTION_PREPARE_FROM_URI = 1 << 17;
    public static final long ACTION_SET_PLAYBACK_SPEED = 1 << 22;

    public static final int STATE_NONE = 0;
    public static final int STATE_STOPPED = 1;
    public static final int STATE_PAUSED = 2;
    public static final int STATE_PLAYING = 3;
    public static final int STATE_FAST_FORWARDING = 4;
    public static final int STATE_REWINDING = 5;
    public static final int STATE_BUFFERING = 6;
    public static final int STATE_ERROR = 7;
    public static final int STATE_CONNECTING = 8;
    public static final int STATE_SKIPPING_TO_PREVIOUS = 9;
    public static final int STATE_SKIPPING_TO_NEXT = 10;
    public static final int STATE_SKIPPING_TO_QUEUE_ITEM = 11;
    public static final long PLAYBACK_POSITION_UNKNOWN = -1;

    private final int mState;
    private final long mPosition;
    private final long mBufferedPosition;
    private final float mSpeed;
    private final long mActions;
    private final List<CustomAction> mCustomActions;
    private final CharSequence mErrorMessage;
    private final long mUpdateTime;
    private final long mActiveItemId;
    private final Bundle mExtras;

    private PlaybackState(Builder b) {
        mState = b.mState;
        mPosition = b.mPosition;
        mBufferedPosition = b.mBufferedPosition;
        mSpeed = b.mSpeed;
        mActions = b.mActions;
        mCustomActions = new ArrayList<>(b.mCustomActions);
        mErrorMessage = b.mErrorMessage;
        mUpdateTime = b.mUpdateTime;
        mActiveItemId = b.mActiveItemId;
        mExtras = b.mExtras;
    }

    public int getState() { return mState; }
    public long getPosition() { return mPosition; }
    public long getBufferedPosition() { return mBufferedPosition; }
    public float getPlaybackSpeed() { return mSpeed; }
    public long getActions() { return mActions; }
    public List<CustomAction> getCustomActions() { return mCustomActions; }
    public CharSequence getErrorMessage() { return mErrorMessage; }
    public long getLastPositionUpdateTime() { return mUpdateTime; }
    public long getActiveQueueItemId() { return mActiveItemId; }
    public Bundle getExtras() { return mExtras; }

    public boolean isActive() {
        switch (mState) {
            case STATE_FAST_FORWARDING: case STATE_REWINDING: case STATE_SKIPPING_TO_PREVIOUS:
            case STATE_SKIPPING_TO_NEXT: case STATE_SKIPPING_TO_QUEUE_ITEM: case STATE_BUFFERING:
            case STATE_CONNECTING: case STATE_PLAYING:
                return true;
            default:
                return false;
        }
    }

    @Override
    public String toString() {
        return "PlaybackState {state=" + mState + ", position=" + mPosition + ", speed=" + mSpeed
                + ", actions=" + mActions + "}";
    }

    @Override public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(mState);
        dest.writeLong(mPosition);
        dest.writeLong(mBufferedPosition);
        dest.writeFloat(mSpeed);
        dest.writeLong(mActions);
        dest.writeLong(mUpdateTime);
        dest.writeLong(mActiveItemId);
        dest.writeBundle(mExtras);
    }

    public static final Creator<PlaybackState> CREATOR = new Creator<PlaybackState>() {
        @Override
        public PlaybackState createFromParcel(Parcel in) {
            Builder b = new Builder();
            b.mState = in.readInt();
            b.mPosition = in.readLong();
            b.mBufferedPosition = in.readLong();
            b.mSpeed = in.readFloat();
            b.mActions = in.readLong();
            b.mUpdateTime = in.readLong();
            b.mActiveItemId = in.readLong();
            b.mExtras = in.readBundle();
            return b.build();
        }

        @Override public PlaybackState[] newArray(int size) { return new PlaybackState[size]; }
    };

    /** An app-defined action shown by media controllers. */
    public static final class CustomAction implements Parcelable {
        private final String mAction;
        private final CharSequence mName;
        private final int mIcon;
        private final Bundle mExtras;

        private CustomAction(String action, CharSequence name, int icon, Bundle extras) {
            mAction = action;
            mName = name;
            mIcon = icon;
            mExtras = extras;
        }

        public String getAction() { return mAction; }
        public CharSequence getName() { return mName; }
        public int getIcon() { return mIcon; }
        public Bundle getExtras() { return mExtras; }

        @Override public int describeContents() { return 0; }

        @Override
        public void writeToParcel(Parcel dest, int flags) {
            dest.writeString(mAction);
            dest.writeString(mName == null ? null : mName.toString());
            dest.writeInt(mIcon);
            dest.writeBundle(mExtras);
        }

        public static final Creator<CustomAction> CREATOR = new Creator<CustomAction>() {
            @Override
            public CustomAction createFromParcel(Parcel in) {
                return new CustomAction(in.readString(), in.readString(), in.readInt(), in.readBundle());
            }

            @Override public CustomAction[] newArray(int size) { return new CustomAction[size]; }
        };

        public static final class Builder {
            private final String mAction;
            private final CharSequence mName;
            private final int mIcon;
            private Bundle mExtras;

            public Builder(String action, CharSequence name, int icon) {
                if (action == null || action.isEmpty()) throw new IllegalArgumentException("You must specify an action to build a CustomAction");
                if (name == null || name.length() == 0) throw new IllegalArgumentException("You must specify a name to build a CustomAction");
                if (icon == 0) throw new IllegalArgumentException("You must specify an icon resource id to build a CustomAction");
                mAction = action;
                mName = name;
                mIcon = icon;
            }

            public Builder setExtras(Bundle extras) { mExtras = extras; return this; }
            public CustomAction build() { return new CustomAction(mAction, mName, mIcon, mExtras); }
        }
    }

    public static final class Builder {
        private final List<CustomAction> mCustomActions = new ArrayList<>();
        private int mState;
        private long mPosition;
        private long mBufferedPosition;
        private float mSpeed;
        private long mActions;
        private CharSequence mErrorMessage;
        private long mUpdateTime;
        private long mActiveItemId = MediaSession.QueueItem.UNKNOWN_ID;
        private Bundle mExtras;

        public Builder() {}

        public Builder(PlaybackState from) {
            if (from == null) return;
            mState = from.mState;
            mPosition = from.mPosition;
            mBufferedPosition = from.mBufferedPosition;
            mSpeed = from.mSpeed;
            mActions = from.mActions;
            mCustomActions.addAll(from.mCustomActions);
            mErrorMessage = from.mErrorMessage;
            mUpdateTime = from.mUpdateTime;
            mActiveItemId = from.mActiveItemId;
            mExtras = from.mExtras;
        }

        public Builder setState(int state, long position, float playbackSpeed, long updateTime) {
            mState = state;
            mPosition = position;
            mUpdateTime = updateTime;
            mSpeed = playbackSpeed;
            return this;
        }

        public Builder setState(int state, long position, float playbackSpeed) {
            return setState(state, position, playbackSpeed, SystemClock.elapsedRealtime());
        }

        public Builder setActions(long actions) { mActions = actions; return this; }

        public Builder addCustomAction(String action, String name, int icon) {
            return addCustomAction(new CustomAction.Builder(action, name, icon).build());
        }

        public Builder addCustomAction(CustomAction customAction) {
            if (customAction == null) throw new IllegalArgumentException("You may not add a null CustomAction to PlaybackState.");
            mCustomActions.add(customAction);
            return this;
        }

        public Builder setBufferedPosition(long bufferedPosition) { mBufferedPosition = bufferedPosition; return this; }
        public Builder setActiveQueueItemId(long id) { mActiveItemId = id; return this; }
        public Builder setErrorMessage(CharSequence error) { mErrorMessage = error; return this; }
        public Builder setExtras(Bundle extras) { mExtras = extras; return this; }
        public PlaybackState build() { return new PlaybackState(this); }
    }
}
