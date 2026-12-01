// android.speech.tts on AVSpeechSynthesizer: the natives of android.speech.tts.MacSpeech.
//
// AVFoundation costs launch time and memory, so denizen-art does not link it: this file is
// libdenizen-speech.dylib, opened the first time an app speaks or asks about voices
// (MacSpeech.ensureLoaded). Each TextToSpeech has one DZSpeech: a queue of utterances spoken
// one at a time, so that QUEUE_FLUSH, stop() and the utterance callbacks follow Android's
// order (start, then done or stopped, per utterance). Everything runs on the main thread,
// where the callbacks into Java are made too. In headless test runs (DENIZEN_HEADLESS=1)
// speech is synthesized into buffers rather than played, so tests hear nothing but still see
// AVSpeechSynthesizer produce each utterance and the callbacks fire.

#import <AVFoundation/AVFoundation.h>
#include <jni.h>
#include <stdlib.h>
#include <string.h>

#include <vector>

#include "denizen_launcher.h"

namespace {

JavaVM* gSpeechVm = nullptr;
DzCheckJavaFn gSpeechCheckJava = nullptr;
jmethodID gOnEvent = nullptr;  // MacSpeech.onEvent(int type, String utteranceId, int arg)

// MacSpeech's event types.
enum : int { kEventStart = 1, kEventDone = 2, kEventStopped = 3, kEventError = 4 };

JNIEnv* SpeechEnv() {
  JNIEnv* env = nullptr;
  gSpeechVm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
  return env;
}

NSString* ToNS(JNIEnv* env, jstring s) {
  if (s == nullptr) return nil;
  const jchar* chars = env->GetStringChars(s, nullptr);
  NSString* out = [NSString stringWithCharacters:reinterpret_cast<const unichar*>(chars)
                                          length:static_cast<NSUInteger>(env->GetStringLength(s))];
  env->ReleaseStringChars(s, chars);
  return out;
}

jstring ToJava(JNIEnv* env, NSString* s) {
  if (s == nil) return nullptr;
  NSUInteger n = s.length;
  std::vector<unichar> buf(n);
  [s getCharacters:buf.data() range:NSMakeRange(0, n)];
  return env->NewString(reinterpret_cast<const jchar*>(buf.data()), static_cast<jsize>(n));
}

// Headless test runs synthesize silently (see the top of the file).
bool SynthesizeSilently() {
  const char* headless = getenv("DENIZEN_HEADLESS");
  return headless != nullptr && strcmp(headless, "1") == 0;
}

}  // namespace

// One queued utterance: text to speak with its voice settings, or a silence of silenceMs.
@interface DZSpeechItem : NSObject
@property(nonatomic, copy) NSString* text;
@property(nonatomic, copy) NSString* utteranceId;
@property(nonatomic, copy) NSString* voiceId;
@property(nonatomic) float rate;    // Android's: 1 is normal
@property(nonatomic) float pitch;   // Android's: 1 is normal
@property(nonatomic) float volume;  // 0 to 1
@property(nonatomic) long silenceMs;
@property(nonatomic) BOOL started;
@end

@implementation DZSpeechItem
@end

@interface DZSpeech : NSObject <AVSpeechSynthesizerDelegate>
@property(atomic) BOOL busy;  // read from any thread by isSpeaking
@end

@implementation DZSpeech {
  jobject _peer;  // global ref to the MacSpeech
  AVSpeechSynthesizer* _synth;
  NSMutableArray<DZSpeechItem*>* _queue;
  DZSpeechItem* _current;
  AVSpeechUtterance* _currentUtterance;
}

- (instancetype)initWithPeer:(jobject)peer env:(JNIEnv*)env {
  if ((self = [super init])) {
    _peer = env->NewGlobalRef(peer);
    _synth = [[AVSpeechSynthesizer alloc] init];
    _synth.delegate = self;
    _queue = [NSMutableArray array];
  }
  return self;
}

- (void)report:(int)type item:(DZSpeechItem*)item arg:(int)arg {
  if (_peer == nullptr) return;
  JNIEnv* env = SpeechEnv();
  jstring jid = ToJava(env, item.utteranceId);
  env->CallVoidMethod(_peer, gOnEvent, type, jid, arg);
  if (jid != nullptr) env->DeleteLocalRef(jid);
  if (gSpeechCheckJava != nullptr) gSpeechCheckJava(env, "TextToSpeech callback");
}

- (void)enqueue:(DZSpeechItem*)item flush:(BOOL)flush {
  if (flush) [self stopAllReporting:YES];
  [_queue addObject:item];
  self.busy = YES;
  [self startNext];
}

- (void)startNext {
  if (_current != nil) return;
  if (_queue.count == 0) {
    self.busy = NO;
    return;
  }
  DZSpeechItem* item = _queue.firstObject;
  [_queue removeObjectAtIndex:0];
  _current = item;
  if (item.text == nil) {
    [self markStarted:item];
    __weak DZSpeech* weakSelf = self;
    dispatch_after(dispatch_time(DISPATCH_TIME_NOW, static_cast<int64_t>(item.silenceMs) * NSEC_PER_MSEC),
                   dispatch_get_main_queue(), ^{
                     [weakSelf finish:item];
                   });
    return;
  }
  AVSpeechUtterance* u = [AVSpeechUtterance speechUtteranceWithString:item.text];
  AVSpeechSynthesisVoice* voice = item.voiceId != nil ? [AVSpeechSynthesisVoice voiceWithIdentifier:item.voiceId] : nil;
  if (voice != nil) u.voice = voice;
  float rate = AVSpeechUtteranceDefaultSpeechRate * item.rate;
  u.rate = fminf(fmaxf(rate, AVSpeechUtteranceMinimumSpeechRate), AVSpeechUtteranceMaximumSpeechRate);
  u.pitchMultiplier = fminf(fmaxf(item.pitch, 0.5f), 2.0f);
  u.volume = fminf(fmaxf(item.volume, 0.0f), 1.0f);
  _currentUtterance = u;
  if (!SynthesizeSilently()) {
    [_synth speakUtterance:u];  // the delegate reports start and finish
    return;
  }
  __weak DZSpeech* weakSelf = self;
  [_synth writeUtterance:u
        toBufferCallback:^(AVAudioBuffer* buffer) {
          AVAudioPCMBuffer* pcm = [buffer isKindOfClass:[AVAudioPCMBuffer class]] ? (AVAudioPCMBuffer*)buffer : nil;
          BOOL last = pcm == nil || pcm.frameLength == 0;
          dispatch_async(dispatch_get_main_queue(), ^{
            DZSpeech* strongSelf = weakSelf;
            if (strongSelf == nil) return;
            if (last) {
              [strongSelf markStarted:item];  // an utterance with no audio still starts before it ends
              [strongSelf finish:item];
            } else {
              [strongSelf markStarted:item];
            }
          });
        }];
}

- (void)markStarted:(DZSpeechItem*)item {
  if (item != _current || item.started) return;
  item.started = YES;
  [self report:kEventStart item:item arg:0];
}

// The current item finished on its own: done, then the next one. Stale finishes (an item
// already stopped or flushed) are ignored.
- (void)finish:(DZSpeechItem*)item {
  if (item != _current) return;
  _current = nil;
  _currentUtterance = nil;
  [self report:kEventDone item:item arg:0];
  [self startNext];
}

// Stops the current item (reported stopped, interrupted when it had started) and drops the
// queue (each reported stopped, not interrupted), as Android's flush and stop() do.
- (void)stopAllReporting:(BOOL)report {
  DZSpeechItem* current = _current;
  NSArray<DZSpeechItem*>* queued = [_queue copy];
  _current = nil;
  _currentUtterance = nil;
  [_queue removeAllObjects];
  self.busy = NO;
  [_synth stopSpeakingAtBoundary:AVSpeechBoundaryImmediate];
  if (!report) return;
  if (current != nil) [self report:kEventStopped item:current arg:current.started ? 1 : 0];
  for (DZSpeechItem* item in queued) [self report:kEventStopped item:item arg:0];
}

- (void)destroyWithEnv:(JNIEnv*)env {
  [self stopAllReporting:NO];
  _synth.delegate = nil;
  if (_peer != nullptr) {
    env->DeleteGlobalRef(_peer);
    _peer = nullptr;
  }
}

- (DZSpeechItem*)itemFor:(AVSpeechUtterance*)utterance {
  return utterance == _currentUtterance ? _current : nil;
}

- (void)speechSynthesizer:(AVSpeechSynthesizer*)synthesizer didStartSpeechUtterance:(AVSpeechUtterance*)utterance {
  DZSpeechItem* item = [self itemFor:utterance];
  if (item != nil) [self markStarted:item];
}

- (void)speechSynthesizer:(AVSpeechSynthesizer*)synthesizer didFinishSpeechUtterance:(AVSpeechUtterance*)utterance {
  DZSpeechItem* item = [self itemFor:utterance];
  if (item == nil) return;
  [self markStarted:item];
  [self finish:item];
}

@end

namespace {

DZSpeech* Peer(jlong handle) { return (__bridge DZSpeech*)reinterpret_cast<void*>(handle); }

// On the main thread now when called there, else asynchronously there (never waiting on it).
void OnMain(dispatch_block_t work) {
  if ([NSThread isMainThread]) {
    work();
  } else {
    dispatch_async(dispatch_get_main_queue(), work);
  }
}

jlong Speech_create(JNIEnv* env, jclass, jobject peer) {
  DZSpeech* speech = [[DZSpeech alloc] initWithPeer:peer env:env];
  return reinterpret_cast<jlong>(CFBridgingRetain(speech));
}

void Speech_speak(JNIEnv* env, jclass, jlong handle, jstring text, jstring utteranceId, jfloat rate, jfloat pitch,
                  jfloat volume, jstring voiceId, jboolean flush) {
  DZSpeechItem* item = [[DZSpeechItem alloc] init];
  item.text = ToNS(env, text) ?: @"";
  item.utteranceId = ToNS(env, utteranceId);
  item.voiceId = ToNS(env, voiceId);
  item.rate = rate;
  item.pitch = pitch;
  item.volume = volume;
  DZSpeech* speech = Peer(handle);
  BOOL f = flush == JNI_TRUE;
  OnMain(^{
    [speech enqueue:item flush:f];
  });
}

void Speech_silence(JNIEnv* env, jclass, jlong handle, jlong durationMs, jstring utteranceId, jboolean flush) {
  DZSpeechItem* item = [[DZSpeechItem alloc] init];
  item.utteranceId = ToNS(env, utteranceId);
  item.silenceMs = durationMs < 0 ? 0 : static_cast<long>(durationMs);
  DZSpeech* speech = Peer(handle);
  BOOL f = flush == JNI_TRUE;
  OnMain(^{
    [speech enqueue:item flush:f];
  });
}

void Speech_stop(JNIEnv*, jclass, jlong handle) {
  DZSpeech* speech = Peer(handle);
  OnMain(^{
    [speech stopAllReporting:YES];
  });
}

jboolean Speech_isSpeaking(JNIEnv*, jclass, jlong handle) { return Peer(handle).busy ? JNI_TRUE : JNI_FALSE; }

// Stops silently, drops the Java peer, and releases the object (after any queued main-thread work).
void Speech_destroy(JNIEnv*, jclass, jlong handle) {
  DZSpeech* speech = (DZSpeech*)CFBridgingRelease(reinterpret_cast<void*>(handle));
  OnMain(^{
    [speech destroyWithEnv:SpeechEnv()];
  });
}

// The installed voices, four strings each: identifier, BCP 47 language, name, quality (1 default,
// 2 enhanced, 3 premium).
jobjectArray Speech_voices(JNIEnv* env, jclass) {
  NSArray<AVSpeechSynthesisVoice*>* voices = [AVSpeechSynthesisVoice speechVoices];
  jclass stringClass = env->FindClass("java/lang/String");
  jobjectArray out = env->NewObjectArray(static_cast<jsize>(voices.count * 4), stringClass, nullptr);
  jsize i = 0;
  for (AVSpeechSynthesisVoice* v in voices) {
    NSString* fields[4] = {v.identifier, v.language, v.name, [NSString stringWithFormat:@"%ld", (long)v.quality]};
    for (NSString* f : fields) {
      jstring s = ToJava(env, f);
      env->SetObjectArrayElement(out, i++, s);
      if (s != nullptr) env->DeleteLocalRef(s);
    }
  }
  return out;
}

// The identifier of the voice the Mac uses for its own language (System Settings' spoken content).
jstring Speech_defaultVoice(JNIEnv* env, jclass) {
  AVSpeechSynthesisVoice* v = [AVSpeechSynthesisVoice voiceWithLanguage:[AVSpeechSynthesisVoice currentLanguageCode]];
  return ToJava(env, v.identifier);
}

}  // namespace

extern "C" __attribute__((visibility("default"))) void DzRegisterSpeechNatives(JNIEnv* env, DzCheckJavaFn checkJava) {
  gSpeechCheckJava = checkJava;
  env->GetJavaVM(&gSpeechVm);
  jclass cls = env->FindClass("android/speech/tts/MacSpeech");
  if (cls == nullptr) return;  // NoClassDefFoundError pending: MacSpeech.ensureLoaded throws it
  gOnEvent = env->GetMethodID(cls, "onEvent", "(ILjava/lang/String;I)V");
  if (gOnEvent == nullptr) return;  // NoSuchMethodError pending
  static const JNINativeMethod methods[] = {
      {"nativeCreate", "(Landroid/speech/tts/MacSpeech;)J", reinterpret_cast<void*>(Speech_create)},
      {"nativeSpeak", "(JLjava/lang/String;Ljava/lang/String;FFFLjava/lang/String;Z)V",
       reinterpret_cast<void*>(Speech_speak)},
      {"nativeSilence", "(JJLjava/lang/String;Z)V", reinterpret_cast<void*>(Speech_silence)},
      {"nativeStop", "(J)V", reinterpret_cast<void*>(Speech_stop)},
      {"nativeIsSpeaking", "(J)Z", reinterpret_cast<void*>(Speech_isSpeaking)},
      {"nativeDestroy", "(J)V", reinterpret_cast<void*>(Speech_destroy)},
      {"nativeVoices", "()[Ljava/lang/String;", reinterpret_cast<void*>(Speech_voices)},
      {"nativeDefaultVoice", "()Ljava/lang/String;", reinterpret_cast<void*>(Speech_defaultVoice)},
  };
  // On failure RegisterNatives leaves its exception pending for MacSpeech.ensureLoaded to throw.
  env->RegisterNatives(cls, methods, sizeof(methods) / sizeof(methods[0]));
}
