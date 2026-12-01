// android.webkit on WKWebView: the natives of WebView and CookieManager.
//
// A WebView's native peer is an DZWebView (a WKWebView). denizen_art.mm places it in the window
// as a native overlay (behind the drawn tiles, at the View's frame); this file creates it,
// drives it, and calls the Java WebView back from WebKit's delegate methods. WebKit is only
// touched on the main thread, where WebViews live and WebKit calls back; CookieManager may be
// called from any thread (as on Android), so its natives hand their WebKit work to the main
// thread. Each app has one website data store, derived from its package name.

#import <AppKit/AppKit.h>
#import <CommonCrypto/CommonDigest.h>
#import <WebKit/WebKit.h>
#include <jni.h>

#include <vector>

#include "denizen_launcher.h"

namespace {

JavaVM* gWebVm = nullptr;

// The calling thread's env. WebKit calls back on the main thread; WebView natives run there
// too, but CookieManager may be used from any thread, as on Android.
JNIEnv* CurrentEnv() {
  JNIEnv* env = nullptr;
  gWebVm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
  return env;
}
#define gWebEnv CurrentEnv()

// WebKit may only be touched on the main thread: runs work there, now when already on it.
// Never synchronously from another thread, which would deadlock if the main thread waits on it.
void RunOnMain(dispatch_block_t work) {
  if ([NSThread isMainThread]) {
    work();
  } else {
    dispatch_async(dispatch_get_main_queue(), work);
  }
}
DzCheckJavaFn gCheckJava = nullptr;  // denizen-art's handler, from DzRegisterWebKitNatives

void DzCheckJava(JNIEnv* env, const char* where) {
  if (gCheckJava != nullptr) gCheckJava(env, where);
}
jclass gWebViewClass = nullptr;
jmethodID gOnShouldOverride, gOnPageStarted, gOnPageFinished, gOnReceivedError, gOnProgress, gOnTitle,
    gOnConsole, gOnEvaluateResult, gOnJsDialog, gOnDownload;
jobject gCookieManager = nullptr;  // global ref, once CookieManager.getInstance ran
jmethodID gOnCookiesChanged = nullptr;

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

// One persistent WKWebsiteDataStore per app: cookies, local storage and caches stay apart from
// Safari's and from other apps'. The identifier is a name-based UUID (version 5 layout) of the
// package name, so the same app finds its data again on every launch.
WKWebsiteDataStore* StoreFor(NSString* package) {
  static NSMutableDictionary<NSString*, WKWebsiteDataStore*>* stores = [NSMutableDictionary dictionary];
  WKWebsiteDataStore* store = stores[package];
  if (store != nil) return store;
  NSData* name = [[@"Denizen:" stringByAppendingString:package] dataUsingEncoding:NSUTF8StringEncoding];
  unsigned char digest[CC_SHA1_DIGEST_LENGTH];
  CC_SHA1(name.bytes, static_cast<CC_LONG>(name.length), digest);
  digest[6] = static_cast<unsigned char>((digest[6] & 0x0f) | 0x50);
  digest[8] = static_cast<unsigned char>((digest[8] & 0x3f) | 0x80);
  NSUUID* uuid = [[NSUUID alloc] initWithUUIDBytes:digest];
  store = [WKWebsiteDataStore dataStoreForIdentifier:uuid];
  stores[package] = store;
  return store;
}

// NSURLError codes to WebViewClient.ERROR_*.
int AndroidError(NSError* error) {
  if (![error.domain isEqualToString:NSURLErrorDomain]) return -1;
  switch (error.code) {
    case NSURLErrorCannotFindHost:
    case NSURLErrorDNSLookupFailed: return -2;     // ERROR_HOST_LOOKUP
    case NSURLErrorUserAuthenticationRequired: return -4;  // ERROR_AUTHENTICATION
    case NSURLErrorCannotConnectToHost:
    case NSURLErrorNetworkConnectionLost:
    case NSURLErrorNotConnectedToInternet: return -6;  // ERROR_CONNECT
    case NSURLErrorTimedOut: return -8;            // ERROR_TIMEOUT
    case NSURLErrorHTTPTooManyRedirects: return -9;  // ERROR_REDIRECT_LOOP
    case NSURLErrorUnsupportedURL: return -10;     // ERROR_UNSUPPORTED_SCHEME
    case NSURLErrorSecureConnectionFailed:
    case NSURLErrorServerCertificateHasBadDate:
    case NSURLErrorServerCertificateUntrusted:
    case NSURLErrorServerCertificateHasUnknownRoot:
    case NSURLErrorServerCertificateNotYetValid:
    case NSURLErrorClientCertificateRejected: return -11;  // ERROR_FAILED_SSL_HANDSHAKE
    case NSURLErrorBadURL: return -12;             // ERROR_BAD_URL
    case NSURLErrorFileDoesNotExist: return -14;   // ERROR_FILE_NOT_FOUND
    default: return -1;                            // ERROR_UNKNOWN
  }
}

// Dialog completions waiting for the app's WebChromeClient: token -> block(confirmed, text).
NSMutableDictionary<NSNumber*, void (^)(BOOL, NSString*)>* PendingDialogs() {
  static NSMutableDictionary* pending = [NSMutableDictionary dictionary];
  return pending;
}
long gNextDialogToken = 1;

// Wraps console.* so the page's messages reach WebChromeClient.onConsoleMessage.
NSString* const kConsoleScript =
    @"(function(){var h=window.webkit&&window.webkit.messageHandlers&&window.webkit.messageHandlers.denizenConsole;"
    @"if(!h)return;['debug','log','info','warn','error'].forEach(function(l){var o=console[l];"
    @"console[l]=function(){try{h.postMessage({l:l,m:Array.prototype.map.call(arguments,function(a){"
    @"try{return typeof a==='string'?a:JSON.stringify(a)}catch(e){return String(a)}}).join(' ')})}catch(e){}"
    @"return o.apply(console,arguments)}})})();";

}  // namespace

// The WKWebView a WebView shows: Escape (Back) goes on to the content view, so Back still
// reaches the Activity while the page has focus.
@interface DZWebView : WKWebView <WKNavigationDelegate, WKUIDelegate, WKScriptMessageHandler>
@property(nonatomic) jobject target;  // global ref to the Java WebView
// WebSettings.setJavaScriptEnabled. A live WKWebView's configuration is a copy, so the switch
// is applied per navigation (decidePolicyForNavigationAction:preferences:) and takes effect
// from the next page load, as on Android.
@property(nonatomic) BOOL javaScriptEnabled;
// Set by loadUrl and loadData: the next main-frame navigation is the app's own, which Android
// does not offer to shouldOverrideUrlLoading.
@property(nonatomic) BOOL appInitiatedLoad;
@end

@implementation DZWebView
// A click into an inactive window reaches the page at once, as it reaches drawn views (DZView
// accepts first mouse too): on Android a touch never needs a focusing click first.
- (BOOL)acceptsFirstMouse:(NSEvent*)event {
  return YES;
}
- (void)keyDown:(NSEvent*)event {
  if (event.keyCode == 0x35 && self.superview != nil) {
    [self.superview keyDown:event];
    return;
  }
  [super keyDown:event];
}

- (void)observeValueForKeyPath:(NSString*)keyPath
                      ofObject:(id)object
                        change:(NSDictionary*)change
                       context:(void*)context {
  if (self.target == nullptr) return;
  if ([keyPath isEqualToString:@"title"]) {
    jstring title = ToJava(gWebEnv, self.title ?: @"");
    gWebEnv->CallVoidMethod(self.target, gOnTitle, title);
    gWebEnv->DeleteLocalRef(title);
  } else if ([keyPath isEqualToString:@"estimatedProgress"]) {
    gWebEnv->CallVoidMethod(self.target, gOnProgress, static_cast<jint>(lround(self.estimatedProgress * 100)));
  }
  DzCheckJava(gWebEnv, "WebView progress or title");
}

// ---- navigation

- (void)webView:(WKWebView*)webView
    decidePolicyForNavigationAction:(WKNavigationAction*)action
                        preferences:(WKWebpagePreferences*)preferences
                    decisionHandler:(void (^)(WKNavigationActionPolicy, WKWebpagePreferences*))decisionHandler {
  preferences.allowsContentJavaScript = self.javaScriptEnabled;
  BOOL mainFrame = action.targetFrame == nil || action.targetFrame.isMainFrame;
  BOOL appOwn = action.navigationType == WKNavigationTypeBackForward ||
                action.navigationType == WKNavigationTypeReload || (mainFrame && self.appInitiatedLoad);
  if (mainFrame) self.appInitiatedLoad = NO;
  if (appOwn || self.target == nullptr) {
    decisionHandler(WKNavigationActionPolicyAllow, preferences);
    return;
  }
  jstring url = ToJava(gWebEnv, action.request.URL.absoluteString ?: @"");
  jstring method = ToJava(gWebEnv, action.request.HTTPMethod ?: @"GET");
  jboolean override = gWebEnv->CallBooleanMethod(
      self.target, gOnShouldOverride, url, static_cast<jboolean>(mainFrame),
      static_cast<jboolean>(action.navigationType == WKNavigationTypeLinkActivated), JNI_FALSE, method);
  gWebEnv->DeleteLocalRef(url);
  gWebEnv->DeleteLocalRef(method);
  DzCheckJava(gWebEnv, "WebViewClient.shouldOverrideUrlLoading");
  decisionHandler(override ? WKNavigationActionPolicyCancel : WKNavigationActionPolicyAllow, preferences);
}

// A response WebKit cannot show (a file to save) is a download, handed to the DownloadListener.
- (void)webView:(WKWebView*)webView
    decidePolicyForNavigationResponse:(WKNavigationResponse*)response
                      decisionHandler:(void (^)(WKNavigationResponsePolicy))decisionHandler {
  if (response.canShowMIMEType) {
    decisionHandler(WKNavigationResponsePolicyAllow);
    return;
  }
  decisionHandler(WKNavigationResponsePolicyCancel);
  jstring url = ToJava(gWebEnv, response.response.URL.absoluteString ?: @"");
  jstring mime = ToJava(gWebEnv, response.response.MIMEType ?: @"application/octet-stream");
  gWebEnv->CallVoidMethod(self.target, gOnDownload, url, mime, static_cast<jlong>(response.response.expectedContentLength));
  gWebEnv->DeleteLocalRef(url);
  gWebEnv->DeleteLocalRef(mime);
  DzCheckJava(gWebEnv, "DownloadListener.onDownloadStart");
}

- (void)webView:(WKWebView*)webView didStartProvisionalNavigation:(WKNavigation*)navigation {
  jstring url = ToJava(gWebEnv, webView.URL.absoluteString ?: @"");
  gWebEnv->CallVoidMethod(self.target, gOnPageStarted, url);
  gWebEnv->DeleteLocalRef(url);
  DzCheckJava(gWebEnv, "WebViewClient.onPageStarted");
}

- (void)webView:(WKWebView*)webView didFinishNavigation:(WKNavigation*)navigation {
  jstring url = ToJava(gWebEnv, webView.URL.absoluteString ?: @"");
  gWebEnv->CallVoidMethod(self.target, gOnPageFinished, url);
  gWebEnv->DeleteLocalRef(url);
  DzCheckJava(gWebEnv, "WebViewClient.onPageFinished");
}

- (void)reportError:(NSError*)error {
  // A navigation the app cancelled (shouldOverrideUrlLoading) is not an error on Android.
  if ([error.domain isEqualToString:NSURLErrorDomain] && error.code == NSURLErrorCancelled) return;
  NSString* failing = error.userInfo[NSURLErrorFailingURLErrorKey] ? [error.userInfo[NSURLErrorFailingURLErrorKey] absoluteString] : self.URL.absoluteString ?: @"";
  jstring url = ToJava(gWebEnv, failing);
  jstring description = ToJava(gWebEnv, error.localizedDescription ?: @"");
  gWebEnv->CallVoidMethod(self.target, gOnReceivedError, url, JNI_TRUE, static_cast<jint>(AndroidError(error)),
                          description);
  gWebEnv->DeleteLocalRef(url);
  gWebEnv->DeleteLocalRef(description);
  DzCheckJava(gWebEnv, "WebViewClient.onReceivedError");
}

- (void)webView:(WKWebView*)webView didFailProvisionalNavigation:(WKNavigation*)navigation withError:(NSError*)error {
  [self reportError:error];
}

- (void)webView:(WKWebView*)webView didFailNavigation:(WKNavigation*)navigation withError:(NSError*)error {
  [self reportError:error];
}

// ---- dialogs (and the JavaScript bridge, which comes as prompt("denizen-bridge:..."))

// Asks the Java WebView: nil means its WebChromeClient will answer through `done` later;
// a value is the answer now; NSNull means "show the default dialog".
- (id)askJava:(int)kind
       message:(NSString*)message
  defaultValue:(NSString*)defaultValue
         frame:(WKFrameInfo*)frame
          done:(void (^)(BOOL, NSString*))done {
  long token = gNextDialogToken++;
  PendingDialogs()[@(token)] = done;
  jstring url = ToJava(gWebEnv, frame.request.URL.absoluteString ?: @"");
  jstring msg = ToJava(gWebEnv, message ?: @"");
  jstring def = ToJava(gWebEnv, defaultValue);
  jstring answer = static_cast<jstring>(gWebEnv->CallObjectMethod(self.target, gOnJsDialog, static_cast<jint>(kind),
                                                                  url, msg, def, static_cast<jlong>(token)));
  gWebEnv->DeleteLocalRef(url);
  gWebEnv->DeleteLocalRef(msg);
  if (def != nullptr) gWebEnv->DeleteLocalRef(def);
  DzCheckJava(gWebEnv, "WebChromeClient dialog");
  // The app may have answered inside the call (JsResult.confirm before returning); then the
  // completion already ran and nothing more may be done with it.
  BOOL alreadyAnswered = PendingDialogs()[@(token)] == nil;
  [PendingDialogs() removeObjectForKey:@(token)];
  if (answer == nullptr) {
    // Handled by the app: answered already, or later through nativeJsDialogDone.
    if (!alreadyAnswered) PendingDialogs()[@(token)] = done;
    return nil;
  }
  NSString* text = ToNS(gWebEnv, answer);
  gWebEnv->DeleteLocalRef(answer);
  if (alreadyAnswered) return nil;
  // WebView.onJsDialog marks "show the default dialog" with a leading U+0000.
  return text.length > 0 && [text characterAtIndex:0] == 0 ? [NSNull null] : text;
}

- (NSModalResponse)defaultDialog:(NSString*)message input:(NSTextField*)input cancel:(BOOL)cancel {
  NSAlert* alert = [[NSAlert alloc] init];
  alert.messageText = self.URL.host ?: @"";
  alert.informativeText = message ?: @"";
  [alert addButtonWithTitle:@"OK"];
  if (cancel) [alert addButtonWithTitle:@"Cancel"];
  if (input != nil) alert.accessoryView = input;
  return [alert runModal];
}

- (void)webView:(WKWebView*)webView
    runJavaScriptAlertPanelWithMessage:(NSString*)message
                      initiatedByFrame:(WKFrameInfo*)frame
                     completionHandler:(void (^)(void))completionHandler {
  id answer = [self askJava:0 message:message defaultValue:nil frame:frame
                       done:^(BOOL confirmed, NSString* text) {
                         completionHandler();
                       }];
  if (answer == nil) return;
  if (answer == [NSNull null]) [self defaultDialog:message input:nil cancel:NO];
  completionHandler();
}

- (void)webView:(WKWebView*)webView
    runJavaScriptConfirmPanelWithMessage:(NSString*)message
                        initiatedByFrame:(WKFrameInfo*)frame
                       completionHandler:(void (^)(BOOL))completionHandler {
  id answer = [self askJava:1 message:message defaultValue:nil frame:frame
                       done:^(BOOL confirmed, NSString* text) {
                         completionHandler(confirmed);
                       }];
  if (answer == nil) return;
  completionHandler(answer == [NSNull null]
                        ? [self defaultDialog:message input:nil cancel:YES] == NSAlertFirstButtonReturn
                        : NO);
}

- (void)webView:(WKWebView*)webView
    runJavaScriptTextInputPanelWithPrompt:(NSString*)prompt
                              defaultText:(NSString*)defaultText
                         initiatedByFrame:(WKFrameInfo*)frame
                        completionHandler:(void (^)(NSString*))completionHandler {
  id answer = [self askJava:2 message:prompt defaultValue:defaultText frame:frame
                       done:^(BOOL confirmed, NSString* text) {
                         completionHandler(confirmed ? (text ?: @"") : nil);
                       }];
  if (answer == nil) return;
  if (answer != [NSNull null]) {
    completionHandler(answer);  // a bridge call's JSON result, or the app's own answer
    return;
  }
  NSTextField* input = [[NSTextField alloc] initWithFrame:NSMakeRect(0, 0, 260, 24)];
  input.stringValue = defaultText ?: @"";
  BOOL ok = [self defaultDialog:prompt input:input cancel:YES] == NSAlertFirstButtonReturn;
  completionHandler(ok ? input.stringValue : nil);
}

// ---- console

- (void)userContentController:(WKUserContentController*)controller didReceiveScriptMessage:(WKScriptMessage*)message {
  if (![message.body isKindOfClass:[NSDictionary class]]) return;
  NSDictionary* body = message.body;
  NSString* level = body[@"l"];
  int code = [level isEqualToString:@"debug"] ? 4 : [level isEqualToString:@"warn"] ? 2
             : [level isEqualToString:@"error"] ? 3 : 1;  // ConsoleMessage.MessageLevel ordinal
  jstring text = ToJava(gWebEnv, [body[@"m"] description] ?: @"");
  jstring source = ToJava(gWebEnv, message.frameInfo.request.URL.absoluteString ?: @"");
  gWebEnv->CallVoidMethod(self.target, gOnConsole, static_cast<jint>(code), text, source, static_cast<jint>(0));
  gWebEnv->DeleteLocalRef(text);
  gWebEnv->DeleteLocalRef(source);
  DzCheckJava(gWebEnv, "WebChromeClient.onConsoleMessage");
}
@end

// The CookieManager mirror: the store's contents after every change.
@interface DZCookieObserver : NSObject <WKHTTPCookieStoreObserver>
@end

@implementation DZCookieObserver
- (void)cookiesDidChangeInCookieStore:(WKHTTPCookieStore*)cookieStore {
  [cookieStore getAllCookies:^(NSArray<NSHTTPCookie*>* cookies) {
    if (gCookieManager == nullptr) return;
    jobjectArray flat = gWebEnv->NewObjectArray(static_cast<jsize>(cookies.count * 6),
                                                gWebEnv->FindClass("java/lang/String"), nullptr);
    jsize i = 0;
    for (NSHTTPCookie* c : cookies) {
      NSString* expires = c.expiresDate ? [NSString stringWithFormat:@"%lld", static_cast<long long>(
                                                                                  c.expiresDate.timeIntervalSince1970 * 1000)]
                                        : @"-1";
      for (NSString* s : @[ c.domain ?: @"", c.path ?: @"/", c.name ?: @"", c.value ?: @"", c.secure ? @"1" : @"0", expires ]) {
        jstring js = ToJava(gWebEnv, s);
        gWebEnv->SetObjectArrayElement(flat, i++, js);
        gWebEnv->DeleteLocalRef(js);
      }
    }
    gWebEnv->CallVoidMethod(gCookieManager, gOnCookiesChanged, flat);
    gWebEnv->DeleteLocalRef(flat);
    DzCheckJava(gWebEnv, "CookieManager update");
  }];
}
@end

// WebViewClient.shouldInterceptRequest. WKWebView never lets an app answer http(s) requests,
// so a host the app serves itself (Capacitor's https://localhost, WebViewAssetLoader's
// appassets.androidplatform.net) is loaded under x-denizen-http(s):// instead, and every
// request to it comes here: the app's answer if it gives one, else the real network.
jmethodID gOnIntercept = nullptr;

@interface DZInterceptHandler : NSObject <WKURLSchemeHandler>
@property(nonatomic, weak) DZWebView* view;
@property(nonatomic, strong) NSMutableSet<id<WKURLSchemeTask>>* stopped;
@end

@implementation DZInterceptHandler
- (instancetype)init {
  if ((self = [super init])) _stopped = [NSMutableSet set];
  return self;
}

static NSURL* RealURL(NSURL* u) {
  NSString* s = u.absoluteString;
  if ([s hasPrefix:@"x-denizen-"]) s = [s substringFromIndex:10];
  return [NSURL URLWithString:s];
}

- (void)webView:(WKWebView*)webView startURLSchemeTask:(id<WKURLSchemeTask>)task {
  NSURLRequest* req = task.request;
  NSURL* real = RealURL(req.URL);
  DZWebView* view = self.view;
  if (view != nil && view.target != nullptr && gOnIntercept != nullptr) {
    JNIEnv* env = gWebEnv;
    NSDictionary<NSString*, NSString*>* fields = req.allHTTPHeaderFields ?: @{};
    jobjectArray headers = env->NewObjectArray(static_cast<jsize>(fields.count * 2),
                                               env->FindClass("java/lang/String"), nullptr);
    jsize i = 0;
    for (NSString* k in fields) {
      jstring jk = ToJava(env, k), jv = ToJava(env, fields[k]);
      env->SetObjectArrayElement(headers, i++, jk);
      env->SetObjectArrayElement(headers, i++, jv);
      env->DeleteLocalRef(jk);
      env->DeleteLocalRef(jv);
    }
    jstring jurl = ToJava(env, real.absoluteString);
    jstring jmethod = ToJava(env, req.HTTPMethod ?: @"GET");
    BOOL main = [req.URL isEqual:req.mainDocumentURL];
    // Result: {String status, String reason, String mime, String encoding, String[] headers, byte[] body}.
    jobjectArray result = static_cast<jobjectArray>(env->CallObjectMethod(
        view.target, gOnIntercept, jurl, jmethod, headers, static_cast<jboolean>(main)));
    DzCheckJava(env, "WebView.onIntercept");
    env->DeleteLocalRef(jurl);
    env->DeleteLocalRef(jmethod);
    env->DeleteLocalRef(headers);
    if (result != nullptr) {
      auto str = [&](int idx) {
        jstring s = static_cast<jstring>(env->GetObjectArrayElement(result, idx));
        NSString* out = ToNS(env, s);
        if (s != nullptr) env->DeleteLocalRef(s);
        return out;
      };
      NSInteger status = [str(0) integerValue] ?: 200;
      NSString* mime = str(2) ?: @"application/octet-stream";
      NSString* encoding = str(3);
      NSMutableDictionary* outHeaders = [NSMutableDictionary dictionary];
      jobjectArray jh = static_cast<jobjectArray>(env->GetObjectArrayElement(result, 4));
      if (jh != nullptr) {
        for (jsize k = 0; k + 1 < env->GetArrayLength(jh); k += 2) {
          jstring hk = static_cast<jstring>(env->GetObjectArrayElement(jh, k));
          jstring hv = static_cast<jstring>(env->GetObjectArrayElement(jh, k + 1));
          NSString* key = ToNS(env, hk);
          NSString* value = ToNS(env, hv);
          if (key != nil && value != nil) outHeaders[key] = value;
          if (hk) env->DeleteLocalRef(hk);
          if (hv) env->DeleteLocalRef(hv);
        }
        env->DeleteLocalRef(jh);
      }
      outHeaders[@"Content-Type"] = encoding.length > 0
          ? [NSString stringWithFormat:@"%@; charset=%@", mime, encoding] : mime;
      jbyteArray jbody = static_cast<jbyteArray>(env->GetObjectArrayElement(result, 5));
      NSData* body = [NSData data];
      if (jbody != nullptr) {
        jsize n = env->GetArrayLength(jbody);
        NSMutableData* d = [NSMutableData dataWithLength:static_cast<NSUInteger>(n)];
        env->GetByteArrayRegion(jbody, 0, n, static_cast<jbyte*>(d.mutableBytes));
        body = d;
        env->DeleteLocalRef(jbody);
      }
      env->DeleteLocalRef(result);
      NSHTTPURLResponse* response = [[NSHTTPURLResponse alloc] initWithURL:req.URL
                                                                statusCode:status
                                                               HTTPVersion:@"HTTP/1.1"
                                                              headerFields:outHeaders];
      [task didReceiveResponse:response];
      [task didReceiveData:body];
      [task didFinish];
      return;
    }
  }
  // The app declined: the real resource, from the network.
  NSMutableURLRequest* forward = [req mutableCopy];
  forward.URL = real;
  forward.mainDocumentURL = RealURL(req.mainDocumentURL ?: req.URL);
  __weak DZInterceptHandler* weakSelf = self;
  [[[NSURLSession sharedSession] dataTaskWithRequest:forward
                                   completionHandler:^(NSData* data, NSURLResponse* resp, NSError* error) {
    dispatch_async(dispatch_get_main_queue(), ^{
      DZInterceptHandler* me = weakSelf;
      if (me == nil || [me.stopped containsObject:task]) {
        [me.stopped removeObject:task];
        return;
      }
      if (error != nil) {
        [task didFailWithError:error];
        return;
      }
      NSHTTPURLResponse* http = [resp isKindOfClass:[NSHTTPURLResponse class]] ? (NSHTTPURLResponse*)resp : nil;
      NSHTTPURLResponse* response = [[NSHTTPURLResponse alloc]
           initWithURL:req.URL
            statusCode:http ? http.statusCode : 200
           HTTPVersion:@"HTTP/1.1"
          headerFields:http ? http.allHeaderFields : @{@"Content-Type" : resp.MIMEType ?: @"application/octet-stream"}];
      [task didReceiveResponse:response];
      if (data != nil) [task didReceiveData:data];
      [task didFinish];
    });
  }] resume];
}

- (void)webView:(WKWebView*)webView stopURLSchemeTask:(id<WKURLSchemeTask>)task {
  [self.stopped addObject:task];
}
@end

namespace {

DZWebView* View(jlong v) { return (__bridge DZWebView*)reinterpret_cast<void*>(v); }

NSString* gPackage = @"";
DZCookieObserver* gCookieObserver = nil;

jlong WebView_create(JNIEnv* env, jclass, jobject self, jstring package, jboolean inspectable) {
  gPackage = ToNS(env, package) ?: @"";
  WKWebViewConfiguration* config = [[WKWebViewConfiguration alloc] init];
  config.websiteDataStore = StoreFor(gPackage);
  config.defaultWebpagePreferences.allowsContentJavaScript = NO;  // Android's default: off until setJavaScriptEnabled
  DZInterceptHandler* intercept = [[DZInterceptHandler alloc] init];
  [config setURLSchemeHandler:intercept forURLScheme:@"x-denizen-https"];
  [config setURLSchemeHandler:intercept forURLScheme:@"x-denizen-http"];
  [config.userContentController addUserScript:[[WKUserScript alloc] initWithSource:kConsoleScript
                                                                     injectionTime:WKUserScriptInjectionTimeAtDocumentStart
                                                                  forMainFrameOnly:NO]];
  DZWebView* view = [[DZWebView alloc] initWithFrame:NSZeroRect configuration:config];
  intercept.view = view;
  // Headless test runs keep the window off screen, where WebKit treats the page as hidden and
  // stops painting it; there (only there) occlusion detection is switched off so snapshots
  // show the page. The switch is WebKit SPI, used only if present.
  const char* headless = getenv("DENIZEN_HEADLESS");
  SEL occlusion = NSSelectorFromString(@"_setWindowOcclusionDetectionEnabled:");
  if (headless != nullptr && strcmp(headless, "1") == 0 && [view respondsToSelector:occlusion]) {
    NSMethodSignature* sig = [view methodSignatureForSelector:occlusion];
    NSInvocation* call = [NSInvocation invocationWithMethodSignature:sig];
    BOOL no = NO;
    call.selector = occlusion;
    [call setArgument:&no atIndex:2];
    [call invokeWithTarget:view];
  }
  [config.userContentController addScriptMessageHandler:view name:@"denizenConsole"];
  view.target = env->NewGlobalRef(self);
  view.navigationDelegate = view;
  view.UIDelegate = view;
  if (@available(macOS 13.3, *)) view.inspectable = inspectable;
  [view addObserver:view forKeyPath:@"title" options:0 context:nullptr];
  [view addObserver:view forKeyPath:@"estimatedProgress" options:0 context:nullptr];
  return reinterpret_cast<jlong>(CFBridgingRetain(view));
}

void WebView_destroy(JNIEnv* env, jclass, jlong v) {
  DZWebView* view = View(v);
  [view stopLoading];
  [view removeObserver:view forKeyPath:@"title"];
  [view removeObserver:view forKeyPath:@"estimatedProgress"];
  [view.configuration.userContentController removeScriptMessageHandlerForName:@"denizenConsole"];
  view.navigationDelegate = nil;
  view.UIDelegate = nil;
  [view removeFromSuperview];
  env->DeleteGlobalRef(view.target);
  view.target = nullptr;
  CFRelease(reinterpret_cast<CFTypeRef>(v));
}

void WebView_loadUrl(JNIEnv* env, jclass, jlong v, jstring url, jobjectArray headers, jbyteArray postData) {
  NSURL* u = [NSURL URLWithString:ToNS(env, url)];
  if (u == nil) return;
  NSMutableURLRequest* request = [NSMutableURLRequest requestWithURL:u];
  for (jsize i = 0; i + 1 < env->GetArrayLength(headers); i += 2) {
    jstring k = static_cast<jstring>(env->GetObjectArrayElement(headers, i));
    jstring val = static_cast<jstring>(env->GetObjectArrayElement(headers, i + 1));
    [request setValue:ToNS(env, val) forHTTPHeaderField:ToNS(env, k)];
    env->DeleteLocalRef(k);
    env->DeleteLocalRef(val);
  }
  if (postData != nullptr) {
    jsize n = env->GetArrayLength(postData);
    NSMutableData* body = [NSMutableData dataWithLength:static_cast<NSUInteger>(n)];
    env->GetByteArrayRegion(postData, 0, n, static_cast<jbyte*>(body.mutableBytes));
    request.HTTPMethod = @"POST";
    request.HTTPBody = body;
  }
  View(v).appInitiatedLoad = YES;
  [View(v) loadRequest:request];
}

// A file: URL (an app's own files, or its assets extracted for file:///android_asset/):
// WKWebView reads local files only through loadFileURL, and only under readRoot.
void WebView_loadFileUrl(JNIEnv* env, jclass, jlong v, jstring url, jstring readRoot) {
  NSURL* u = [NSURL URLWithString:ToNS(env, url)];
  if (u == nil || !u.isFileURL) return;
  NSString* root = ToNS(env, readRoot);
  NSURL* access = root.length > 0 ? [NSURL fileURLWithPath:root isDirectory:YES]
                                  : u.URLByDeletingLastPathComponent;
  View(v).appInitiatedLoad = YES;
  [View(v) loadFileURL:u allowingReadAccessToURL:access];
}

void WebView_loadData(JNIEnv* env, jclass, jlong v, jstring data, jstring mime, jboolean base64, jstring baseUrl) {
  NSString* text = ToNS(env, data) ?: @"";
  NSURL* base = baseUrl != nullptr ? [NSURL URLWithString:ToNS(env, baseUrl)] : nil;
  NSData* bytes = base64 ? [[NSData alloc] initWithBase64EncodedString:text options:NSDataBase64DecodingIgnoreUnknownCharacters]
                         : [text dataUsingEncoding:NSUTF8StringEncoding];
  View(v).appInitiatedLoad = YES;
  [View(v) loadData:bytes ?: [NSData data]
              MIMEType:ToNS(env, mime) ?: @"text/html"
 characterEncodingName:@"UTF-8"
               baseURL:base ?: [NSURL URLWithString:@"about:blank"]];
}

void WebView_navigate(JNIEnv*, jclass, jlong v, jint what) {
  DZWebView* view = View(v);
  switch (what) {
    case 0: [view goBack]; break;
    case 1: [view goForward]; break;
    case 2: [view reload]; break;
    default: [view stopLoading]; break;
  }
}

jboolean WebView_canGo(JNIEnv*, jclass, jlong v, jint steps) {
  WKBackForwardList* list = View(v).backForwardList;
  return [list itemAtIndex:steps] != nil ? JNI_TRUE : JNI_FALSE;
}

void WebView_goBy(JNIEnv*, jclass, jlong v, jint steps) {
  WKBackForwardListItem* item = [View(v).backForwardList itemAtIndex:steps];
  if (item != nil) [View(v) goToBackForwardListItem:item];
}

jstring WebView_getString(JNIEnv* env, jclass, jlong v, jint which) {
  DZWebView* view = View(v);
  return ToJava(env, which == 0 ? view.URL.absoluteString : view.title);
}

jobjectArray WebView_backForwardList(JNIEnv* env, jclass, jlong v) {
  WKBackForwardList* list = View(v).backForwardList;
  NSMutableArray<WKBackForwardListItem*>* items = [NSMutableArray arrayWithArray:list.backList];
  NSUInteger current = items.count;
  if (list.currentItem != nil) [items addObject:list.currentItem];
  [items addObjectsFromArray:list.forwardList];
  jobjectArray out = env->NewObjectArray(static_cast<jsize>(1 + items.count * 2), env->FindClass("java/lang/String"), nullptr);
  jstring index = ToJava(env, [NSString stringWithFormat:@"%ld", list.currentItem ? static_cast<long>(current) : -1L]);
  env->SetObjectArrayElement(out, 0, index);
  jsize i = 1;
  for (WKBackForwardListItem* item : items) {
    jstring u = ToJava(env, item.URL.absoluteString ?: @"");
    jstring t = ToJava(env, item.title ?: @"");
    env->SetObjectArrayElement(out, i++, u);
    env->SetObjectArrayElement(out, i++, t);
    env->DeleteLocalRef(u);
    env->DeleteLocalRef(t);
  }
  return out;
}

void WebView_clearCache(JNIEnv*, jclass, jlong v, jboolean includeDiskFiles) {
  NSMutableSet* types = [NSMutableSet setWithObject:WKWebsiteDataTypeMemoryCache];
  if (includeDiskFiles) [types addObject:WKWebsiteDataTypeDiskCache];
  [View(v).configuration.websiteDataStore removeDataOfTypes:types
                                              modifiedSince:[NSDate distantPast]
                                          completionHandler:^{
                                          }];
}

// Android hands evaluateJavascript's callback the result as JSON text ("\"abc\"", "3", "null").
void WebView_evaluate(JNIEnv* env, jclass, jlong v, jstring script, jint callbackId) {
  DZWebView* view = View(v);
  [view evaluateJavaScript:ToNS(env, script) ?: @""
         completionHandler:^(id result, NSError* error) {
           if (callbackId == 0 || view.target == nullptr) return;
           NSString* json = @"null";
           if (error == nil && result != nil && result != [NSNull null]) {
             NSData* data = [NSJSONSerialization dataWithJSONObject:result options:NSJSONWritingFragmentsAllowed error:nil];
             if (data != nil) json = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding] ?: @"null";
           }
           jstring js = ToJava(gWebEnv, json);
           gWebEnv->CallVoidMethod(view.target, gOnEvaluateResult, callbackId, js);
           gWebEnv->DeleteLocalRef(js);
           DzCheckJava(gWebEnv, "evaluateJavascript callback");
         }];
}

void WebView_addUserScript(JNIEnv* env, jclass, jlong v, jstring source) {
  NSString* js = ToNS(env, source) ?: @"";
  DZWebView* view = View(v);
  [view.configuration.userContentController
      addUserScript:[[WKUserScript alloc] initWithSource:js
                                           injectionTime:WKUserScriptInjectionTimeAtDocumentStart
                                        forMainFrameOnly:NO]];
  [view evaluateJavaScript:js completionHandler:nil];  // the page already loaded gets it too
}

void WebView_jsDialogDone(JNIEnv* env, jclass, jlong token, jboolean confirmed, jstring text) {
  void (^done)(BOOL, NSString*) = PendingDialogs()[@(token)];
  if (done == nil) return;
  [PendingDialogs() removeObjectForKey:@(token)];
  done(confirmed, ToNS(env, text));
}

void WebView_setJavaScriptEnabled(JNIEnv*, jclass, jlong v, jboolean enabled) {
  View(v).javaScriptEnabled = enabled;
}

void WebView_setUserAgent(JNIEnv* env, jclass, jlong v, jstring ua) { View(v).customUserAgent = ToNS(env, ua); }

void WebView_setTextZoom(JNIEnv*, jclass, jlong v, jint percent) { View(v).pageZoom = percent / 100.0; }

void WebView_setDrawsBackground(JNIEnv*, jclass, jlong v, jboolean draws) {
  @try {
    [View(v) setValue:@(draws) forKey:@"drawsBackground"];
  } @catch (NSException*) {
    // a WebKit without the key keeps its own background
  }
}

// WKWebView's own user agent on macOS (it has no synchronous getter): WebKit's frozen string.
jstring WebView_defaultUserAgent(JNIEnv* env, jclass) {
  return ToJava(env, @"Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko)");
}

// ---- CookieManager

void Cookie_init(JNIEnv* env, jclass, jobject self, jstring package) {
  if (gCookieManager == nullptr) gCookieManager = env->NewGlobalRef(self);
  NSString* pkg = ToNS(env, package);
  RunOnMain(^{
    if (pkg.length > 0) gPackage = pkg;
    WKHTTPCookieStore* store = StoreFor(gPackage).httpCookieStore;
    if (gCookieObserver == nil) {
      gCookieObserver = [[DZCookieObserver alloc] init];
      [store addObserver:gCookieObserver];
    }
    [gCookieObserver cookiesDidChangeInCookieStore:store];  // the mirror starts with what is stored
  });
}

void Cookie_set(JNIEnv* env, jclass, jstring url, jstring header) {
  NSURL* u = [NSURL URLWithString:ToNS(env, url)];
  if (u == nil) return;
  NSArray<NSHTTPCookie*>* cookies = [NSHTTPCookie cookiesWithResponseHeaderFields:@{@"Set-Cookie" : ToNS(env, header) ?: @""}
                                                                           forURL:u];
  RunOnMain(^{
    WKHTTPCookieStore* store = StoreFor(gPackage).httpCookieStore;
    for (NSHTTPCookie* c : cookies) [store setCookie:c completionHandler:nil];
  });
}

void Cookie_remove(JNIEnv*, jclass, jboolean sessionOnly) {
  RunOnMain(^{
    WKHTTPCookieStore* store = StoreFor(gPackage).httpCookieStore;
    [store getAllCookies:^(NSArray<NSHTTPCookie*>* cookies) {
      for (NSHTTPCookie* c : cookies) {
        if (!sessionOnly || c.sessionOnly) [store deleteCookie:c completionHandler:nil];
      }
    }];
  });
}

// WebStorage.deleteAllData: the app's local and session storage, IndexedDB, Web SQL and
// application caches; cookies and the HTTP cache stay, as on Android.
void WebStorage_deleteAll(JNIEnv* env, jclass, jstring package) {
  NSString* pkg = ToNS(env, package) ?: @"";
  RunOnMain(^{
    NSSet* types = [NSSet setWithObjects:WKWebsiteDataTypeLocalStorage, WKWebsiteDataTypeSessionStorage,
                                         WKWebsiteDataTypeIndexedDBDatabases, WKWebsiteDataTypeWebSQLDatabases,
                                         WKWebsiteDataTypeOfflineWebApplicationCache, nil];
    [StoreFor(pkg.length > 0 ? pkg : gPackage) removeDataOfTypes:types
                                                   modifiedSince:[NSDate distantPast]
                                               completionHandler:^{
                                               }];
  });
}

}  // namespace

#define NM(name, sig, fn) {const_cast<char*>(name), const_cast<char*>(sig), reinterpret_cast<void*>(fn)}

extern "C" __attribute__((visibility("default"))) void DzRegisterWebKitNatives(JNIEnv* env, DzCheckJavaFn checkJava) {
  gCheckJava = checkJava;
  env->GetJavaVM(&gWebVm);
  jclass webView = env->FindClass("android/webkit/WebView");
  jclass cookies = env->FindClass("android/webkit/CookieManager");
  if (webView == nullptr || cookies == nullptr) {
    env->ExceptionClear();  // a framework without android.webkit: nothing to register
    return;
  }
  gWebViewClass = static_cast<jclass>(env->NewGlobalRef(webView));
  gOnShouldOverride = env->GetMethodID(webView, "onShouldOverride", "(Ljava/lang/String;ZZZLjava/lang/String;)Z");
  gOnPageStarted = env->GetMethodID(webView, "onPageStarted", "(Ljava/lang/String;)V");
  gOnPageFinished = env->GetMethodID(webView, "onPageFinished", "(Ljava/lang/String;)V");
  gOnReceivedError = env->GetMethodID(webView, "onReceivedError", "(Ljava/lang/String;ZILjava/lang/String;)V");
  gOnProgress = env->GetMethodID(webView, "onProgress", "(I)V");
  gOnTitle = env->GetMethodID(webView, "onTitle", "(Ljava/lang/String;)V");
  gOnConsole = env->GetMethodID(webView, "onConsole", "(ILjava/lang/String;Ljava/lang/String;I)V");
  gOnEvaluateResult = env->GetMethodID(webView, "onEvaluateResult", "(ILjava/lang/String;)V");
  gOnJsDialog = env->GetMethodID(webView, "onJsDialog",
                                 "(ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;J)Ljava/lang/String;");
  gOnDownload = env->GetMethodID(webView, "onDownload", "(Ljava/lang/String;Ljava/lang/String;J)V");
  gOnIntercept = env->GetMethodID(webView, "onIntercept",
                                  "(Ljava/lang/String;Ljava/lang/String;[Ljava/lang/String;Z)[Ljava/lang/Object;");
  gOnCookiesChanged = env->GetMethodID(cookies, "onCookiesChanged", "([Ljava/lang/String;)V");
  DzCheckJava(env, "looking up android.webkit callbacks");  // a missing one is a framework bug
  static const JNINativeMethod webViewMethods[] = {
      NM("nativeCreate", "(Landroid/webkit/WebView;Ljava/lang/String;Z)J", WebView_create),
      NM("nativeDestroy", "(J)V", WebView_destroy),
      NM("nativeLoadUrl", "(JLjava/lang/String;[Ljava/lang/String;[B)V", WebView_loadUrl),
      NM("nativeLoadData", "(JLjava/lang/String;Ljava/lang/String;ZLjava/lang/String;)V", WebView_loadData),
      NM("nativeLoadFileUrl", "(JLjava/lang/String;Ljava/lang/String;)V", WebView_loadFileUrl),
      NM("nativeNavigate", "(JI)V", WebView_navigate),
      NM("nativeCanGo", "(JI)Z", WebView_canGo),
      NM("nativeGoBy", "(JI)V", WebView_goBy),
      NM("nativeGetString", "(JI)Ljava/lang/String;", WebView_getString),
      NM("nativeBackForwardList", "(J)[Ljava/lang/String;", WebView_backForwardList),
      NM("nativeClearCache", "(JZ)V", WebView_clearCache),
      NM("nativeEvaluate", "(JLjava/lang/String;I)V", WebView_evaluate),
      NM("nativeAddUserScript", "(JLjava/lang/String;)V", WebView_addUserScript),
      NM("nativeJsDialogDone", "(JZLjava/lang/String;)V", WebView_jsDialogDone),
      NM("nativeSetJavaScriptEnabled", "(JZ)V", WebView_setJavaScriptEnabled),
      NM("nativeSetUserAgent", "(JLjava/lang/String;)V", WebView_setUserAgent),
      NM("nativeSetTextZoom", "(JI)V", WebView_setTextZoom),
      NM("nativeSetDrawsBackground", "(JZ)V", WebView_setDrawsBackground),
      NM("nativeDefaultUserAgent", "()Ljava/lang/String;", WebView_defaultUserAgent),
  };
  static const JNINativeMethod cookieMethods[] = {
      NM("nativeInit", "(Landroid/webkit/CookieManager;Ljava/lang/String;)V", Cookie_init),
      NM("nativeSetCookie", "(Ljava/lang/String;Ljava/lang/String;)V", Cookie_set),
      NM("nativeRemoveCookies", "(Z)V", Cookie_remove),
  };
  if (env->RegisterNatives(webView, webViewMethods, sizeof(webViewMethods) / sizeof(webViewMethods[0])) != JNI_OK ||
      env->RegisterNatives(cookies, cookieMethods, sizeof(cookieMethods) / sizeof(cookieMethods[0])) != JNI_OK) {
    DzCheckJava(env, "registering android.webkit natives");
  }
  jclass webStorage = env->FindClass("android/webkit/WebStorage");
  if (webStorage == nullptr) {
    env->ExceptionClear();  // an older framework without WebStorage
    return;
  }
  static const JNINativeMethod webStorageMethods[] = {
      NM("nativeDeleteAllData", "(Ljava/lang/String;)V", WebStorage_deleteAll),
  };
  if (env->RegisterNatives(webStorage, webStorageMethods, 1) != JNI_OK) {
    DzCheckJava(env, "registering android.webkit.WebStorage natives");
  }
}
