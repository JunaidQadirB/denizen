// What the launcher's two native parts share: denizen-art (denizen_art.mm: the runtime, the window and
// the framework's natives) and libdenizen-webkit.dylib (denizen_webview.mm: android.webkit on WKWebView,
// opened on first use so apps without a WebView never load WebKit).
#pragma once

#include <jni.h>

// denizen-art's handler for a pending Java exception after a callback into Java: logs the trace and
// stops the app with an alert, as an uncaught exception on Android's main thread does.
using DzCheckJavaFn = void (*)(JNIEnv* env, const char* where);

// libdenizen-webkit.dylib's entry point: registers android.webkit.WebView's and CookieManager's
// natives. denizen-art finds it with dlsym and passes its exception handler.
extern "C" void DzRegisterWebKitNatives(JNIEnv* env, DzCheckJavaFn checkJava);

// Registers android.database.sqlite's natives (denizen_sqlite.mm, linked into denizen-art).
void DzRegisterSqliteNatives(JNIEnv* env, DzCheckJavaFn checkJava);

// Registers android.media.AudioTrack's natives (denizen_audio.mm, linked into denizen-art), then
// the rest of android.media's (DzRegisterMediaNatives).
void DzRegisterAudioNatives(JNIEnv* env, DzCheckJavaFn checkJava);

// Registers MediaPlayer's, SoundPool's, AudioRecord's and MediaRecorder's natives (denizen_media.mm,
// linked into denizen-art; AudioToolbox only, no AVFoundation).
void DzRegisterMediaNatives(JNIEnv* env, DzCheckJavaFn checkJava);
