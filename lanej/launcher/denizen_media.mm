// android.media's players and recorders on AudioToolbox: MediaPlayer, SoundPool, AudioRecord and
// MediaRecorder (audio). AudioToolbox is already linked for AudioTrack, so none of this loads a
// framework an app doesn't use; nothing here runs until an app makes one of these objects.
//
// Decoding: Ogg Vorbis with stb_vorbis (Core Audio has no Vorbis decoder); everything else Core
// Audio reads (WAV, MP3, AAC/M4A/MP4 audio, FLAC, CAF, AIFF, AMR, ADTS) with ExtAudioFile. Both read
// a byte range of a file descriptor, so an AssetFileDescriptor's offset and length work as given.
//
// MediaPlayer: one AudioQueue per playing player, at the source's own rate (Core Audio resamples
// to the device), decoding on the queue's thread a buffer at a time. The queue runs only while
// the player plays: pause, seek and the end stop it, so a paused or finished player costs nothing.
//
// SoundPool: sounds are decoded whole to 16-bit PCM (on the pool's loader thread, in Java). Every
// pool's streams mix into one stereo AudioQueue at 44.1 kHz (linear interpolation for the rate
// and the sound's own sample rate). The queue starts with the first stream and stops itself a
// few buffers after the last one ends, so silence costs no CPU.
//
// AudioRecord / MediaRecorder: an AudioQueue input in the format asked for (Core Audio converts
// from the microphone's), created at start and disposed at stop, feeding a ring the app reads
// from (AudioRecord) or an AAC file written by ExtAudioFile (MediaRecorder).
//
//   DENIZEN_TEST_MUTE=1      players and the mixer play at volume 0 (timing stays real)
//   DENIZEN_AUDIO_LOG=1      log formats, frames played and captured, the mixer starting/stopping
//   DENIZEN_TEST_FAKE_MIC=1  recordings capture a 440 Hz tone instead of the microphone, in real
//                            time (headless tests, and no microphone permission prompt)

#import <AudioToolbox/AudioToolbox.h>
#import <Foundation/Foundation.h>

#include <dispatch/dispatch.h>
#include <fcntl.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include <unistd.h>

#include <algorithm>
#include <atomic>
#include <cmath>
#include <memory>
#include <string>
#include <vector>

#include "denizen_launcher.h"

#define STB_VORBIS_HEADER_ONLY
#include "third_party/stb_vorbis.c"

namespace {

bool Muted() {
  static const bool muted = getenv("DENIZEN_TEST_MUTE") != nullptr;
  return muted;
}

bool Logging() {
  static const bool log = getenv("DENIZEN_AUDIO_LOG") != nullptr;
  return log;
}

bool FakeMic() {
  static const bool fake = getenv("DENIZEN_TEST_FAKE_MIC") != nullptr;
  return fake;
}

JavaVM* gVm = nullptr;
DzCheckJavaFn gCheckJava = nullptr;

// The calling thread's env (every caller here is a Java thread or the main thread).
JNIEnv* Env() {
  JNIEnv* env = nullptr;
  gVm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
  return env;
}

double Now() {
  struct timespec ts;
  clock_gettime(CLOCK_MONOTONIC, &ts);
  return ts.tv_sec + ts.tv_nsec / 1e9;
}

AudioStreamBasicDescription FloatFormat(double rate, int channels) {
  AudioStreamBasicDescription f = {};
  f.mSampleRate = rate;
  f.mFormatID = kAudioFormatLinearPCM;
  f.mFormatFlags = kAudioFormatFlagIsFloat | kAudioFormatFlagIsPacked;
  f.mChannelsPerFrame = static_cast<UInt32>(channels);
  f.mBitsPerChannel = 32;
  f.mFramesPerPacket = 1;
  f.mBytesPerFrame = 4 * static_cast<UInt32>(channels);
  f.mBytesPerPacket = f.mBytesPerFrame;
  return f;
}

AudioStreamBasicDescription Int16Format(double rate, int channels) {
  AudioStreamBasicDescription f = {};
  f.mSampleRate = rate;
  f.mFormatID = kAudioFormatLinearPCM;
  f.mFormatFlags = kAudioFormatFlagIsSignedInteger | kAudioFormatFlagIsPacked;
  f.mChannelsPerFrame = static_cast<UInt32>(channels);
  f.mBitsPerChannel = 16;
  f.mFramesPerPacket = 1;
  f.mBytesPerFrame = 2 * static_cast<UInt32>(channels);
  f.mBytesPerPacket = f.mBytesPerFrame;
  return f;
}

// ------------------------------------------------------------------------------------ decoding

// A byte range of an open file. The descriptor is owned (a dup of the app's).
struct Source {
  int fd = -1;
  int64_t offset = 0;
  int64_t length = 0;  // resolved at open: never "unknown"
};

void CloseSource(Source* s) {
  if (s->fd >= 0) close(s->fd);
  s->fd = -1;
}

// Dups fd and resolves the range; a negative length means "to the end of the file".
bool OpenSource(int fd, int64_t offset, int64_t length, Source* out, std::string* why) {
  struct stat st;
  if (fd < 0 || fstat(fd, &st) != 0) {
    *why = "bad file descriptor";
    return false;
  }
  if (offset < 0) offset = 0;
  int64_t rest = st.st_size > offset ? st.st_size - offset : 0;
  if (length < 0 || length > rest) length = rest;  // Android clamps a too-long range the same way
  int copy = fcntl(fd, F_DUPFD_CLOEXEC, 0);
  if (copy < 0) {
    *why = std::string("dup: ") + strerror(errno);
    return false;
  }
  out->fd = copy;
  out->offset = offset;
  out->length = length;
  return true;
}

// Pulls interleaved float frames from a source.
class Decoder {
 public:
  virtual ~Decoder() = default;
  // Up to max frames into out (max * channels floats). 0 at the end, negative on an error.
  virtual int64_t Read(float* out, int64_t max) = 0;
  virtual bool Seek(int64_t frame) = 0;
  int channels = 0;
  int rate = 0;
  int64_t frames = -1;  // -1: unknown
  const char* kind = "";
};

class VorbisDecoder : public Decoder {
 public:
  ~VorbisDecoder() override {
    if (v_ != nullptr) stb_vorbis_close(v_);  // closes the FILE
  }

  static std::unique_ptr<Decoder> Open(const Source& s, std::string* why) {
    int fd = fcntl(s.fd, F_DUPFD_CLOEXEC, 0);
    FILE* f = fd < 0 ? nullptr : fdopen(fd, "rb");
    if (f == nullptr) {
      if (fd >= 0) close(fd);
      *why = "cannot open the Ogg stream";
      return nullptr;
    }
    if (fseeko(f, s.offset, SEEK_SET) != 0 || s.length > UINT32_MAX) {
      fclose(f);
      *why = "cannot seek to the Ogg stream";
      return nullptr;
    }
    int err = 0;
    stb_vorbis* v = stb_vorbis_open_file_section(f, 1, &err, nullptr, static_cast<unsigned>(s.length));
    if (v == nullptr) {  // stb_vorbis closed f
      *why = "not an Ogg Vorbis stream (stb_vorbis error " + std::to_string(err) + ")";
      return nullptr;
    }
    auto d = std::unique_ptr<VorbisDecoder>(new VorbisDecoder());
    d->v_ = v;
    stb_vorbis_info info = stb_vorbis_get_info(v);
    d->channels = info.channels;
    d->rate = static_cast<int>(info.sample_rate);
    int64_t n = stb_vorbis_stream_length_in_samples64(v);
    d->frames = n > 0 ? n : -1;
    d->kind = "vorbis";
    if (d->channels < 1 || d->channels > 8 || d->rate < 1000) {
      *why = "unsupported Vorbis format";
      return nullptr;
    }
    return d;
  }

  int64_t Read(float* out, int64_t max) override {
    int64_t total = 0;
    while (total < max) {
      int want = static_cast<int>(std::min<int64_t>(max - total, 1 << 16));
      int n = stb_vorbis_get_samples_float_interleaved(v_, channels, out + total * channels, want * channels);
      if (n <= 0) break;
      total += n;
    }
    return total;
  }

  bool Seek(int64_t frame) override {
    if (frames > 0 && frame >= frames) frame = frames - 1;
    if (frame <= 0) {
      stb_vorbis_seek_start(v_);
      return true;
    }
    return stb_vorbis_seek(v_, static_cast<unsigned>(frame)) != 0;
  }

 private:
  VorbisDecoder() = default;
  stb_vorbis* v_ = nullptr;
};

class ExtDecoder : public Decoder {
 public:
  ~ExtDecoder() override {
    if (ext_ != nullptr) ExtAudioFileDispose(ext_);
    if (file_ != nullptr) AudioFileClose(file_);
  }

  static std::unique_ptr<Decoder> Open(const Source& s, AudioFileTypeID hint, std::string* why) {
    auto d = std::unique_ptr<ExtDecoder>(new ExtDecoder());
    d->src_ = s;
    OSStatus err = AudioFileOpenWithCallbacks(d.get(), ReadProc, nullptr, SizeProc, nullptr, hint, &d->file_);
    if (err != noErr && hint != 0) {
      d->file_ = nullptr;
      err = AudioFileOpenWithCallbacks(d.get(), ReadProc, nullptr, SizeProc, nullptr, 0, &d->file_);
    }
    if (err != noErr) {
      d->file_ = nullptr;
      *why = "Core Audio cannot read this format (OSStatus " + std::to_string(err) + ")";
      return nullptr;
    }
    err = ExtAudioFileWrapAudioFileID(d->file_, false, &d->ext_);
    AudioStreamBasicDescription fileFormat = {};
    UInt32 size = sizeof(fileFormat);
    if (err == noErr) err = ExtAudioFileGetProperty(d->ext_, kExtAudioFileProperty_FileDataFormat, &size, &fileFormat);
    if (err != noErr || fileFormat.mChannelsPerFrame < 1 || fileFormat.mChannelsPerFrame > 8 ||
        fileFormat.mSampleRate < 1000) {
      *why = "no audio track Core Audio can decode (OSStatus " + std::to_string(err) + ")";
      return nullptr;
    }
    d->channels = static_cast<int>(fileFormat.mChannelsPerFrame);
    d->rate = static_cast<int>(fileFormat.mSampleRate);
    AudioStreamBasicDescription client = FloatFormat(fileFormat.mSampleRate, d->channels);
    err = ExtAudioFileSetProperty(d->ext_, kExtAudioFileProperty_ClientDataFormat, sizeof(client), &client);
    if (err != noErr) {
      *why = "no decoder for this audio (OSStatus " + std::to_string(err) + ")";
      return nullptr;
    }
    SInt64 frames = 0;
    size = sizeof(frames);
    if (ExtAudioFileGetProperty(d->ext_, kExtAudioFileProperty_FileLengthFrames, &size, &frames) == noErr && frames > 0) {
      d->frames = frames;
    }
    d->kind = "core audio";
    return d;
  }

  int64_t Read(float* out, int64_t max) override {
    int64_t total = 0;
    while (total < max) {
      UInt32 n = static_cast<UInt32>(std::min<int64_t>(max - total, 1 << 16));
      AudioBufferList list;
      list.mNumberBuffers = 1;
      list.mBuffers[0].mNumberChannels = static_cast<UInt32>(channels);
      list.mBuffers[0].mDataByteSize = n * 4 * static_cast<UInt32>(channels);
      list.mBuffers[0].mData = out + total * channels;
      if (ExtAudioFileRead(ext_, &n, &list) != noErr) return total > 0 ? total : -1;
      if (n == 0) break;
      total += n;
    }
    return total;
  }

  bool Seek(int64_t frame) override { return ExtAudioFileSeek(ext_, std::max<int64_t>(frame, 0)) == noErr; }

 private:
  ExtDecoder() = default;

  static OSStatus ReadProc(void* user, SInt64 position, UInt32 request, void* buffer, UInt32* actual) {
    auto* d = static_cast<ExtDecoder*>(user);
    *actual = 0;
    if (position < 0) return kAudioFilePositionError;
    if (position >= d->src_.length) return noErr;
    size_t n = static_cast<size_t>(std::min<int64_t>(request, d->src_.length - position));
    ssize_t got = pread(d->src_.fd, buffer, n, d->src_.offset + position);
    if (got < 0) return kAudioFileUnspecifiedError;
    *actual = static_cast<UInt32>(got);
    return noErr;
  }

  static SInt64 SizeProc(void* user) { return static_cast<ExtDecoder*>(user)->src_.length; }

  Source src_;  // not owned: the caller's Source outlives the decoder
  AudioFileID file_ = nullptr;
  ExtAudioFileRef ext_ = nullptr;
};

// The decoder for a source, by its first bytes. The Source must outlive the decoder.
std::unique_ptr<Decoder> OpenDecoder(const Source& s, std::string* why) {
  uint8_t head[12] = {};
  ssize_t n = s.length > 0 ? pread(s.fd, head, sizeof(head), s.offset) : 0;
  if (n < 4) {
    *why = "empty or unreadable source";
    return nullptr;
  }
  if (memcmp(head, "MThd", 4) == 0) {
    *why = "MIDI playback is not supported";
    return nullptr;
  }
  if (memcmp(head, "OggS", 4) == 0) {
    std::string vorbisWhy;
    if (auto d = VorbisDecoder::Open(s, &vorbisWhy)) return d;
    // Not Vorbis (Opus, FLAC in Ogg): Core Audio may know it.
    auto d = ExtDecoder::Open(s, 0, why);
    if (!d) *why = vorbisWhy + "; " + *why;
    return d;
  }
  AudioFileTypeID hint = 0;
  if (memcmp(head, "RIFF", 4) == 0 && n >= 12 && memcmp(head + 8, "WAVE", 4) == 0) hint = kAudioFileWAVEType;
  else if (memcmp(head, "ID3", 3) == 0 || (head[0] == 0xFF && (head[1] & 0xE6) == 0xE2)) hint = kAudioFileMP3Type;
  else if (head[0] == 0xFF && (head[1] & 0xF6) == 0xF0) hint = kAudioFileAAC_ADTSType;
  else if (n >= 8 && memcmp(head + 4, "ftyp", 4) == 0) hint = kAudioFileMPEG4Type;
  else if (memcmp(head, "fLaC", 4) == 0) hint = kAudioFileFLACType;
  else if (memcmp(head, "caff", 4) == 0) hint = kAudioFileCAFType;
  else if (memcmp(head, "FORM", 4) == 0) hint = kAudioFileAIFFType;
  else if (memcmp(head, "#!AMR", 5) == 0) hint = kAudioFileAMRType;
  return ExtDecoder::Open(s, hint, why);
}

// ---------------------------------------------------------------------------------- MediaPlayer

constexpr int kPlayerBuffers = 3;
constexpr int kPlayerBufferFrames = 4096;
constexpr int kEventCompletion = 2;  // MediaPlayer.MEDIA_PLAYBACK_COMPLETE

jclass gPlayerClass = nullptr;
jmethodID gPlayerPostEvent = nullptr;

struct Player {
  std::atomic<int> refs{1};
  jobject ref = nullptr;  // global ref to the Java side's WeakReference<MediaPlayer>
  pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
  Source source;
  std::unique_ptr<Decoder> dec;
  AudioQueueRef queue = nullptr;
  AudioQueueBufferRef buffers[kPlayerBuffers] = {};
  bool running = false;    // the queue is started (playing)
  bool ended = false;      // the decoder ran out (not looping); the queue drains what's left
  bool finishing = false;  // completion is dispatched to the main thread
  bool looping = false;
  bool released = false;
  int queued = 0;           // buffers enqueued and not yet returned
  uint64_t generation = 0;  // bumped at every start and halt: a stale completion is dropped
  int64_t startPos = 0;     // the decoder frame the queue's timeline started at
  int64_t heldPos = 0;      // the position while not running (the decoder sits here)
  float gainL = 1, gainR = 1;
  uint64_t framesPlayed = 0;  // for DENIZEN_AUDIO_LOG
  float peak = 0;
};

void Retain(Player* p) { p->refs.fetch_add(1); }

void Unref(Player* p) {
  if (p->refs.fetch_sub(1) != 1) return;
  // Last reference: released, so no queue and no source remain.
  if (p->ref != nullptr) Env()->DeleteGlobalRef(p->ref);
  delete p;
}

Player* GetPlayer(jlong h) { return reinterpret_cast<Player*>(h); }

// Posts an event to the Java player, on the main thread (where every dispatch block runs).
void PostPlayerEvent(Player* p, int what, int arg1, int arg2) {
  JNIEnv* env = Env();
  if (env == nullptr || p->ref == nullptr) return;
  if (gPlayerPostEvent == nullptr) {
    gPlayerPostEvent = env->GetStaticMethodID(gPlayerClass, "postEventFromNative", "(Ljava/lang/Object;III)V");
    if (gPlayerPostEvent == nullptr) {
      gCheckJava(env, "MediaPlayer.postEventFromNative");
      return;
    }
  }
  env->CallStaticVoidMethod(gPlayerClass, gPlayerPostEvent, p->ref, what, arg1, arg2);
  gCheckJava(env, "MediaPlayer.postEventFromNative");
}

// Decodes the next buffer into buf. False when there is nothing left to play. Called with
// p->lock held.
bool FillPlayer(Player* p, AudioQueueBufferRef buf) {
  Decoder* d = p->dec.get();
  int ch = d->channels;
  float* out = static_cast<float*>(buf->mAudioData);
  int64_t got = 0;
  bool rewound = false;
  while (got < kPlayerBufferFrames) {
    int64_t n = d->Read(out + got * ch, kPlayerBufferFrames - got);
    if (n > 0) {
      got += n;
      rewound = false;
      continue;
    }
    // The end (or a decode error, played as the end). A looping player starts over, unless the
    // source has no frames at all.
    if (n == 0 && p->looping && !rewound && d->Seek(0)) {
      rewound = true;
      continue;
    }
    p->ended = true;
    break;
  }
  if (got == 0) return false;
  for (int64_t i = 0; i < got; i++) {
    float* f = out + i * ch;
    if (ch == 1) {
      f[0] *= std::max(p->gainL, p->gainR);
    } else {
      f[0] *= p->gainL;
      f[1] *= p->gainR;
    }
    for (int c = 0; c < ch; c++) p->peak = std::max(p->peak, fabsf(f[c]));
  }
  buf->mAudioDataByteSize = static_cast<UInt32>(got * ch * sizeof(float));
  return true;
}

void FinishPlayback(Player* p, uint64_t generation);

void OnPlayerBuffer(void* user, AudioQueueRef queue, AudioQueueBufferRef buf) {
  Player* p = static_cast<Player*>(user);
  pthread_mutex_lock(&p->lock);
  bool live = p->running && !p->released;
  if (live) {
    p->queued--;
    p->framesPlayed += buf->mAudioDataByteSize / (sizeof(float) * p->dec->channels);
  }
  bool more = live && !p->ended && FillPlayer(p, buf);
  if (more) p->queued++;
  bool done = live && p->queued == 0 && !p->finishing;
  uint64_t generation = p->generation;
  if (done) {
    p->finishing = true;
    Retain(p);
  }
  pthread_mutex_unlock(&p->lock);
  if (more) AudioQueueEnqueueBuffer(queue, buf, 0, nullptr);
  if (done) {
    dispatch_async(dispatch_get_main_queue(), ^{
      FinishPlayback(p, generation);
      Unref(p);
    });
  }
}

// The position the listener hears, in frames. Called with p->lock held.
int64_t PlayerPosition(Player* p) {
  if (!p->running) return p->heldPos;
  int64_t pos = p->startPos;
  AudioTimeStamp ts = {};
  if (AudioQueueGetCurrentTime(p->queue, nullptr, &ts, nullptr) == noErr &&
      (ts.mFlags & kAudioTimeStampSampleTimeValid) && ts.mSampleTime > 0) {
    pos += static_cast<int64_t>(ts.mSampleTime);
  }
  int64_t frames = p->dec->frames;
  if (frames > 0) pos = p->looping ? pos % frames : std::min(pos, frames);
  return pos;
}

// Stops the queue and leaves the decoder at the position heard. Returns whether it was playing.
bool HaltPlayer(Player* p) {
  pthread_mutex_lock(&p->lock);
  if (!p->running) {
    pthread_mutex_unlock(&p->lock);
    return false;
  }
  int64_t pos = PlayerPosition(p);
  p->running = false;
  p->generation++;
  pthread_mutex_unlock(&p->lock);
  AudioQueueStop(p->queue, true);  // outside the lock: it waits for a callback in progress
  pthread_mutex_lock(&p->lock);
  p->queued = 0;
  p->finishing = false;
  p->ended = false;
  p->heldPos = pos;
  p->dec->Seek(pos);
  pthread_mutex_unlock(&p->lock);
  return true;
}

void FinishPlayback(Player* p, uint64_t generation) {
  pthread_mutex_lock(&p->lock);
  bool current = !p->released && p->running && p->finishing && p->generation == generation;
  pthread_mutex_unlock(&p->lock);
  if (!current) return;
  HaltPlayer(p);
  pthread_mutex_lock(&p->lock);
  if (p->dec->frames > 0) p->heldPos = p->dec->frames;
  pthread_mutex_unlock(&p->lock);
  if (Logging()) {
    fprintf(stderr, "denizen-art: MediaPlayer %p: completed, %llu frames played, peak %.3f\n", p,
            static_cast<unsigned long long>(p->framesPlayed), p->peak);
  }
  PostPlayerEvent(p, kEventCompletion, 0, 0);
}

void DisposePlayerMedia(Player* p) {
  HaltPlayer(p);
  if (p->queue != nullptr) AudioQueueDispose(p->queue, true);
  p->queue = nullptr;
  p->dec.reset();
  CloseSource(&p->source);
  p->heldPos = 0;
  p->startPos = 0;
}

jlong Player_create(JNIEnv* env, jclass, jobject weakRef) {
  auto* p = new Player();
  p->ref = env->NewGlobalRef(weakRef);
  return reinterpret_cast<jlong>(p);
}

// 0, or -1 when the descriptor can't be used.
jint Player_setSource(JNIEnv*, jclass, jlong h, jint fd, jlong offset, jlong length) {
  Player* p = GetPlayer(h);
  DisposePlayerMedia(p);
  std::string why;
  if (!OpenSource(fd, offset, length, &p->source, &why)) {
    fprintf(stderr, "denizen-art: MediaPlayer: %s\n", why.c_str());
    return -1;
  }
  return 0;
}

// Opens the decoder (or rewinds it, after stop()). null on success, else why it failed.
jstring Player_prepare(JNIEnv* env, jclass, jlong h) {
  Player* p = GetPlayer(h);
  HaltPlayer(p);
  pthread_mutex_lock(&p->lock);
  std::string why;
  if (!p->dec) {
    if (p->source.fd < 0) why = "no data source";
    else p->dec = OpenDecoder(p->source, &why);
  }
  if (p->dec) {
    p->dec->Seek(0);
    p->heldPos = 0;
    if (Logging()) {
      fprintf(stderr, "denizen-art: MediaPlayer %p: %s, %d Hz, %d ch, %lld frames\n", p, p->dec->kind, p->dec->rate,
              p->dec->channels, static_cast<long long>(p->dec->frames));
    }
  }
  pthread_mutex_unlock(&p->lock);
  if (!p->dec) {
    fprintf(stderr, "denizen-art: MediaPlayer: cannot play the source: %s\n", why.c_str());
    return env->NewStringUTF(why.c_str());
  }
  return nullptr;
}

// 0 when playing (or already done: completion follows), negative when the queue can't start.
jint Player_start(JNIEnv*, jclass, jlong h) {
  Player* p = GetPlayer(h);
  pthread_mutex_lock(&p->lock);
  if (!p->dec || p->released) {
    pthread_mutex_unlock(&p->lock);
    return -1;
  }
  if (p->running) {
    pthread_mutex_unlock(&p->lock);
    return 0;
  }
  OSStatus err = noErr;
  if (p->queue == nullptr) {
    AudioStreamBasicDescription format = FloatFormat(p->dec->rate, p->dec->channels);
    err = AudioQueueNewOutput(&format, OnPlayerBuffer, p, nullptr, nullptr, 0, &p->queue);
    for (int i = 0; err == noErr && i < kPlayerBuffers; i++) {
      err = AudioQueueAllocateBuffer(p->queue, kPlayerBufferFrames * format.mBytesPerFrame, &p->buffers[i]);
    }
    if (err != noErr) {
      if (p->queue != nullptr) AudioQueueDispose(p->queue, true);
      p->queue = nullptr;
    } else if (Muted()) {
      AudioQueueSetParameter(p->queue, kAudioQueueParam_Volume, 0);
    }
  }
  if (err != noErr) {
    pthread_mutex_unlock(&p->lock);
    fprintf(stderr, "denizen-art: MediaPlayer: no output queue (OSStatus %d)\n", static_cast<int>(err));
    return -1;
  }
  p->ended = false;
  p->finishing = false;
  p->queued = 0;
  p->startPos = p->heldPos;
  p->running = true;
  p->generation++;
  AudioQueueBufferRef toQueue[kPlayerBuffers];
  int n = 0;
  for (auto* buf : p->buffers) {
    if (p->ended || !FillPlayer(p, buf)) break;
    toQueue[n++] = buf;
  }
  p->queued = n;
  uint64_t generation = p->generation;
  bool empty = n == 0;
  if (empty) {
    p->finishing = true;
    Retain(p);
  }
  pthread_mutex_unlock(&p->lock);
  if (empty) {  // already at the end: complete at once
    dispatch_async(dispatch_get_main_queue(), ^{
      FinishPlayback(p, generation);
      Unref(p);
    });
    return 0;
  }
  for (int i = 0; i < n; i++) AudioQueueEnqueueBuffer(p->queue, toQueue[i], 0, nullptr);
  if (Logging()) {
    fprintf(stderr, "denizen-art: MediaPlayer %p: playing from frame %lld\n", p, static_cast<long long>(p->startPos));
  }
  err = AudioQueueStart(p->queue, nullptr);
  if (err != noErr) {
    fprintf(stderr, "denizen-art: MediaPlayer: the output queue did not start (OSStatus %d)\n", static_cast<int>(err));
    HaltPlayer(p);
    return -1;
  }
  return 0;
}

void Player_pause(JNIEnv*, jclass, jlong h) { HaltPlayer(GetPlayer(h)); }

void Player_seek(JNIEnv*, jclass, jlong h, jint msec) {
  Player* p = GetPlayer(h);
  if (!p->dec) return;
  bool wasPlaying = HaltPlayer(p);
  pthread_mutex_lock(&p->lock);
  int64_t frame = static_cast<int64_t>(std::max(msec, 0)) * p->dec->rate / 1000;
  if (p->dec->frames > 0) frame = std::min(frame, p->dec->frames);
  p->heldPos = frame;
  p->dec->Seek(frame);
  pthread_mutex_unlock(&p->lock);
  if (wasPlaying) Player_start(nullptr, nullptr, h);
}

void Player_stop(JNIEnv*, jclass, jlong h) {
  Player* p = GetPlayer(h);
  HaltPlayer(p);
  pthread_mutex_lock(&p->lock);
  p->heldPos = 0;
  if (p->dec) p->dec->Seek(0);
  pthread_mutex_unlock(&p->lock);
}

jint Player_position(JNIEnv*, jclass, jlong h) {
  Player* p = GetPlayer(h);
  pthread_mutex_lock(&p->lock);
  jint ms = p->dec ? static_cast<jint>(PlayerPosition(p) * 1000 / p->dec->rate) : 0;
  pthread_mutex_unlock(&p->lock);
  return ms;
}

jint Player_duration(JNIEnv*, jclass, jlong h) {
  Player* p = GetPlayer(h);
  pthread_mutex_lock(&p->lock);
  jint ms = !p->dec ? 0 : p->dec->frames < 0 ? -1 : static_cast<jint>(p->dec->frames * 1000 / p->dec->rate);
  pthread_mutex_unlock(&p->lock);
  return ms;
}

void Player_setLooping(JNIEnv*, jclass, jlong h, jboolean looping) {
  Player* p = GetPlayer(h);
  pthread_mutex_lock(&p->lock);
  p->looping = looping;
  pthread_mutex_unlock(&p->lock);
}

void Player_setVolume(JNIEnv*, jclass, jlong h, jfloat left, jfloat right) {
  Player* p = GetPlayer(h);
  pthread_mutex_lock(&p->lock);
  p->gainL = std::max(0.0f, std::min(1.0f, left));
  p->gainR = std::max(0.0f, std::min(1.0f, right));
  pthread_mutex_unlock(&p->lock);
}

void Player_reset(JNIEnv*, jclass, jlong h) { DisposePlayerMedia(GetPlayer(h)); }

void Player_release(JNIEnv*, jclass, jlong h) {
  Player* p = GetPlayer(h);
  DisposePlayerMedia(p);
  pthread_mutex_lock(&p->lock);
  p->released = true;
  pthread_mutex_unlock(&p->lock);
  if (Logging() && p->framesPlayed > 0) {
    fprintf(stderr, "denizen-art: MediaPlayer %p released: %llu frames played, peak %.3f\n", p,
            static_cast<unsigned long long>(p->framesPlayed), p->peak);
  }
  Unref(p);
}

// ------------------------------------------------------------------------------------ SoundPool

constexpr double kMixRate = 44100;
constexpr int kMixBuffers = 3;
constexpr int kMixBufferFrames = 1024;  // 23 ms
constexpr int kMixIdleBuffers = 3;      // silent buffers before the mixer stops its queue
constexpr size_t kMaxSampleBytes = 32u << 20;

struct Sample {
  std::atomic<int> refs{1};
  std::vector<int16_t> pcm;  // interleaved, 1 or 2 channels
  int channels = 1;
  int rate = 44100;
  int64_t frames = 0;
};

void Unref(Sample* s) {
  if (s->refs.fetch_sub(1) == 1) delete s;
}

struct Voice {
  int id = 0;
  int pool = 0;
  Sample* sample = nullptr;  // one reference held
  double pos = 0;            // in the sample's frames
  float rate = 1;
  float left = 1, right = 1;
  int loop = 0;  // -1 forever, else repeats left
  int priority = 0;
  bool paused = false;
  bool autoPaused = false;
  uint64_t serial = 0;  // start order: the oldest of the lowest priority is stolen first
};

struct Mixer {
  pthread_mutex_t control = PTHREAD_MUTEX_INITIALIZER;  // serializes starting and stopping the queue
  pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;     // the voices; held by the queue's callback
  dispatch_queue_t stopper = nullptr;
  AudioQueueRef queue = nullptr;
  AudioQueueBufferRef buffers[kMixBuffers] = {};
  bool running = false;
  bool stopping = false;
  bool stopPending = false;
  int idle = 0;
  std::vector<Voice> voices;
  int nextStream = 1;
  int nextPool = 1;
  uint64_t serial = 0;
  uint64_t framesMixed = 0;
};

Mixer& Mix() {
  static Mixer* m = new Mixer();
  return *m;
}

bool AnyActive(const Mixer& m) {
  for (const Voice& v : m.voices) {
    if (!v.paused) return true;
  }
  return false;
}

// Renders one voice into out (stereo floats), adding. False when it finished.
bool RenderVoice(Voice& v, float* out, int frames) {
  const Sample* s = v.sample;
  const int16_t* pcm = s->pcm.data();
  const int64_t n = s->frames;
  const double step = v.rate * s->rate / kMixRate;
  const float scale = 1.0f / 32768.0f;
  for (int i = 0; i < frames; i++) {
    int64_t at = static_cast<int64_t>(v.pos);
    if (at >= n) {
      if (v.loop == 0) return false;
      if (v.loop > 0) v.loop--;
      v.pos -= static_cast<double>(n);
      at = static_cast<int64_t>(v.pos);
      if (at >= n || at < 0) return false;
    }
    float frac = static_cast<float>(v.pos - static_cast<double>(at));
    int64_t next = at + 1 < n ? at + 1 : (v.loop != 0 ? 0 : -1);
    if (s->channels == 1) {
      float a = pcm[at] * scale;
      float b = next >= 0 ? pcm[next] * scale : 0;
      float x = a + (b - a) * frac;
      out[2 * i] += x * v.left;
      out[2 * i + 1] += x * v.right;
    } else {
      float al = pcm[2 * at] * scale, ar = pcm[2 * at + 1] * scale;
      float bl = next >= 0 ? pcm[2 * next] * scale : 0, br = next >= 0 ? pcm[2 * next + 1] * scale : 0;
      out[2 * i] += (al + (bl - al) * frac) * v.left;
      out[2 * i + 1] += (ar + (br - ar) * frac) * v.right;
    }
    v.pos += step;
  }
  return true;
}

// Mixes the active voices into buf, dropping the finished ones. Called with m.lock held.
void MixInto(Mixer& m, AudioQueueBufferRef buf) {
  float* out = static_cast<float*>(buf->mAudioData);
  memset(out, 0, kMixBufferFrames * 2 * sizeof(float));
  for (size_t i = 0; i < m.voices.size();) {
    Voice& v = m.voices[i];
    if (v.paused || RenderVoice(v, out, kMixBufferFrames)) {
      i++;
      continue;
    }
    Unref(v.sample);
    m.voices.erase(m.voices.begin() + static_cast<long>(i));
  }
  for (int i = 0; i < kMixBufferFrames * 2; i++) out[i] = std::max(-1.0f, std::min(1.0f, out[i]));
  buf->mAudioDataByteSize = kMixBufferFrames * 2 * sizeof(float);
  m.framesMixed += kMixBufferFrames;
}

void StopMixerIfIdle();

void OnMixBuffer(void*, AudioQueueRef queue, AudioQueueBufferRef buf) {
  Mixer& m = Mix();
  pthread_mutex_lock(&m.lock);
  if (m.stopping || !m.running) {
    pthread_mutex_unlock(&m.lock);
    return;
  }
  MixInto(m, buf);
  m.idle = AnyActive(m) ? 0 : m.idle + 1;
  bool stop = m.idle >= kMixIdleBuffers && !m.stopPending;
  if (stop) m.stopPending = true;
  pthread_mutex_unlock(&m.lock);
  AudioQueueEnqueueBuffer(queue, buf, 0, nullptr);
  if (stop) dispatch_async(m.stopper, ^{ StopMixerIfIdle(); });
}

// Starts the mixer's queue unless it runs. False when there is no output.
bool EnsureMixerRunning() {
  Mixer& m = Mix();
  pthread_mutex_lock(&m.control);
  OSStatus err = noErr;
  if (m.queue == nullptr) {
    m.stopper = dispatch_queue_create("denizen.soundpool.stopper", DISPATCH_QUEUE_SERIAL);
    AudioStreamBasicDescription format = FloatFormat(kMixRate, 2);
    err = AudioQueueNewOutput(&format, OnMixBuffer, nullptr, nullptr, nullptr, 0, &m.queue);
    for (int i = 0; err == noErr && i < kMixBuffers; i++) {
      err = AudioQueueAllocateBuffer(m.queue, kMixBufferFrames * format.mBytesPerFrame, &m.buffers[i]);
    }
    if (err != noErr) {
      fprintf(stderr, "denizen-art: SoundPool: no output queue (OSStatus %d)\n", static_cast<int>(err));
      if (m.queue != nullptr) AudioQueueDispose(m.queue, true);
      m.queue = nullptr;
    } else if (Muted()) {
      AudioQueueSetParameter(m.queue, kAudioQueueParam_Volume, 0);
    }
  }
  if (m.queue != nullptr && !m.running) {
    pthread_mutex_lock(&m.lock);
    m.running = true;
    m.idle = 0;
    for (auto* buf : m.buffers) MixInto(m, buf);
    pthread_mutex_unlock(&m.lock);
    for (auto* buf : m.buffers) AudioQueueEnqueueBuffer(m.queue, buf, 0, nullptr);
    err = AudioQueueStart(m.queue, nullptr);
    if (err != noErr) {
      fprintf(stderr, "denizen-art: SoundPool: the output queue did not start (OSStatus %d)\n", static_cast<int>(err));
      pthread_mutex_lock(&m.lock);
      m.running = false;
      pthread_mutex_unlock(&m.lock);
      AudioQueueStop(m.queue, true);  // takes back the enqueued buffers
    } else if (Logging()) {
      fprintf(stderr, "denizen-art: SoundPool mixer: started\n");
    }
  }
  bool ok = m.queue != nullptr && m.running;
  pthread_mutex_unlock(&m.control);
  return ok;
}

void StopMixerIfIdle() {
  Mixer& m = Mix();
  pthread_mutex_lock(&m.control);
  pthread_mutex_lock(&m.lock);
  bool idle = m.running && !AnyActive(m);
  if (!idle) {
    m.stopPending = false;
    m.idle = 0;
  } else {
    m.stopping = true;
  }
  pthread_mutex_unlock(&m.lock);
  if (idle) {
    AudioQueueStop(m.queue, true);
    pthread_mutex_lock(&m.lock);
    m.running = false;
    m.stopping = false;
    m.stopPending = false;
    uint64_t mixed = m.framesMixed;
    pthread_mutex_unlock(&m.lock);
    if (Logging()) {
      fprintf(stderr, "denizen-art: SoundPool mixer: stopped (no stream playing), %llu frames mixed\n",
              static_cast<unsigned long long>(mixed));
    }
  }
  pthread_mutex_unlock(&m.control);
}

Voice* FindVoice(Mixer& m, int pool, int stream) {
  for (Voice& v : m.voices) {
    if (v.id == stream && v.pool == pool) return &v;
  }
  return nullptr;
}

jint Pool_create(JNIEnv*, jclass) {
  Mixer& m = Mix();
  pthread_mutex_lock(&m.lock);
  int id = m.nextPool++;
  pthread_mutex_unlock(&m.lock);
  return id;
}

jint Pool_dup(JNIEnv*, jclass, jint fd) { return fd < 0 ? -1 : fcntl(fd, F_DUPFD_CLOEXEC, 0); }

// Decodes a whole sound (on the caller's thread: the pool's loader). Takes ownership of fd.
jlong Pool_load(JNIEnv*, jclass, jint fd, jlong offset, jlong length) {
  Source src;
  std::string why;
  bool opened = OpenSource(fd, offset, length, &src, &why);
  if (fd >= 0) close(fd);
  if (!opened) {
    fprintf(stderr, "denizen-art: SoundPool: cannot load: %s\n", why.c_str());
    return 0;
  }
  std::unique_ptr<Decoder> d = OpenDecoder(src, &why);
  if (!d) {
    CloseSource(&src);
    fprintf(stderr, "denizen-art: SoundPool: cannot load: %s\n", why.c_str());
    return 0;
  }
  auto* s = new Sample();
  s->channels = std::min(d->channels, 2);
  s->rate = d->rate;
  if (d->frames > 0) s->pcm.reserve(static_cast<size_t>(d->frames) * s->channels);
  std::vector<float> chunk(4096 * static_cast<size_t>(d->channels));
  bool tooBig = false;
  while (true) {
    int64_t n = d->Read(chunk.data(), 4096);
    if (n <= 0) break;
    for (int64_t i = 0; i < n; i++) {
      for (int c = 0; c < s->channels; c++) {
        float x = std::max(-1.0f, std::min(1.0f, chunk[i * d->channels + c]));
        s->pcm.push_back(static_cast<int16_t>(lrintf(x * 32767.0f)));
      }
    }
    if (s->pcm.size() * sizeof(int16_t) > kMaxSampleBytes) {
      tooBig = true;
      break;
    }
  }
  const char* kind = d->kind;
  d.reset();
  CloseSource(&src);
  s->frames = static_cast<int64_t>(s->pcm.size()) / s->channels;
  if (tooBig || s->frames == 0) {
    fprintf(stderr, "denizen-art: SoundPool: cannot load: %s\n",
            tooBig ? "the sound is over 32 MB decoded" : "the sound has no samples");
    delete s;
    return 0;
  }
  s->pcm.shrink_to_fit();
  if (Logging()) {
    fprintf(stderr, "denizen-art: SoundPool: loaded %p (%s): %d Hz, %d ch, %lld frames\n", s, kind, s->rate,
            s->channels, static_cast<long long>(s->frames));
  }
  return reinterpret_cast<jlong>(s);
}

void Pool_unload(JNIEnv*, jclass, jlong sample) {
  if (sample != 0) Unref(reinterpret_cast<Sample*>(sample));
}

jint Pool_play(JNIEnv*, jclass, jint pool, jint maxStreams, jlong sample, jfloat left, jfloat right, jint priority,
               jint loop, jfloat rate) {
  if (sample == 0) return 0;
  Mixer& m = Mix();
  pthread_mutex_lock(&m.lock);
  int count = 0;
  Voice* victim = nullptr;
  for (Voice& v : m.voices) {
    if (v.pool != pool) continue;
    count++;
    if (victim == nullptr || v.priority < victim->priority ||
        (v.priority == victim->priority && v.serial < victim->serial)) {
      victim = &v;
    }
  }
  if (count >= std::max(maxStreams, 1)) {
    // Full: the lowest priority stream makes way, unless the new one ranks below it.
    if (victim == nullptr || victim->priority > priority) {
      pthread_mutex_unlock(&m.lock);
      return 0;
    }
    Unref(victim->sample);
    m.voices.erase(m.voices.begin() + (victim - m.voices.data()));
  }
  Voice v;
  v.id = m.nextStream++;
  if (m.nextStream <= 0) m.nextStream = 1;
  v.pool = pool;
  v.sample = reinterpret_cast<Sample*>(sample);
  v.sample->refs.fetch_add(1);
  v.left = std::max(0.0f, std::min(1.0f, left));
  v.right = std::max(0.0f, std::min(1.0f, right));
  v.priority = priority;
  v.loop = loop < -1 ? -1 : loop;
  v.rate = std::max(0.5f, std::min(2.0f, rate));
  v.serial = ++m.serial;
  m.voices.push_back(v);
  int id = v.id;
  pthread_mutex_unlock(&m.lock);
  if (!EnsureMixerRunning()) {
    pthread_mutex_lock(&m.lock);
    if (Voice* added = FindVoice(m, pool, id)) {
      Unref(added->sample);
      m.voices.erase(m.voices.begin() + (added - m.voices.data()));
    }
    pthread_mutex_unlock(&m.lock);
    return 0;
  }
  return id;
}

// Applies change to one stream of a pool (no-op if it ended). Returns whether it was found.
template <typename Change>
bool WithVoice(jint pool, jint stream, Change change) {
  Mixer& m = Mix();
  pthread_mutex_lock(&m.lock);
  Voice* v = FindVoice(m, pool, stream);
  if (v != nullptr) change(*v);
  pthread_mutex_unlock(&m.lock);
  return v != nullptr;
}

void Pool_pause(JNIEnv*, jclass, jint pool, jint stream) {
  WithVoice(pool, stream, [](Voice& v) { v.paused = true; });
}

void Pool_resume(JNIEnv*, jclass, jint pool, jint stream) {
  bool resumed = false;
  WithVoice(pool, stream, [&](Voice& v) {
    resumed = v.paused;
    v.paused = false;
    v.autoPaused = false;
  });
  if (resumed) EnsureMixerRunning();
}

void Pool_stop(JNIEnv*, jclass, jint pool, jint stream) {
  Mixer& m = Mix();
  pthread_mutex_lock(&m.lock);
  if (Voice* v = FindVoice(m, pool, stream)) {
    Unref(v->sample);
    m.voices.erase(m.voices.begin() + (v - m.voices.data()));
  }
  pthread_mutex_unlock(&m.lock);
}

void Pool_setVolume(JNIEnv*, jclass, jint pool, jint stream, jfloat left, jfloat right) {
  WithVoice(pool, stream, [&](Voice& v) {
    v.left = std::max(0.0f, std::min(1.0f, left));
    v.right = std::max(0.0f, std::min(1.0f, right));
  });
}

void Pool_setPriority(JNIEnv*, jclass, jint pool, jint stream, jint priority) {
  WithVoice(pool, stream, [&](Voice& v) { v.priority = priority; });
}

void Pool_setLoop(JNIEnv*, jclass, jint pool, jint stream, jint loop) {
  WithVoice(pool, stream, [&](Voice& v) { v.loop = loop < -1 ? -1 : loop; });
}

void Pool_setRate(JNIEnv*, jclass, jint pool, jint stream, jfloat rate) {
  WithVoice(pool, stream, [&](Voice& v) { v.rate = std::max(0.5f, std::min(2.0f, rate)); });
}

void Pool_autoPause(JNIEnv*, jclass, jint pool) {
  Mixer& m = Mix();
  pthread_mutex_lock(&m.lock);
  for (Voice& v : m.voices) {
    if (v.pool == pool && !v.paused) v.paused = v.autoPaused = true;
  }
  pthread_mutex_unlock(&m.lock);
}

void Pool_autoResume(JNIEnv*, jclass, jint pool) {
  Mixer& m = Mix();
  bool any = false;
  pthread_mutex_lock(&m.lock);
  for (Voice& v : m.voices) {
    if (v.pool == pool && v.autoPaused) {
      v.paused = v.autoPaused = false;
      any = true;
    }
  }
  pthread_mutex_unlock(&m.lock);
  if (any) EnsureMixerRunning();
}

void Pool_release(JNIEnv*, jclass, jint pool) {
  Mixer& m = Mix();
  pthread_mutex_lock(&m.lock);
  for (size_t i = 0; i < m.voices.size();) {
    if (m.voices[i].pool == pool) {
      Unref(m.voices[i].sample);
      m.voices.erase(m.voices.begin() + static_cast<long>(i));
    } else {
      i++;
    }
  }
  pthread_mutex_unlock(&m.lock);
}

// ------------------------------------------------------------------- AudioRecord, MediaRecorder

constexpr int kCaptureBuffers = 4;
constexpr int kEncodingFloat = 4;  // AudioFormat.ENCODING_PCM_FLOAT (16-bit otherwise)

struct Capture {
  pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
  pthread_cond_t changed = PTHREAD_COND_INITIALIZER;
  AudioQueueRef queue = nullptr;
  AudioQueueBufferRef buffers[kCaptureBuffers] = {};
  pthread_t fake = nullptr;  // DENIZEN_TEST_FAKE_MIC's generator thread
  int rate = 44100;
  int channels = 1;
  bool isFloat = false;
  int frameBytes = 2;
  int bufferFrames = 0;
  uint8_t* ring = nullptr;  // AudioRecord: what the app reads; null for MediaRecorder
  size_t capacity = 0;      // bytes
  size_t readPos = 0;
  size_t count = 0;
  bool running = false;
  bool paused = false;
  int readers = 0;
  ExtAudioFileRef file = nullptr;  // MediaRecorder
  float peakSinceAsked = 0;
  float peak = 0;
  uint64_t frames = 0;
  uint64_t dropped = 0;  // frames the app didn't read in time (overrun)
};

Capture* GetCapture(jlong h) { return reinterpret_cast<Capture*>(h); }

// Takes in captured PCM: into the ring (dropping the oldest on overrun) and the file.
void TakeCaptured(Capture* c, const void* data, UInt32 bytes) {
  UInt32 frames = bytes / c->frameBytes;
  if (frames == 0) return;
  float loudest = 0;
  if (c->isFloat) {
    const float* f = static_cast<const float*>(data);
    for (UInt32 i = 0; i < frames * c->channels; i++) loudest = std::max(loudest, fabsf(f[i]));
  } else {
    const int16_t* s = static_cast<const int16_t*>(data);
    for (UInt32 i = 0; i < frames * c->channels; i++) loudest = std::max(loudest, std::abs(s[i]) / 32768.0f);
  }
  pthread_mutex_lock(&c->lock);
  if (!c->running || c->paused) {
    pthread_mutex_unlock(&c->lock);
    return;
  }
  c->peak = std::max(c->peak, loudest);
  c->peakSinceAsked = std::max(c->peakSinceAsked, loudest);
  c->frames += frames;
  if (c->ring != nullptr) {
    const uint8_t* in = static_cast<const uint8_t*>(data);
    size_t n = std::min<size_t>(bytes - bytes % c->frameBytes, c->capacity);
    in += (bytes - bytes % c->frameBytes) - n;
    size_t space = c->capacity - c->count;
    if (n > space) {  // overrun: forget the oldest
      size_t drop = n - space;
      c->readPos = (c->readPos + drop) % c->capacity;
      c->count -= drop;
      c->dropped += drop / c->frameBytes;
    }
    size_t at = (c->readPos + c->count) % c->capacity;
    size_t first = std::min(n, c->capacity - at);
    memcpy(c->ring + at, in, first);
    memcpy(c->ring, in + first, n - first);
    c->count += n;
    pthread_cond_broadcast(&c->changed);
  }
  ExtAudioFileRef file = c->file;
  pthread_mutex_unlock(&c->lock);
  if (file != nullptr) {
    AudioBufferList list;
    list.mNumberBuffers = 1;
    list.mBuffers[0].mNumberChannels = static_cast<UInt32>(c->channels);
    list.mBuffers[0].mDataByteSize = frames * c->frameBytes;
    list.mBuffers[0].mData = const_cast<void*>(data);
    ExtAudioFileWriteAsync(file, frames, &list);
  }
}

void OnCaptureBuffer(void* user, AudioQueueRef queue, AudioQueueBufferRef buf, const AudioTimeStamp*, UInt32,
                     const AudioStreamPacketDescription*) {
  Capture* c = static_cast<Capture*>(user);
  TakeCaptured(c, buf->mAudioData, buf->mAudioDataByteSize);
  pthread_mutex_lock(&c->lock);
  bool running = c->running;
  pthread_mutex_unlock(&c->lock);
  if (running) AudioQueueEnqueueBuffer(queue, buf, 0, nullptr);
}

// DENIZEN_TEST_FAKE_MIC: a 440 Hz tone at half scale, delivered a buffer at a time in real time.
void* FakeMicThread(void* user) {
  Capture* c = static_cast<Capture*>(user);
  std::vector<uint8_t> buf(static_cast<size_t>(c->bufferFrames) * c->frameBytes);
  double phase = 0;
  double next = Now();
  while (true) {
    pthread_mutex_lock(&c->lock);
    bool running = c->running;
    pthread_mutex_unlock(&c->lock);
    if (!running) break;
    for (int i = 0; i < c->bufferFrames; i++) {
      float x = 0.5f * static_cast<float>(sin(phase));
      phase += 2 * M_PI * 440 / c->rate;
      for (int ch = 0; ch < c->channels; ch++) {
        if (c->isFloat) reinterpret_cast<float*>(buf.data())[i * c->channels + ch] = x;
        else reinterpret_cast<int16_t*>(buf.data())[i * c->channels + ch] = static_cast<int16_t>(x * 32767);
      }
    }
    TakeCaptured(c, buf.data(), static_cast<UInt32>(buf.size()));
    next += static_cast<double>(c->bufferFrames) / c->rate;
    double wait = next - Now();
    if (wait > 0) usleep(static_cast<useconds_t>(wait * 1e6));
  }
  return nullptr;
}

// Starts capturing; file (MediaRecorder) or a ring of ringBytes (AudioRecord). Null on failure.
Capture* StartCapture(int rate, int channels, bool isFloat, size_t ringBytes, ExtAudioFileRef file) {
  auto* c = new Capture();
  c->rate = rate;
  c->channels = channels;
  c->isFloat = isFloat;
  c->frameBytes = (isFloat ? 4 : 2) * channels;
  c->bufferFrames = std::max(rate / 50, 160);  // 20 ms
  c->file = file;
  if (ringBytes > 0) {
    c->capacity = ringBytes - ringBytes % c->frameBytes;
    c->ring = static_cast<uint8_t*>(malloc(c->capacity));
  }
  c->running = true;
  if (FakeMic()) {
    if (pthread_create(&c->fake, nullptr, FakeMicThread, c) != 0) c->fake = nullptr;
    if (c->fake != nullptr) return c;
  } else {
    AudioStreamBasicDescription format = isFloat ? FloatFormat(rate, channels) : Int16Format(rate, channels);
    OSStatus err = AudioQueueNewInput(&format, OnCaptureBuffer, c, nullptr, nullptr, 0, &c->queue);
    for (int i = 0; err == noErr && i < kCaptureBuffers; i++) {
      err = AudioQueueAllocateBuffer(c->queue, static_cast<UInt32>(c->bufferFrames * c->frameBytes), &c->buffers[i]);
      if (err == noErr) err = AudioQueueEnqueueBuffer(c->queue, c->buffers[i], 0, nullptr);
    }
    if (err == noErr) err = AudioQueueStart(c->queue, nullptr);
    if (err == noErr) return c;
    fprintf(stderr, "denizen-art: no microphone input at %d Hz x %d (OSStatus %d)\n", rate, channels,
            static_cast<int>(err));
    if (c->queue != nullptr) AudioQueueDispose(c->queue, true);
  }
  free(c->ring);
  delete c;
  return nullptr;
}

// Stops capturing: a reader blocked in read() returns what it has. c stays valid.
void HaltCapture(Capture* c) {
  pthread_mutex_lock(&c->lock);
  bool running = c->running;
  c->running = false;
  pthread_cond_broadcast(&c->changed);
  pthread_mutex_unlock(&c->lock);
  if (!running) return;
  if (c->queue != nullptr) AudioQueueStop(c->queue, true);
  if (c->fake != nullptr) pthread_join(c->fake, nullptr);
  c->fake = nullptr;
}

// Halts and frees c, after any reader still inside read() has left.
void StopCapture(Capture* c) {
  HaltCapture(c);
  pthread_mutex_lock(&c->lock);
  while (c->readers > 0) pthread_cond_wait(&c->changed, &c->lock);
  pthread_mutex_unlock(&c->lock);
  if (c->queue != nullptr) AudioQueueDispose(c->queue, true);
  if (c->file != nullptr) ExtAudioFileDispose(c->file);  // writes the file's header and index
  if (Logging()) {
    fprintf(stderr, "denizen-art: capture %p stopped: %llu frames captured at %d Hz x %d, %llu dropped, peak %.3f\n", c,
            static_cast<unsigned long long>(c->frames), c->rate, c->channels,
            static_cast<unsigned long long>(c->dropped), c->peak);
  }
  free(c->ring);
  delete c;
}

// Copies up to bytes of captured PCM into out. Blocking reads wait for all of it; a microphone
// that delivers nothing for a second (no permission, no device) reads as silence, as a muted one
// does on Android, rather than hanging the app. Returns bytes, or -1 once stopped and drained.
template <typename Copy>
int ReadCaptured(Capture* c, size_t bytes, bool blocking, Copy copy) {
  bytes -= bytes % c->frameBytes;
  pthread_mutex_lock(&c->lock);
  c->readers++;
  size_t done = 0;
  double lastData = Now();
  while (done < bytes) {
    if (c->count > 0) {
      size_t n = std::min(bytes - done, c->count);
      size_t first = std::min(n, c->capacity - c->readPos);
      copy(done, c->ring + c->readPos, first);
      copy(done + first, c->ring, n - first);
      c->readPos = (c->readPos + n) % c->capacity;
      c->count -= n;
      done += n;
      lastData = Now();
      continue;
    }
    if (!blocking || !c->running) break;
    if (Now() - lastData > 1.0) {
      copy(done, nullptr, bytes - done);  // silence
      done = bytes;
      break;
    }
    struct timespec until;
    clock_gettime(CLOCK_REALTIME, &until);
    until.tv_nsec += 100 * 1000 * 1000;
    if (until.tv_nsec >= 1000000000) {
      until.tv_sec++;
      until.tv_nsec -= 1000000000;
    }
    pthread_cond_timedwait(&c->changed, &c->lock, &until);
  }
  bool stopped = !c->running;
  c->readers--;
  pthread_cond_broadcast(&c->changed);
  pthread_mutex_unlock(&c->lock);
  return done == 0 && stopped ? -1 : static_cast<int>(done);
}

jlong Record_start(JNIEnv*, jclass, jint rate, jint channels, jint encoding, jint bufferBytes) {
  bool isFloat = encoding == kEncodingFloat;
  int frameBytes = (isFloat ? 4 : 2) * channels;
  // At least half a second, so an app reading a little late loses nothing.
  size_t ring = std::max<size_t>(static_cast<size_t>(bufferBytes) * 2, static_cast<size_t>(rate / 2) * frameBytes);
  Capture* c = StartCapture(rate, channels, isFloat, ring, nullptr);
  if (c != nullptr && Logging()) {
    fprintf(stderr, "denizen-art: AudioRecord %p: recording %d Hz, %d ch, %s%s\n", c, rate, channels,
            isFloat ? "float" : "16-bit", FakeMic() ? " (fake microphone)" : "");
  }
  return reinterpret_cast<jlong>(c);
}

void Record_stop(JNIEnv*, jclass, jlong h) {
  if (h != 0) StopCapture(GetCapture(h));
}

void Record_halt(JNIEnv*, jclass, jlong h) {
  if (h != 0) HaltCapture(GetCapture(h));
}

// eightBit: the app asked for unsigned 8-bit; the capture is 16-bit, two bytes for each one read.
jint Record_readBytes(JNIEnv* env, jclass, jlong h, jbyteArray data, jint offset, jint size, jboolean eightBit,
                      jboolean blocking) {
  Capture* c = GetCapture(h);
  jbyte* p = env->GetByteArrayElements(data, nullptr);
  int n;
  if (eightBit) {
    n = ReadCaptured(c, static_cast<size_t>(size) * 2, blocking, [&](size_t at, const uint8_t* src, size_t len) {
      for (size_t i = 0; i + 1 < len; i += 2) {
        int16_t s = src == nullptr ? 0 : static_cast<int16_t>(src[i] | (src[i + 1] << 8));
        p[offset + (at + i) / 2] = static_cast<jbyte>((s >> 8) + 128);
      }
    });
    if (n > 0) n /= 2;
  } else {
    n = ReadCaptured(c, static_cast<size_t>(size), blocking, [&](size_t at, const uint8_t* src, size_t len) {
      if (src == nullptr) memset(p + offset + at, 0, len);
      else memcpy(p + offset + at, src, len);
    });
  }
  env->ReleaseByteArrayElements(data, p, 0);
  return n;
}

jint Record_readShorts(JNIEnv* env, jclass, jlong h, jshortArray data, jint offset, jint size, jboolean blocking) {
  Capture* c = GetCapture(h);
  jshort* p = env->GetShortArrayElements(data, nullptr);
  uint8_t* base = reinterpret_cast<uint8_t*>(p + offset);
  int n = ReadCaptured(c, static_cast<size_t>(size) * 2, blocking, [&](size_t at, const uint8_t* src, size_t len) {
    if (src == nullptr) memset(base + at, 0, len);
    else memcpy(base + at, src, len);
  });
  env->ReleaseShortArrayElements(data, p, 0);
  return n > 0 ? n / 2 : n;
}

jint Record_readFloats(JNIEnv* env, jclass, jlong h, jfloatArray data, jint offset, jint size, jboolean blocking) {
  Capture* c = GetCapture(h);
  jfloat* p = env->GetFloatArrayElements(data, nullptr);
  uint8_t* base = reinterpret_cast<uint8_t*>(p + offset);
  int n = ReadCaptured(c, static_cast<size_t>(size) * 4, blocking, [&](size_t at, const uint8_t* src, size_t len) {
    if (src == nullptr) memset(base + at, 0, len);
    else memcpy(base + at, src, len);
  });
  env->ReleaseFloatArrayElements(data, p, 0);
  return n > 0 ? n / 4 : n;
}

jlong Record_framesCaptured(JNIEnv*, jclass, jlong h) {
  Capture* c = GetCapture(h);
  pthread_mutex_lock(&c->lock);
  jlong n = static_cast<jlong>(c->frames);
  pthread_mutex_unlock(&c->lock);
  return n;
}

// MediaRecorder output formats (MediaRecorder.OutputFormat) to Core Audio file types.
AudioFileTypeID RecorderFileType(int outputFormat) {
  switch (outputFormat) {
    case 1: return kAudioFile3GPType;       // THREE_GPP
    case 6: return kAudioFileAAC_ADTSType;  // AAC_ADTS
    default: return kAudioFileM4AType;      // DEFAULT, MPEG_4, and the formats with no encoder here
  }
}

// Starts recording AAC (HE-AAC for MediaRecorder.AudioEncoder.HE_AAC) to path. 0 on failure.
jlong Recorder_start(JNIEnv* env, jclass, jstring jpath, jint outputFormat, jint encoder, jint rate, jint channels,
                     jint bitRate) {
  const char* chars = env->GetStringUTFChars(jpath, nullptr);
  NSURL* url = [NSURL fileURLWithPath:[NSString stringWithUTF8String:chars]];
  env->ReleaseStringUTFChars(jpath, chars);
  AudioStreamBasicDescription aac = {};
  aac.mSampleRate = rate;
  aac.mFormatID = encoder == 4 ? kAudioFormatMPEG4AAC_HE : kAudioFormatMPEG4AAC;
  aac.mChannelsPerFrame = static_cast<UInt32>(channels);
  aac.mFramesPerPacket = encoder == 4 ? 2048 : 1024;
  AudioFileTypeID type = RecorderFileType(outputFormat);
  ExtAudioFileRef file = nullptr;
  OSStatus err = ExtAudioFileCreateWithURL((__bridge CFURLRef)url, type, &aac, nullptr, kAudioFileFlags_EraseFile, &file);
  if (err != noErr && type != kAudioFileM4AType) {  // a container Core Audio won't write AAC into
    err = ExtAudioFileCreateWithURL((__bridge CFURLRef)url, kAudioFileM4AType, &aac, nullptr, kAudioFileFlags_EraseFile,
                                    &file);
  }
  AudioStreamBasicDescription pcm = Int16Format(rate, channels);
  if (err == noErr) err = ExtAudioFileSetProperty(file, kExtAudioFileProperty_ClientDataFormat, sizeof(pcm), &pcm);
  if (err == noErr && bitRate > 0) {
    AudioConverterRef converter = nullptr;
    UInt32 size = sizeof(converter);
    if (ExtAudioFileGetProperty(file, kExtAudioFileProperty_AudioConverter, &size, &converter) == noErr && converter) {
      UInt32 bits = static_cast<UInt32>(bitRate);
      if (AudioConverterSetProperty(converter, kAudioConverterEncodeBitRate, sizeof(bits), &bits) == noErr) {
        CFArrayRef config = nullptr;
        ExtAudioFileSetProperty(file, kExtAudioFileProperty_ConverterConfig, sizeof(config), &config);
      }
    }
  }
  if (err == noErr) err = ExtAudioFileWriteAsync(file, 0, nullptr);  // primes the async writer on this thread
  if (err != noErr) {
    fprintf(stderr, "denizen-art: MediaRecorder: cannot write AAC at %d Hz x %d (OSStatus %d)\n", rate, channels,
            static_cast<int>(err));
    if (file != nullptr) ExtAudioFileDispose(file);
    return 0;
  }
  Capture* c = StartCapture(rate, channels, false, 0, file);
  if (c != nullptr && Logging()) {
    fprintf(stderr, "denizen-art: MediaRecorder %p: recording %d Hz, %d ch%s\n", c, rate, channels,
            FakeMic() ? " (fake microphone)" : "");
  }
  if (c == nullptr) ExtAudioFileDispose(file);
  return reinterpret_cast<jlong>(c);
}

void Recorder_setPaused(JNIEnv*, jclass, jlong h, jboolean paused) {
  Capture* c = GetCapture(h);
  pthread_mutex_lock(&c->lock);
  c->paused = paused;
  pthread_mutex_unlock(&c->lock);
}

// The loudest sample since the last call, 0 to 32767.
jint Recorder_maxAmplitude(JNIEnv*, jclass, jlong h) {
  Capture* c = GetCapture(h);
  pthread_mutex_lock(&c->lock);
  jint a = static_cast<jint>(std::min(1.0f, c->peakSinceAsked) * 32767);
  c->peakSinceAsked = 0;
  pthread_mutex_unlock(&c->lock);
  return a;
}

}  // namespace

#define NM(name, sig, fn) {const_cast<char*>(name), const_cast<char*>(sig), reinterpret_cast<void*>(fn)}

namespace {

bool Register(JNIEnv* env, const char* cls, const JNINativeMethod* methods, int n, jclass* keep) {
  jclass c = env->FindClass(cls);
  if (c == nullptr || env->RegisterNatives(c, methods, n) != JNI_OK) {
    gCheckJava(env, cls);
    return false;
  }
  if (keep != nullptr) *keep = static_cast<jclass>(env->NewGlobalRef(c));
  env->DeleteLocalRef(c);
  return true;
}

}  // namespace

void DzRegisterMediaNatives(JNIEnv* env, DzCheckJavaFn checkJava) {
  env->GetJavaVM(&gVm);
  gCheckJava = checkJava;
  static const JNINativeMethod player[] = {
      NM("nativeCreate", "(Ljava/lang/Object;)J", Player_create),
      NM("nativeSetSource", "(JIJJ)I", Player_setSource),
      NM("nativePrepare", "(J)Ljava/lang/String;", Player_prepare),
      NM("nativeStart", "(J)I", Player_start),
      NM("nativePause", "(J)V", Player_pause),
      NM("nativeSeek", "(JI)V", Player_seek),
      NM("nativeStop", "(J)V", Player_stop),
      NM("nativePosition", "(J)I", Player_position),
      NM("nativeDuration", "(J)I", Player_duration),
      NM("nativeSetLooping", "(JZ)V", Player_setLooping),
      NM("nativeSetVolume", "(JFF)V", Player_setVolume),
      NM("nativeReset", "(J)V", Player_reset),
      NM("nativeRelease", "(J)V", Player_release),
  };
  static const JNINativeMethod pool[] = {
      NM("nativeCreatePool", "()I", Pool_create),
      NM("nativeDup", "(I)I", Pool_dup),
      NM("nativeLoad", "(IJJ)J", Pool_load),
      NM("nativeUnload", "(J)V", Pool_unload),
      NM("nativePlay", "(IIJFFIIF)I", Pool_play),
      NM("nativePause", "(II)V", Pool_pause),
      NM("nativeResume", "(II)V", Pool_resume),
      NM("nativeStop", "(II)V", Pool_stop),
      NM("nativeSetVolume", "(IIFF)V", Pool_setVolume),
      NM("nativeSetPriority", "(III)V", Pool_setPriority),
      NM("nativeSetLoop", "(III)V", Pool_setLoop),
      NM("nativeSetRate", "(IIF)V", Pool_setRate),
      NM("nativeAutoPause", "(I)V", Pool_autoPause),
      NM("nativeAutoResume", "(I)V", Pool_autoResume),
      NM("nativeReleasePool", "(I)V", Pool_release),
  };
  static const JNINativeMethod record[] = {
      NM("nativeStart", "(IIII)J", Record_start),
      NM("nativeHalt", "(J)V", Record_halt),
      NM("nativeFree", "(J)V", Record_stop),
      NM("nativeReadBytes", "(J[BIIZZ)I", Record_readBytes),
      NM("nativeReadShorts", "(J[SIIZ)I", Record_readShorts),
      NM("nativeReadFloats", "(J[FIIZ)I", Record_readFloats),
      NM("nativeFramesCaptured", "(J)J", Record_framesCaptured),
  };
  static const JNINativeMethod recorder[] = {
      NM("nativeStart", "(Ljava/lang/String;IIIII)J", Recorder_start),
      NM("nativeStop", "(J)V", Record_stop),
      NM("nativeSetPaused", "(JZ)V", Recorder_setPaused),
      NM("nativeMaxAmplitude", "(J)I", Recorder_maxAmplitude),
  };
  Register(env, "android/media/MediaPlayer", player, sizeof(player) / sizeof(player[0]), &gPlayerClass);
  Register(env, "android/media/SoundPool", pool, sizeof(pool) / sizeof(pool[0]), nullptr);
  Register(env, "android/media/AudioRecord", record, sizeof(record) / sizeof(record[0]), nullptr);
  Register(env, "android/media/MediaRecorder", recorder, sizeof(recorder) / sizeof(recorder[0]), nullptr);
}
