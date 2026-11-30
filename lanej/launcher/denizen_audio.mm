// android.media.AudioTrack on a Core Audio output queue (AudioQueue).
//
// The app writes PCM (8-bit, 16-bit or float) into a ring of float samples; the queue's own
// thread drains it into three short buffers. A streaming track's blocking write() waits while
// the ring is full and the track is playing or paused, as on Android. A static track holds its
// whole sound and plays it once from the start (reloadStaticData rewinds).
//
// A released track's queue and samples are freed; its small header is kept, so a writer that
// read the handle just before release() sees "released" instead of freed memory.
//
//   DENIZEN_TEST_MUTE=1   tracks play at volume 0 (the queue still runs, so timing is real)
//   DENIZEN_AUDIO_LOG=1   log each track's format and, at release, frames played and peak level

#import <AudioToolbox/AudioToolbox.h>

#include <algorithm>
#include <cmath>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "denizen_launcher.h"

namespace {

constexpr int kBuffers = 3;
constexpr int kBufferFrames = 1024;

struct Track {
  AudioQueueRef queue = nullptr;
  AudioQueueBufferRef buffers[kBuffers] = {};
  pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
  pthread_cond_t changed = PTHREAD_COND_INITIALIZER;
  float* ring = nullptr;
  size_t capacity = 0;  // samples
  size_t readPos = 0;   // stream: ring index; static: offset into the sound
  size_t count = 0;     // stream: samples waiting; static: samples written
  int channels = 1;
  int rate = 44100;
  bool isStatic = false;
  bool running = false;  // AudioQueueStart called and not stopped
  bool primed = false;   // the buffers are enqueued
  bool paused = false;
  bool released = false;
  int writers = 0;
  uint64_t framesPlayed = 0;
  // For DENIZEN_AUDIO_LOG: over the track's life, samples written and played, and the loudest.
  uint64_t totalWritten = 0;
  uint64_t totalPlayed = 0;
  float peak = 0;
};

bool Muted() {
  static const bool muted = getenv("DENIZEN_TEST_MUTE") != nullptr;
  return muted;
}

bool Logging() {
  static const bool log = getenv("DENIZEN_AUDIO_LOG") != nullptr;
  return log;
}

// Moves up to the buffer's worth of samples from the ring into buf, silence after. Called with
// t->lock held.
void Fill(Track* t, AudioQueueBufferRef buf) {
  float* out = static_cast<float*>(buf->mAudioData);
  size_t want = buf->mAudioDataBytesCapacity / sizeof(float);
  want -= want % t->channels;
  size_t got = 0;
  if (t->isStatic) {
    got = std::min(want, t->count > t->readPos ? t->count - t->readPos : 0);
    memcpy(out, t->ring + t->readPos, got * sizeof(float));
    t->readPos += got;
  } else {
    got = std::min(want, t->count);
    size_t first = std::min(got, t->capacity - t->readPos);
    memcpy(out, t->ring + t->readPos, first * sizeof(float));
    memcpy(out + first, t->ring, (got - first) * sizeof(float));
    t->readPos = (t->readPos + got) % t->capacity;
    t->count -= got;
  }
  for (size_t i = 0; i < got; i++) t->peak = std::max(t->peak, fabsf(out[i]));
  memset(out + got, 0, (want - got) * sizeof(float));
  buf->mAudioDataByteSize = static_cast<UInt32>(want * sizeof(float));
  t->framesPlayed += got / t->channels;
  t->totalPlayed += got;
  pthread_cond_broadcast(&t->changed);
}

void OnBufferDone(void* user, AudioQueueRef queue, AudioQueueBufferRef buf) {
  Track* t = static_cast<Track*>(user);
  pthread_mutex_lock(&t->lock);
  bool stopped = !t->running || t->released;
  if (!stopped) Fill(t, buf);
  pthread_mutex_unlock(&t->lock);
  if (!stopped) AudioQueueEnqueueBuffer(queue, buf, 0, nullptr);
}

jlong Create(JNIEnv*, jclass, jint rate, jint channels, jint capacityFrames, jboolean isStatic) {
  if (channels < 1 || channels > 8 || rate < 4000 || capacityFrames <= 0) return 0;
  auto* t = new Track();
  t->rate = rate;
  t->channels = channels;
  t->isStatic = isStatic;
  // A streaming ring of at least 150 ms: the queue drains in ~20 ms steps, and an app that
  // asked for the minimum buffer would otherwise underrun between its writes.
  size_t frames = static_cast<size_t>(capacityFrames);
  if (!isStatic) frames = std::max(frames, static_cast<size_t>(rate) * 3 / 20);
  t->capacity = frames * channels;
  t->ring = static_cast<float*>(calloc(t->capacity, sizeof(float)));

  AudioStreamBasicDescription format = {};
  format.mSampleRate = rate;
  format.mFormatID = kAudioFormatLinearPCM;
  format.mFormatFlags = kAudioFormatFlagIsFloat | kAudioFormatFlagIsPacked;
  format.mChannelsPerFrame = channels;
  format.mBitsPerChannel = 32;
  format.mFramesPerPacket = 1;
  format.mBytesPerFrame = 4 * channels;
  format.mBytesPerPacket = 4 * channels;
  OSStatus err = AudioQueueNewOutput(&format, OnBufferDone, t, nullptr, nullptr, 0, &t->queue);
  for (int i = 0; err == noErr && i < kBuffers; i++) {
    err = AudioQueueAllocateBuffer(t->queue, kBufferFrames * format.mBytesPerFrame, &t->buffers[i]);
  }
  if (err != noErr || t->ring == nullptr) {
    fprintf(stderr, "denizen-art: AudioTrack: no output queue for %d Hz x %d (OSStatus %d)\n", rate, channels,
            static_cast<int>(err));
    if (t->queue) AudioQueueDispose(t->queue, true);
    free(t->ring);
    delete t;
    return 0;
  }
  if (Muted()) AudioQueueSetParameter(t->queue, kAudioQueueParam_Volume, 0);
  if (Logging()) {
    fprintf(stderr, "denizen-art: AudioTrack %p: %d Hz, %d ch, %s, %zu frames\n", t, rate, channels,
            isStatic ? "static" : "stream", frames);
  }
  return reinterpret_cast<jlong>(t);
}

Track* Get(jlong h) { return reinterpret_cast<Track*>(h); }

// Appends samples made by convert(i) for i in [0, n). Returns how many were taken, or -1 once
// released.
template <typename Convert>
int Push(Track* t, int n, bool blocking, Convert convert) {
  pthread_mutex_lock(&t->lock);
  if (t->released) {
    pthread_mutex_unlock(&t->lock);
    return -1;
  }
  t->writers++;
  int done = 0;
  while (done < n && !t->released) {
    size_t space = t->capacity - t->count;
    if (space < static_cast<size_t>(t->channels)) {
      // Full: a streaming write waits for the queue while the track plays (or is paused, until
      // it resumes or stops); otherwise it returns what fit.
      if (t->isStatic || !blocking || !t->running) break;
      pthread_cond_wait(&t->changed, &t->lock);
      continue;
    }
    size_t take = std::min(space, static_cast<size_t>(n - done));
    take -= take % t->channels;
    if (take == 0) break;
    size_t at = t->isStatic ? t->count : (t->readPos + t->count) % t->capacity;
    for (size_t i = 0; i < take; i++) {
      t->ring[at] = convert(done + static_cast<int>(i));
      if (++at == t->capacity) at = 0;
    }
    t->count += take;
    t->totalWritten += take;
    done += static_cast<int>(take);
  }
  bool released = t->released;
  t->writers--;
  pthread_cond_broadcast(&t->changed);
  pthread_mutex_unlock(&t->lock);
  return released && done == 0 ? -1 : done;
}

jint WriteShorts(JNIEnv* env, jclass, jlong h, jshortArray data, jint offset, jint count, jboolean blocking) {
  jshort* p = env->GetShortArrayElements(data, nullptr);
  int n = Push(Get(h), count, blocking, [&](int i) { return p[offset + i] / 32768.0f; });
  env->ReleaseShortArrayElements(data, p, JNI_ABORT);
  return n;
}

jint WriteFloats(JNIEnv* env, jclass, jlong h, jfloatArray data, jint offset, jint count, jboolean blocking) {
  jfloat* p = env->GetFloatArrayElements(data, nullptr);
  int n = Push(Get(h), count, blocking, [&](int i) { return std::max(-1.0f, std::min(1.0f, p[offset + i])); });
  env->ReleaseFloatArrayElements(data, p, JNI_ABORT);
  return n;
}

jint WriteBytes(JNIEnv* env, jclass, jlong h, jbyteArray data, jint offset, jint count, jboolean eightBit,
                jboolean blocking) {
  jbyte* p = env->GetByteArrayElements(data, nullptr);
  int n;
  if (eightBit) {
    n = Push(Get(h), count, blocking,
             [&](int i) { return (static_cast<uint8_t>(p[offset + i]) - 128) / 128.0f; });
  } else {
    n = Push(Get(h), count / 2, blocking, [&](int i) {
      int16_t s = static_cast<int16_t>(static_cast<uint8_t>(p[offset + 2 * i]) |
                                       (static_cast<uint8_t>(p[offset + 2 * i + 1]) << 8));
      return s / 32768.0f;
    });
    if (n > 0) n *= 2;
  }
  env->ReleaseByteArrayElements(data, p, JNI_ABORT);
  return n;
}

void Play(JNIEnv*, jclass, jlong h) {
  Track* t = Get(h);
  pthread_mutex_lock(&t->lock);
  if (t->released) {
    pthread_mutex_unlock(&t->lock);
    return;
  }
  t->running = true;
  t->paused = false;
  bool prime = !t->primed;
  if (prime) {
    for (auto* buf : t->buffers) Fill(t, buf);
    t->primed = true;
  }
  pthread_mutex_unlock(&t->lock);
  if (prime) {
    for (auto* buf : t->buffers) AudioQueueEnqueueBuffer(t->queue, buf, 0, nullptr);
  }
  AudioQueueStart(t->queue, nullptr);
}

void Pause(JNIEnv*, jclass, jlong h) {
  Track* t = Get(h);
  pthread_mutex_lock(&t->lock);
  bool live = !t->released && t->running;
  if (live) t->paused = true;
  pthread_mutex_unlock(&t->lock);
  if (live) AudioQueuePause(t->queue);
}

// Stops the queue at once and forgets what was queued (stream) or rewinds (static).
void Halt(Track* t) {
  pthread_mutex_lock(&t->lock);
  bool wasRunning = t->running || t->primed;
  t->running = false;
  t->paused = false;
  pthread_mutex_unlock(&t->lock);
  if (wasRunning) AudioQueueStop(t->queue, true);  // outside the lock: it waits for the callback
  pthread_mutex_lock(&t->lock);
  t->primed = false;
  if (t->isStatic) {
    t->readPos = 0;
  } else {
    t->readPos = 0;
    t->count = 0;
  }
  t->framesPlayed = 0;
  pthread_cond_broadcast(&t->changed);
  pthread_mutex_unlock(&t->lock);
}

void Stop(JNIEnv*, jclass, jlong h) {
  Track* t = Get(h);
  if (!t->released) Halt(t);
}

void Flush(JNIEnv*, jclass, jlong h) {
  Track* t = Get(h);
  pthread_mutex_lock(&t->lock);
  if (!t->running || t->paused) {  // Android flushes only a stopped or paused track
    t->count = 0;
    t->readPos = 0;
    pthread_cond_broadcast(&t->changed);
  }
  pthread_mutex_unlock(&t->lock);
}

void Rewind(JNIEnv*, jclass, jlong h) {
  Track* t = Get(h);
  pthread_mutex_lock(&t->lock);
  if (t->isStatic) t->readPos = 0;
  pthread_mutex_unlock(&t->lock);
}

void Release(JNIEnv*, jclass, jlong h) {
  Track* t = Get(h);
  if (t->released) return;
  Halt(t);
  pthread_mutex_lock(&t->lock);
  t->released = true;
  pthread_cond_broadcast(&t->changed);
  while (t->writers > 0) pthread_cond_wait(&t->changed, &t->lock);
  pthread_mutex_unlock(&t->lock);
  if (Logging()) {
    fprintf(stderr, "denizen-art: AudioTrack %p released: %llu samples written, %llu played, peak %.3f\n", t,
            static_cast<unsigned long long>(t->totalWritten), static_cast<unsigned long long>(t->totalPlayed),
            t->peak);
  }
  AudioQueueDispose(t->queue, true);
  t->queue = nullptr;
  free(t->ring);
  t->ring = nullptr;
}

void SetVolume(JNIEnv*, jclass, jlong h, jfloat volume) {
  Track* t = Get(h);
  if (!t->released && !Muted()) AudioQueueSetParameter(t->queue, kAudioQueueParam_Volume, volume);
}

jlong FramesPlayed(JNIEnv*, jclass, jlong h) {
  Track* t = Get(h);
  pthread_mutex_lock(&t->lock);
  jlong n = static_cast<jlong>(t->framesPlayed);
  pthread_mutex_unlock(&t->lock);
  return n;
}

}  // namespace

#define NM(name, sig, fn) {const_cast<char*>(name), const_cast<char*>(sig), reinterpret_cast<void*>(fn)}

void DzRegisterAudioNatives(JNIEnv* env, DzCheckJavaFn checkJava) {
  static const JNINativeMethod track[] = {
      NM("nativeCreate", "(IIIZ)J", Create),
      NM("nativeWriteShorts", "(J[SIIZ)I", WriteShorts),
      NM("nativeWriteFloats", "(J[FIIZ)I", WriteFloats),
      NM("nativeWriteBytes", "(J[BIIZZ)I", WriteBytes),
      NM("nativePlay", "(J)V", Play),
      NM("nativePause", "(J)V", Pause),
      NM("nativeStop", "(J)V", Stop),
      NM("nativeFlush", "(J)V", Flush),
      NM("nativeRewind", "(J)V", Rewind),
      NM("nativeRelease", "(J)V", Release),
      NM("nativeSetVolume", "(JF)V", SetVolume),
      NM("nativeFramesPlayed", "(J)J", FramesPlayed),
  };
  jclass c = env->FindClass("android/media/AudioTrack");
  if (c == nullptr || env->RegisterNatives(c, track, sizeof(track) / sizeof(track[0])) != JNI_OK) {
    checkJava(env, "android/media/AudioTrack");
    return;
  }
  env->DeleteLocalRef(c);
  DzRegisterMediaNatives(env, checkJava);
}
