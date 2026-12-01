package work.denizen.audiotest;

import android.app.Activity;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.media.SoundPool;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;

/**
 * Exercises android.media on the Mac, one step after another, logging each result as
 * "audiotest: ..." for lanej/audiotest/check.sh: SoundPool (Ogg, WAV and an M4A asset, streams,
 * pause/resume, rate, maxStreams), MediaPlayer (a raw .ogg by create(), an asset by prepareAsync,
 * an android.resource: URI, the audio of an MP4, seekTo and the position, the state errors),
 * AudioRecord (one second of 16-bit mono at 16 kHz) and MediaRecorder (one second of AAC, then
 * played back). Ends with "audiotest: done", after which nothing should be playing.
 */
public class AudioActivity extends Activity {
    private static final String TAG = "audiotest";

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private TextView mText;
    private SoundPool mPool;
    private int mLoaded;
    private int mOgg, mWav, mM4a;

    private void log(String s) {
        Log.i(TAG, s);
        System.err.println("audiotest: " + s);
        mHandler.post(() -> mText.append(s + "\n"));  // views only on the main thread, as on Android
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.audio);
        mText = findViewById(R.id.log);
        soundPool();
    }

    // ---------------------------------------------------------------- SoundPool

    private void soundPool() {
        mPool = new SoundPool.Builder().setMaxStreams(2).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .build();
        mPool.setOnLoadCompleteListener((pool, id, status) -> {
            boolean main = Looper.myLooper() == Looper.getMainLooper();
            log("soundpool loaded " + id + " status " + status + (main ? " on main" : " off main"));
            if (++mLoaded == 3) mHandler.post(this::soundPoolPlay);
        });
        mOgg = mPool.load(this, R.raw.beep_ogg, 1);
        mWav = mPool.load(this, R.raw.tone_wav, 1);
        try (AssetFileDescriptor afd = getAssets().openFd("tone.m4a")) {
            mM4a = mPool.load(afd, 1);
        } catch (IOException e) {
            log("soundpool asset failed: " + e);
        }
        log("soundpool ids " + mOgg + " " + mWav + " " + mM4a + ", play before load: " + mPool.play(mOgg, 1, 1, 0, 0, 1));
    }

    private void soundPoolPlay() {
        int a = mPool.play(mOgg, 1f, 0.5f, 1, 0, 1f);
        int b = mPool.play(mWav, 0.5f, 1f, 1, 1, 1.5f);  // loops once at 1.5x
        // A third stream with maxStreams 2: lower priority than both, so it doesn't play.
        int c = mPool.play(mM4a, 1f, 1f, 0, 0, 1f);
        log("soundpool streams " + (a > 0) + " " + (b > 0) + " lowpriority=" + c);
        mPool.pause(a);
        mPool.resume(a);
        mPool.setRate(b, 0.75f);
        mHandler.postDelayed(() -> {
            int d = mPool.play(mM4a, 1f, 1f, 2, 0, 1f);  // higher priority: takes the oldest stream's place
            log("soundpool steal " + (d > 0));
            mPool.autoPause();
            mPool.autoResume();
        }, 200);
        mHandler.postDelayed(() -> {
            mPool.stop(b);
            log("soundpool unload " + mPool.unload(mWav) + " again " + mPool.unload(mWav));
            mPool.release();
            log("soundpool released");
            mediaPlayerOgg();
        }, 1200);
    }

    // ---------------------------------------------------------------- MediaPlayer

    private void mediaPlayerOgg() {
        MediaPlayer mp = MediaPlayer.create(this, R.raw.beep_ogg);
        if (mp == null) {
            log("mediaplayer ogg create failed");
            mediaPlayerAsset();
            return;
        }
        log("mediaplayer ogg duration " + mp.getDuration());
        final long started = System.nanoTime();
        // A second player chained after the first, as games loop music without a gap.
        MediaPlayer next = MediaPlayer.create(this, R.raw.beep_ogg);
        mp.setNextMediaPlayer(next);
        next.setOnInfoListener((p, what, extra) -> {
            log("mediaplayer next info " + (what == MediaPlayer.MEDIA_INFO_STARTED_AS_NEXT ? "started as next" : what)
                    + ", playing " + p.isPlaying());
            return true;
        });
        next.setOnCompletionListener(p -> {
            log("mediaplayer next completed");
            p.release();
            mediaPlayerAsset();
        });
        mp.setOnCompletionListener(p -> {
            long ms = (System.nanoTime() - started) / 1000000;
            log("mediaplayer ogg completed after " + (ms >= 400 && ms < 1500 ? "about 0.5 s" : ms + " ms")
                    + ", playing " + p.isPlaying());
            p.release();
        });
        mp.start();
        log("mediaplayer ogg playing " + mp.isPlaying());
    }

    private void mediaPlayerAsset() {
        MediaPlayer mp = new MediaPlayer();
        try (AssetFileDescriptor afd = getAssets().openFd("tone.m4a")) {
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
        } catch (IOException e) {
            log("mediaplayer asset failed: " + e);
            return;
        }
        mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());
        mp.setOnPreparedListener(p -> {
            log("mediaplayer m4a prepared, duration " + p.getDuration()
                    + (Looper.myLooper() == Looper.getMainLooper() ? " on main" : " off main"));
            p.start();
        });
        mp.setOnCompletionListener(p -> {
            log("mediaplayer m4a completed");
            p.release();
            mediaPlayerUri();
        });
        try {
            mp.setDataSource(getApplicationInfo().sourceDir);
        } catch (IllegalStateException e) {
            log("mediaplayer setDataSource twice: IllegalStateException");
        } catch (IOException e) {
            log("mediaplayer setDataSource twice: " + e);
        }
        mp.prepareAsync();
    }

    private void mediaPlayerUri() {
        Uri uri = Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.tone_wav);
        MediaPlayer mp = MediaPlayer.create(this, uri);
        if (mp == null) {
            log("mediaplayer uri create failed");
            mediaPlayerVideo();
            return;
        }
        log("mediaplayer wav duration " + mp.getDuration());
        mp.setOnSeekCompleteListener(p -> log("mediaplayer seek complete"));
        mp.start();
        mHandler.postDelayed(() -> {
            int pos = mp.getCurrentPosition();
            log("mediaplayer wav position after 300 ms " + (pos >= 150 && pos <= 500 ? "in range" : pos));
            mp.pause();
            int paused = mp.getCurrentPosition();
            mp.seekTo(1000);
            log("mediaplayer wav paused " + !mp.isPlaying() + ", seek to " + mp.getCurrentPosition()
                    + (Math.abs(paused - pos) < 100 ? ", paused where it was" : ", paused at " + paused));
            mp.setLooping(true);
            mp.start();
            mHandler.postDelayed(() -> {
                int looped = mp.getCurrentPosition();
                log("mediaplayer wav looping, position " + (looped < 1000 ? "wrapped" : looped) + ", playing " + mp.isPlaying());
                mp.stop();
                mp.start();  // Stopped: an error (-38)
                mp.release();
                mediaPlayerVideo();
            }, 900);
        }, 300);
        mp.setOnErrorListener((p, what, extra) -> {
            log("mediaplayer error " + what + "," + extra);
            return true;
        });
    }

    private void mediaPlayerVideo() {
        MediaPlayer idle = new MediaPlayer();
        idle.setOnErrorListener((p, what, extra) -> {
            log("mediaplayer idle error " + what + "," + extra);
            p.release();
            return true;
        });
        idle.start();  // Idle: error (-38, 0), delivered on this looper
        MediaPlayer mp = new MediaPlayer();
        try (AssetFileDescriptor afd = getAssets().openFd("clip.mp4")) {
            mp.setDataSource(afd);
            mp.prepare();
        } catch (IOException e) {
            log("mediaplayer mp4 failed: " + e);
            audioRecord();
            return;
        }
        log("mediaplayer mp4 audio duration " + mp.getDuration() + ", video " + mp.getVideoWidth() + "x" + mp.getVideoHeight());
        mp.setOnCompletionListener(p -> {
            log("mediaplayer mp4 completed");
            p.release();
            unplayable();
        });
        mp.start();
    }

    private void unplayable() {
        MediaPlayer mp = new MediaPlayer();
        try {
            mp.setDataSource(getApplicationInfo().sourceDir);  // a zip, not audio
            mp.prepare();
            log("mediaplayer unplayable prepared?");
        } catch (IOException e) {
            log("mediaplayer unplayable: IOException");
        }
        mp.release();
        audioRecord();
    }

    // ---------------------------------------------------------------- AudioRecord

    private void audioRecord() {
        int min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int bad = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_24BIT_PACKED);
        log("audiorecord min buffer " + (min > 0) + ", bad format " + bad);
        AudioRecord rec = new AudioRecord(MediaRecorder.AudioSource.MIC, 16000, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, min * 4);
        log("audiorecord state " + rec.getState());
        new Thread(() -> {
            rec.startRecording();
            log("audiorecord recording " + (rec.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING));
            short[] buf = new short[1600];
            int total = 0;
            int peak = 0;
            long t0 = System.nanoTime();
            while (total < 16000) {
                int n = rec.read(buf, 0, buf.length);
                if (n <= 0) {
                    log("audiorecord read returned " + n);
                    break;
                }
                for (int i = 0; i < n; i++) peak = Math.max(peak, Math.abs(buf[i]));
                total += n;
            }
            long ms = (System.nanoTime() - t0) / 1000000;
            rec.stop();
            rec.release();
            log("audiorecord read " + total + " samples in " + (ms > 700 && ms < 1500 ? "about 1 s" : ms + " ms")
                    + ", peak " + (peak > 10000 ? "loud" : peak));
            mHandler.post(this::mediaRecorder);
        }, "recorder").start();
    }

    // ---------------------------------------------------------------- MediaRecorder

    private void mediaRecorder() {
        File out = new File(getCacheDir(), "rec.m4a");
        MediaRecorder r = new MediaRecorder();
        try {
            r.start();
        } catch (IllegalStateException e) {
            log("mediarecorder start before prepare: IllegalStateException");
        }
        r.setAudioSource(MediaRecorder.AudioSource.MIC);
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        r.setAudioSamplingRate(44100);
        r.setAudioEncodingBitRate(96000);
        r.setOutputFile(out.getPath());
        try {
            r.prepare();
        } catch (IOException e) {
            log("mediarecorder prepare failed: " + e);
            done();
            return;
        }
        r.start();
        mHandler.postDelayed(() -> {
            int amp = r.getMaxAmplitude();
            r.stop();
            r.release();
            log("mediarecorder stopped, amplitude " + (amp > 10000 ? "loud" : amp) + ", file " + (out.length() > 1000));
            MediaPlayer mp = new MediaPlayer();
            try {
                mp.setDataSource(out.getPath());
                mp.prepare();
                int d = mp.getDuration();
                log("mediarecorder playback duration " + (d > 800 && d < 1300 ? "about 1 s" : d + " ms"));
            } catch (IOException e) {
                log("mediarecorder playback failed: " + e);
            }
            mp.release();
            done();
        }, 1000);
    }

    private void done() {
        log("done");
    }
}
