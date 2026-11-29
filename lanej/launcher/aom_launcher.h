// What the launcher's two native parts share: aom-art (aom_art.mm: the runtime, the window and
// the framework's natives) and libaom-webkit.dylib (aom_webview.mm: android.webkit on WKWebView,
// opened on first use so apps without a WebView never load WebKit).
#pragma once

#include <jni.h>

// aom-art's handler for a pending Java exception after a callback into Java: logs the trace and
// stops the app with an alert, as an uncaught exception on Android's main thread does.
using AomCheckJavaFn = void (*)(JNIEnv* env, const char* where);

// libaom-webkit.dylib's entry point: registers android.webkit.WebView's and CookieManager's
// natives. aom-art finds it with dlsym and passes its exception handler.
extern "C" void AomRegisterWebKitNatives(JNIEnv* env, AomCheckJavaFn checkJava);

// Registers android.database.sqlite's natives (aom_sqlite.mm, linked into aom-art).
void AomRegisterSqliteNatives(JNIEnv* env, AomCheckJavaFn checkJava);
