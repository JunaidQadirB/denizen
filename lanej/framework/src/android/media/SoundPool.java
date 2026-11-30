package android.media;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Short sounds decoded to PCM and mixed on one Core Audio output queue (denizen_media.mm): Ogg
 * Vorbis, WAV, MP3, AAC/M4A, FLAC and the rest Core Audio reads. Sounds load on one background
 * thread shared by every pool, and OnLoadCompleteListener hears about each on the looper of the
 * thread that made the pool (the main one if it has none). A stream that would exceed maxStreams
 * takes the place of the oldest stream of the lowest priority, unless every playing stream ranks
 * above it, as on Android.
 */
public class SoundPool {
    public interface OnLoadCompleteListener {
        void onLoadComplete(SoundPool soundPool, int sampleId, int status);
    }

    private static ExecutorService sLoader;

    private final int mMaxStreams;
    private final AudioAttributes mAttributes;
    private final Handler mHandler;
    private final int mPool;
    private final SparseArray<Long> mSamples = new SparseArray<>();  // sound ID -> native sample, once loaded
    private int mNextSound = 1;
    private boolean mReleased;
    private OnLoadCompleteListener mOnLoadComplete;

    /** @deprecated use {@link SoundPool.Builder}. */
    @Deprecated
    public SoundPool(int maxStreams, int streamType, int srcQuality) {
        this(maxStreams, new AudioAttributes.Builder().setLegacyStreamType(streamType).build());
    }

    private SoundPool(int maxStreams, AudioAttributes attributes) {
        if (maxStreams <= 0) throw new IllegalArgumentException("Strictly positive maxStreams required");
        mMaxStreams = maxStreams;
        mAttributes = attributes;
        Looper looper = Looper.myLooper();
        mHandler = new Handler(looper != null ? looper : Looper.getMainLooper());
        mPool = nativeCreatePool();
    }

    private static synchronized ExecutorService loader() {
        if (sLoader == null) {
            sLoader = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "SoundPool-loader");
                t.setDaemon(true);
                return t;
            });
        }
        return sLoader;
    }

    // ---------------------------------------------------------------- loading

    public int load(String path, int priority) {
        final int id = nextSound();
        loader().execute(() -> {
            long sample = 0;
            try (FileInputStream in = new FileInputStream(path)) {
                sample = nativeLoad(nativeDup(in.getFD().getInt$()), 0, -1);
            } catch (IOException e) {
                android.util.Log.e("SoundPool", "error loading " + path + ": " + e);
            }
            loaded(id, sample);
        });
        return id;
    }

    public int load(Context context, int resId, int priority) {
        AssetFileDescriptor afd;
        try {
            afd = context.getResources().openRawResourceFd(resId);
        } catch (RuntimeException e) {
            android.util.Log.e("SoundPool", "error loading resource 0x" + Integer.toHexString(resId) + ": " + e);
            return 0;
        }
        try {
            return load(afd, priority);
        } finally {
            try {
                afd.close();
            } catch (IOException ignored) {
                // the loader holds its own descriptor
            }
        }
    }

    public int load(AssetFileDescriptor afd, int priority) {
        if (afd == null) return 0;
        long length = afd.getLength();
        if (length < 0) throw new IllegalArgumentException("no length for fd");
        return load(afd.getFileDescriptor(), afd.getStartOffset(), length, priority);
    }

    public int load(FileDescriptor fd, long offset, long length, int priority) {
        // The app may close its descriptor as soon as this returns: the loader reads a copy.
        final int copy = fd != null && fd.valid() ? nativeDup(fd.getInt$()) : -1;
        if (copy < 0) return 0;
        final int id = nextSound();
        loader().execute(() -> loaded(id, nativeLoad(copy, offset, length)));
        return id;
    }

    private synchronized int nextSound() {
        return mNextSound++;
    }

    /** On the loader thread: keeps the sample and tells the listener, on its looper. */
    private void loaded(int id, long sample) {
        synchronized (this) {
            if (mReleased) {
                nativeUnload(sample);
                return;
            }
            if (sample != 0) mSamples.put(id, sample);
        }
        final int status = sample != 0 ? 0 : 1;
        mHandler.post(() -> {
            OnLoadCompleteListener l;
            synchronized (this) {
                if (mReleased) return;
                l = mOnLoadComplete;
            }
            if (l != null) l.onLoadComplete(this, id, status);
        });
    }

    public boolean unload(int soundID) {
        long sample;
        synchronized (this) {
            Long s = mSamples.get(soundID);
            if (s == null) return false;
            mSamples.remove(soundID);
            sample = s;
        }
        nativeUnload(sample);  // a stream still playing it keeps its own reference
        return true;
    }

    // ---------------------------------------------------------------- streams

    /** A stream ID, or 0 when the sound isn't loaded or every stream outranks this one. */
    public final int play(int soundID, float leftVolume, float rightVolume, int priority, int loop, float rate) {
        long sample;
        synchronized (this) {
            if (mReleased) return 0;
            Long s = mSamples.get(soundID);
            if (s == null) return 0;
            sample = s;
            return nativePlay(mPool, mMaxStreams, sample, leftVolume, rightVolume, priority, loop, rate);
        }
    }

    public final void pause(int streamID) { nativePause(mPool, streamID); }
    public final void resume(int streamID) { nativeResume(mPool, streamID); }
    public final void stop(int streamID) { nativeStop(mPool, streamID); }
    public final void setVolume(int streamID, float leftVolume, float rightVolume) {
        nativeSetVolume(mPool, streamID, leftVolume, rightVolume);
    }
    /** @hide */
    public void setVolume(int streamID, float volume) { setVolume(streamID, volume, volume); }
    public final void setPriority(int streamID, int priority) { nativeSetPriority(mPool, streamID, priority); }
    public final void setLoop(int streamID, int loop) { nativeSetLoop(mPool, streamID, loop); }
    public final void setRate(int streamID, float rate) { nativeSetRate(mPool, streamID, rate); }
    public final void autoPause() { nativeAutoPause(mPool); }
    public final void autoResume() { nativeAutoResume(mPool); }

    public void setOnLoadCompleteListener(OnLoadCompleteListener listener) {
        synchronized (this) {
            mOnLoadComplete = listener;
        }
    }

    public final void release() {
        long[] samples;
        synchronized (this) {
            if (mReleased) return;
            mReleased = true;
            mOnLoadComplete = null;
            samples = new long[mSamples.size()];
            for (int i = 0; i < samples.length; i++) samples[i] = mSamples.valueAt(i);
            mSamples.clear();
        }
        nativeReleasePool(mPool);
        for (long s : samples) nativeUnload(s);
    }

    @Override
    protected void finalize() throws Throwable {
        try {
            release();
        } finally {
            super.finalize();
        }
    }

    /** Builds a SoundPool: one stream by default, as on Android. */
    public static class Builder {
        private int mMaxStreams = 1;
        private AudioAttributes mAttributes;

        public Builder() {}

        public Builder setMaxStreams(int maxStreams) {
            if (maxStreams <= 0) throw new IllegalArgumentException("Strictly positive value required for the maximum number of streams");
            mMaxStreams = maxStreams;
            return this;
        }

        public Builder setAudioAttributes(AudioAttributes attributes) {
            if (attributes == null) throw new IllegalArgumentException("Invalid null AudioAttributes");
            mAttributes = attributes;
            return this;
        }

        public Builder setAudioSessionId(int sessionId) { return this; }
        public Builder setContext(Context context) { return this; }

        public SoundPool build() {
            AudioAttributes a = mAttributes != null ? mAttributes
                    : new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build();
            return new SoundPool(mMaxStreams, a);
        }
    }

    private static native int nativeCreatePool();
    private static native int nativeDup(int fd);
    private static native long nativeLoad(int fd, long offset, long length);
    private static native void nativeUnload(long sample);
    private static native int nativePlay(int pool, int maxStreams, long sample, float left, float right, int priority,
            int loop, float rate);
    private static native void nativePause(int pool, int stream);
    private static native void nativeResume(int pool, int stream);
    private static native void nativeStop(int pool, int stream);
    private static native void nativeSetVolume(int pool, int stream, float left, float right);
    private static native void nativeSetPriority(int pool, int stream, int priority);
    private static native void nativeSetLoop(int pool, int stream, int loop);
    private static native void nativeSetRate(int pool, int stream, float rate);
    private static native void nativeAutoPause(int pool);
    private static native void nativeAutoResume(int pool);
    private static native void nativeReleasePool(int pool);
}
