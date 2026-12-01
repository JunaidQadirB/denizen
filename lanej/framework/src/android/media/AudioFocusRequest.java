package android.media;

import android.os.Handler;

/** A request for the audio focus (AudioManager.requestAudioFocus); here the app always holds it. */
public final class AudioFocusRequest {
    private final int mFocusGain;
    private final AudioManager.OnAudioFocusChangeListener mListener;
    private final Handler mHandler;
    private final AudioAttributes mAttributes;
    private final boolean mPausesOnDuck;
    private final boolean mDelayedFocus;
    private final boolean mWillPauseWhenDucked;

    private AudioFocusRequest(Builder b) {
        mFocusGain = b.mFocusGain;
        mListener = b.mListener;
        mHandler = b.mHandler;
        mAttributes = b.mAttributes;
        mPausesOnDuck = b.mPausesOnDuck;
        mDelayedFocus = b.mDelayedFocus;
        mWillPauseWhenDucked = b.mWillPauseWhenDucked;
    }

    public int getFocusGain() { return mFocusGain; }
    public AudioAttributes getAudioAttributes() { return mAttributes; }
    public boolean willPauseWhenDucked() { return mWillPauseWhenDucked; }
    public boolean acceptsDelayedFocusGain() { return mDelayedFocus; }
    /** @hide */ public AudioManager.OnAudioFocusChangeListener getOnAudioFocusChangeListener() { return mListener; }
    /** @hide */ public Handler getOnAudioFocusChangeListenerHandler() { return mHandler; }

    public static final class Builder {
        private int mFocusGain;
        private AudioManager.OnAudioFocusChangeListener mListener;
        private Handler mHandler;
        private AudioAttributes mAttributes;
        private boolean mPausesOnDuck;
        private boolean mDelayedFocus;
        private boolean mWillPauseWhenDucked;

        public Builder(int focusGain) { setFocusGain(focusGain); }

        public Builder(AudioFocusRequest requestToCopy) {
            if (requestToCopy == null) throw new IllegalArgumentException("Illegal null AudioFocusRequest");
            mFocusGain = requestToCopy.mFocusGain;
            mListener = requestToCopy.mListener;
            mHandler = requestToCopy.mHandler;
            mAttributes = requestToCopy.mAttributes;
            mPausesOnDuck = requestToCopy.mPausesOnDuck;
            mDelayedFocus = requestToCopy.mDelayedFocus;
            mWillPauseWhenDucked = requestToCopy.mWillPauseWhenDucked;
        }

        public Builder setFocusGain(int focusGain) {
            if (focusGain < AudioManager.AUDIOFOCUS_GAIN || focusGain > 4) {
                throw new IllegalArgumentException("Illegal audio focus gain type " + focusGain);
            }
            mFocusGain = focusGain;
            return this;
        }

        public Builder setOnAudioFocusChangeListener(AudioManager.OnAudioFocusChangeListener listener) {
            if (listener == null) throw new NullPointerException("Illegal null focus listener");
            mListener = listener;
            mHandler = null;
            return this;
        }

        public Builder setOnAudioFocusChangeListener(AudioManager.OnAudioFocusChangeListener listener, Handler handler) {
            if (listener == null || handler == null) throw new NullPointerException("Illegal null focus listener or handler");
            mListener = listener;
            mHandler = handler;
            return this;
        }

        public Builder setAudioAttributes(AudioAttributes attributes) {
            if (attributes == null) throw new NullPointerException("Illegal null AudioAttributes");
            mAttributes = attributes;
            return this;
        }

        public Builder setWillPauseWhenDucked(boolean pauseOnDuck) { mWillPauseWhenDucked = pauseOnDuck; return this; }
        public Builder setAcceptsDelayedFocusGain(boolean acceptsDelayedFocusGain) { mDelayedFocus = acceptsDelayedFocusGain; return this; }
        public Builder setForceDucking(boolean forceDucking) { return this; }

        public AudioFocusRequest build() {
            if ((mDelayedFocus || mPausesOnDuck) && mListener == null) {
                throw new IllegalStateException("Can't use delayed focus or pause on duck without a listener");
            }
            return new AudioFocusRequest(this);
        }
    }
}
