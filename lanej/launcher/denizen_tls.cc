// TLS for lane J's Java code: the natives of com.android.internal.net.tls (javax.net.ssl).
//
// libdenizen-tls.dylib is opened the first time an app makes a TLS connection or asks for the
// system's certificates (com.android.internal.net.tls.TlsLoader), so apps that never use TLS do
// not pay for it. It links OpenSSL 3 statically (Apache License 2.0) for the protocol, and checks
// certificates with macOS's own trust evaluation (Security.framework's SecTrust): the system
// roots plus whatever the Mac's keychains and trust settings add or distrust, as Safari does.
//
// An SSL here never touches a socket. It reads from and writes to two memory BIOs; the Java
// socket (DzSslSocket) moves bytes between those and the underlying java.net.Socket's streams,
// so a TLS socket can be layered over any socket (a proxy tunnel included), socket timeouts keep
// working, and nothing blocks while a lock is held. The Java side serialises every call on one
// SSL; calls on different SSLs may run on any threads at once.
//
// The peer's certificates are checked by the Java side's X509TrustManager, from inside the
// handshake (OpenSSL's certificate verify callback), so a rejected certificate ends the handshake
// with an alert to the server before any application data, as Conscrypt does on Android.

#include <CoreFoundation/CoreFoundation.h>
#include <Security/Security.h>
#include <jni.h>
#include <openssl/err.h>
#include <openssl/ssl.h>
#include <openssl/x509.h>

#include <cstring>
#include <list>
#include <mutex>
#include <string>
#include <utility>
#include <vector>

#include "denizen_launcher.h"

namespace {

constexpr int kStatusDone = 1;       // handshake finished
constexpr int kStatusWantRead = 0;   // needs bytes from the network (putInput) before it can go on
constexpr int kReadEof = -1;         // the peer's close_notify: end of stream
constexpr int kReadWantInput = -2;   // no plaintext buffered: needs bytes from the network
constexpr size_t kIoChunk = 16384;   // one TLS record's plaintext at most
constexpr size_t kSessionCacheMax = 128;

jclass gByteArrayClass = nullptr;
jclass gStringClass = nullptr;
jmethodID gVerifyPeer = nullptr;            // boolean DzSslSocket.verifyPeer(byte[][], String)
jmethodID gChooseClientCredentials = nullptr;  // Object[] DzSslSocket.chooseClientCredentials(String[], byte[][])
int gCtxIndex = -1;  // SSL_CTX ex_data: its Context
int gSslIndex = -1;  // SSL ex_data: its Connection

// Per SSLContext: the OpenSSL context and the client session cache, keyed by "host:port".
struct Context {
  SSL_CTX* ctx = nullptr;
  std::mutex lock;
  std::list<std::pair<std::string, SSL_SESSION*>> sessions;  // most recent first

  ~Context() {
    for (auto& entry : sessions) SSL_SESSION_free(entry.second);
  }

  // Takes ownership of session.
  void Put(const std::string& key, SSL_SESSION* session) {
    std::lock_guard<std::mutex> guard(lock);
    for (auto it = sessions.begin(); it != sessions.end(); ++it) {
      if (it->first == key) {
        SSL_SESSION_free(it->second);
        sessions.erase(it);
        break;
      }
    }
    sessions.emplace_front(key, session);
    if (sessions.size() > kSessionCacheMax) {
      SSL_SESSION_free(sessions.back().second);
      sessions.pop_back();
    }
  }

  // The cached session for key, removed from the cache (TLS 1.3 tickets are for one use; the
  // resumed connection receives new ones), or null. The caller owns it.
  SSL_SESSION* Take(const std::string& key) {
    std::lock_guard<std::mutex> guard(lock);
    for (auto it = sessions.begin(); it != sessions.end(); ++it) {
      if (it->first == key) {
        SSL_SESSION* session = it->second;
        sessions.erase(it);
        return session;
      }
    }
    return nullptr;
  }
};

// Per socket. env and callback are set for the length of each call that can call back into Java.
struct Connection {
  SSL* ssl = nullptr;
  BIO* in = nullptr;   // network bytes for OpenSSL to read (owned by ssl)
  BIO* out = nullptr;  // bytes OpenSSL wrote, for the network (owned by ssl)
  Context* context = nullptr;
  std::string sessionKey;
  JNIEnv* env = nullptr;
  jobject callback = nullptr;
};

Connection* Conn(jlong handle) { return reinterpret_cast<Connection*>(static_cast<intptr_t>(handle)); }

// OpenSSL's queued errors as one line, for an exception message; the queue is left empty.
std::string DrainErrors() {
  std::string text;
  unsigned long code;
  const char* file = nullptr;
  int line = 0;
  while ((code = ERR_get_error_all(&file, &line, nullptr, nullptr, nullptr)) != 0) {
    char buf[256];
    ERR_error_string_n(code, buf, sizeof(buf));
    if (!text.empty()) text += "; ";
    text += buf;
  }
  return text;
}

void Throw(JNIEnv* env, const char* cls, const std::string& message) {
  if (env->ExceptionCheck()) return;  // keep the first exception
  jclass c = env->FindClass(cls);
  if (c != nullptr) env->ThrowNew(c, message.c_str());
}

void ThrowSsl(JNIEnv* env, const char* cls, SSL* ssl, int result, const char* what) {
  int error = SSL_get_error(ssl, result);
  std::string reasons = DrainErrors();
  std::string message = what;
  if (error == SSL_ERROR_SYSCALL && reasons.empty()) {
    message += ": unexpected end of stream";
  } else if (!reasons.empty()) {
    message += ": " + reasons;
  } else {
    message += " (SSL error " + std::to_string(error) + ")";
  }
  Throw(env, cls, message);
}

jbyteArray ToJavaBytes(JNIEnv* env, const unsigned char* data, size_t length) {
  jbyteArray out = env->NewByteArray(static_cast<jsize>(length));
  if (out != nullptr) env->SetByteArrayRegion(out, 0, static_cast<jsize>(length), reinterpret_cast<const jbyte*>(data));
  return out;
}

jbyteArray DerOf(JNIEnv* env, X509* cert) {
  unsigned char* der = nullptr;
  int length = i2d_X509(cert, &der);
  if (length <= 0) return nullptr;
  jbyteArray out = ToJavaBytes(env, der, static_cast<size_t>(length));
  OPENSSL_free(der);
  return out;
}

jobjectArray DerArray(JNIEnv* env, const std::vector<X509*>& certs) {
  jobjectArray out = env->NewObjectArray(static_cast<jsize>(certs.size()), gByteArrayClass, nullptr);
  if (out == nullptr) return nullptr;
  for (size_t i = 0; i < certs.size(); i++) {
    jbyteArray der = DerOf(env, certs[i]);
    if (der == nullptr) return nullptr;
    env->SetObjectArrayElement(out, static_cast<jsize>(i), der);
    env->DeleteLocalRef(der);
  }
  return out;
}

std::vector<unsigned char> BytesOf(JNIEnv* env, jbyteArray array) {
  std::vector<unsigned char> out(static_cast<size_t>(env->GetArrayLength(array)));
  if (!out.empty()) env->GetByteArrayRegion(array, 0, static_cast<jsize>(out.size()), reinterpret_cast<jbyte*>(out.data()));
  return out;
}

std::string StringOf(JNIEnv* env, jstring s) {
  if (s == nullptr) return std::string();
  const char* chars = env->GetStringUTFChars(s, nullptr);
  std::string out = chars != nullptr ? chars : "";
  if (chars != nullptr) env->ReleaseStringUTFChars(s, chars);
  return out;
}

// The authType X509TrustManager.checkServerTrusted is given, as Conscrypt names it: the key
// exchange and signature of the cipher being negotiated, or "GENERIC" for TLS 1.3, where the
// cipher suite names neither.
const char* AuthType(SSL* ssl) {
  if (SSL_version(ssl) >= TLS1_3_VERSION) return "GENERIC";
  const SSL_CIPHER* cipher = SSL_get_pending_cipher(ssl);
  if (cipher == nullptr) return "GENERIC";
  int kx = SSL_CIPHER_get_kx_nid(cipher);
  int auth = SSL_CIPHER_get_auth_nid(cipher);
  if (kx == NID_kx_rsa) return "RSA";
  if (kx == NID_kx_ecdhe) return auth == NID_auth_ecdsa ? "ECDHE_ECDSA" : "ECDHE_RSA";
  if (kx == NID_kx_dhe) return "DHE_RSA";
  return "GENERIC";
}

// OpenSSL's whole certificate check, replaced: the peer's chain goes to the Java side's trust
// manager. Returns 1 to go on, 0 to end the handshake with a bad_certificate alert.
int VerifyPeer(X509_STORE_CTX* store, void*) {
  SSL* ssl = static_cast<SSL*>(X509_STORE_CTX_get_ex_data(store, SSL_get_ex_data_X509_STORE_CTX_idx()));
  Connection* c = ssl != nullptr ? static_cast<Connection*>(SSL_get_ex_data(ssl, gSslIndex)) : nullptr;
  if (c == nullptr || c->env == nullptr || c->callback == nullptr) {
    X509_STORE_CTX_set_error(store, X509_V_ERR_APPLICATION_VERIFICATION);
    return 0;  // a handshake step without its Java socket: nothing can vouch for the peer
  }
  JNIEnv* env = c->env;
  std::vector<X509*> chain;
  X509* leaf = X509_STORE_CTX_get0_cert(store);
  if (leaf != nullptr) chain.push_back(leaf);
  STACK_OF(X509)* sent = X509_STORE_CTX_get0_untrusted(store);
  for (int i = 0; sent != nullptr && i < sk_X509_num(sent); i++) {
    X509* cert = sk_X509_value(sent, i);
    if (cert != leaf) chain.push_back(cert);
  }
  jobjectArray der = DerArray(env, chain);
  jstring authType = env->NewStringUTF(AuthType(ssl));
  jboolean ok = JNI_FALSE;
  if (der != nullptr && authType != nullptr) ok = env->CallBooleanMethod(c->callback, gVerifyPeer, der, authType);
  if (env->ExceptionCheck()) {
    // verifyPeer catches everything it can; what is left (an OutOfMemoryError) ends the handshake
    // and is thrown from the handshake call.
    ok = JNI_FALSE;
  }
  if (der != nullptr) env->DeleteLocalRef(der);
  if (authType != nullptr) env->DeleteLocalRef(authType);
  if (!ok) X509_STORE_CTX_set_error(store, X509_V_ERR_CERT_REJECTED);  // the alert: bad_certificate
  return ok ? 1 : 0;
}

// The server asked for a client certificate: the Java side's key manager picks one (or none,
// and the client sends an empty Certificate message). Returns 1, or 0 to end the handshake.
int ClientCertificate(SSL* ssl, void*) {
  if (SSL_is_server(ssl)) return 1;
  Connection* c = static_cast<Connection*>(SSL_get_ex_data(ssl, gSslIndex));
  if (c == nullptr || c->env == nullptr || c->callback == nullptr) return 1;
  JNIEnv* env = c->env;
  STACK_OF(X509_NAME)* names = SSL_get_client_CA_list(ssl);
  jobjectArray issuerDer = env->NewObjectArray(names != nullptr ? sk_X509_NAME_num(names) : 0, gByteArrayClass, nullptr);
  if (issuerDer == nullptr) return 0;
  for (int i = 0; names != nullptr && i < sk_X509_NAME_num(names); i++) {
    unsigned char* der = nullptr;
    int length = i2d_X509_NAME(sk_X509_NAME_value(names, i), &der);
    if (length <= 0) continue;
    jbyteArray name = ToJavaBytes(env, der, static_cast<size_t>(length));
    OPENSSL_free(der);
    if (name == nullptr) return 0;
    env->SetObjectArrayElement(issuerDer, i, name);
    env->DeleteLocalRef(name);
  }
  jobjectArray keyTypes = env->NewObjectArray(2, gStringClass, nullptr);
  if (keyTypes == nullptr) return 0;
  jstring rsa = env->NewStringUTF("RSA");
  jstring ec = env->NewStringUTF("EC");
  env->SetObjectArrayElement(keyTypes, 0, rsa);
  env->SetObjectArrayElement(keyTypes, 1, ec);
  jobjectArray chosen = static_cast<jobjectArray>(env->CallObjectMethod(c->callback, gChooseClientCredentials, keyTypes, issuerDer));
  if (env->ExceptionCheck()) return 0;
  if (chosen == nullptr) return 1;  // no certificate: an empty Certificate message
  jobjectArray chainDer = static_cast<jobjectArray>(env->GetObjectArrayElement(chosen, 0));
  jbyteArray keyDer = static_cast<jbyteArray>(env->GetObjectArrayElement(chosen, 1));
  if (chainDer == nullptr || keyDer == nullptr || env->GetArrayLength(chainDer) == 0) return 1;
  std::vector<unsigned char> keyBytes = BytesOf(env, keyDer);
  const unsigned char* keyPtr = keyBytes.data();
  EVP_PKEY* key = d2i_AutoPrivateKey(nullptr, &keyPtr, static_cast<long>(keyBytes.size()));
  OPENSSL_cleanse(keyBytes.data(), keyBytes.size());
  if (key == nullptr) {
    DrainErrors();
    return 1;  // a key OpenSSL cannot use: no certificate, as if none matched
  }
  bool ok = true;
  jsize count = env->GetArrayLength(chainDer);
  for (jsize i = 0; i < count && ok; i++) {
    jbyteArray certDer = static_cast<jbyteArray>(env->GetObjectArrayElement(chainDer, i));
    std::vector<unsigned char> bytes = BytesOf(env, certDer);
    const unsigned char* p = bytes.data();
    X509* cert = d2i_X509(nullptr, &p, static_cast<long>(bytes.size()));
    if (cert == nullptr) {
      ok = false;
    } else if (i == 0) {
      ok = SSL_use_certificate(ssl, cert) == 1 && SSL_use_PrivateKey(ssl, key) == 1 && SSL_check_private_key(ssl) == 1;
      X509_free(cert);
    } else {
      ok = SSL_add1_chain_cert(ssl, cert) == 1;
      X509_free(cert);
    }
    env->DeleteLocalRef(certDer);
  }
  EVP_PKEY_free(key);
  if (!ok) {
    DrainErrors();
    SSL_certs_clear(ssl);  // a certificate and key that do not fit: send none
  }
  return 1;
}

int NewSession(SSL* ssl, SSL_SESSION* session) {
  Connection* c = static_cast<Connection*>(SSL_get_ex_data(ssl, gSslIndex));
  if (c == nullptr || c->sessionKey.empty() || !SSL_SESSION_is_resumable(session)) return 0;
  c->context->Put(c->sessionKey, session);
  return 1;  // the cache owns the reference now
}

void FreeContext(void*, void* ptr, CRYPTO_EX_DATA*, int, long, void*) { delete static_cast<Context*>(ptr); }

// ---- com.android.internal.net.tls.NativeTls

// A new client context. Its Context lives until the SSL_CTX's last reference (the Java context's
// or a socket's) is freed.
jlong NativeTls_ctxNew(JNIEnv* env, jclass) {
  SSL_CTX* ctx = SSL_CTX_new(TLS_client_method());
  if (ctx == nullptr) {
    Throw(env, "java/security/KeyManagementException", "cannot create a TLS context: " + DrainErrors());
    return 0;
  }
  Context* context = new Context();
  context->ctx = ctx;
  SSL_CTX_set_ex_data(ctx, gCtxIndex, context);
  SSL_CTX_set_options(ctx, SSL_OP_NO_RENEGOTIATION | SSL_OP_NO_COMPRESSION);
  SSL_CTX_set_mode(ctx, SSL_MODE_RELEASE_BUFFERS);
  SSL_CTX_set_verify(ctx, SSL_VERIFY_PEER, nullptr);
  SSL_CTX_set_cert_verify_callback(ctx, VerifyPeer, nullptr);
  SSL_CTX_set_cert_cb(ctx, ClientCertificate, nullptr);
  SSL_CTX_set_session_cache_mode(ctx, SSL_SESS_CACHE_CLIENT | SSL_SESS_CACHE_NO_INTERNAL_STORE);
  SSL_CTX_sess_set_new_cb(ctx, NewSession);
  return static_cast<jlong>(reinterpret_cast<intptr_t>(ctx));
}

void NativeTls_ctxFree(JNIEnv*, jclass, jlong handle) {
  SSL_CTX_free(reinterpret_cast<SSL_CTX*>(static_cast<intptr_t>(handle)));
}

// The cipher suites OpenSSL enables by default, as {standard (IANA) name, OpenSSL name, "1.3" or
// "1.2"} triples, flattened. Java's names are the IANA ones.
jobjectArray NativeTls_cipherSuites(JNIEnv* env, jclass, jlong handle) {
  SSL_CTX* ctx = reinterpret_cast<SSL_CTX*>(static_cast<intptr_t>(handle));
  STACK_OF(SSL_CIPHER)* ciphers = SSL_CTX_get_ciphers(ctx);
  std::vector<std::string> fields;
  for (int i = 0; ciphers != nullptr && i < sk_SSL_CIPHER_num(ciphers); i++) {
    const SSL_CIPHER* cipher = sk_SSL_CIPHER_value(ciphers, i);
    const char* standard = SSL_CIPHER_standard_name(cipher);
    if (standard == nullptr) continue;
    fields.emplace_back(standard);
    fields.emplace_back(SSL_CIPHER_get_name(cipher));
    fields.emplace_back(std::strcmp(SSL_CIPHER_get_version(cipher), "TLSv1.3") == 0 ? "1.3" : "1.2");
  }
  jobjectArray out = env->NewObjectArray(static_cast<jsize>(fields.size()), gStringClass, nullptr);
  for (size_t i = 0; out != nullptr && i < fields.size(); i++) {
    jstring s = env->NewStringUTF(fields[i].c_str());
    env->SetObjectArrayElement(out, static_cast<jsize>(i), s);
    env->DeleteLocalRef(s);
  }
  return out;
}

// A client connection. sni: the server name to send (null: none). sessionKey: "host:port" to
// resume and cache sessions under (null: no resumption). minVersion/maxVersion: TLS1_2_VERSION
// style. ciphers12/ciphers13: OpenSSL's lists ("" leaves that version without suites). alpn:
// the protocols in wire format, or null.
jlong NativeTls_sslNew(JNIEnv* env, jclass, jlong ctxHandle, jstring sni, jstring sessionKey, jint minVersion,
                       jint maxVersion, jstring ciphers12, jstring ciphers13, jbyteArray alpn, jboolean tickets) {
  SSL_CTX* ctx = reinterpret_cast<SSL_CTX*>(static_cast<intptr_t>(ctxHandle));
  ERR_clear_error();
  SSL* ssl = SSL_new(ctx);
  if (ssl == nullptr) {
    Throw(env, "javax/net/ssl/SSLException", "cannot create a TLS connection: " + DrainErrors());
    return 0;
  }
  auto* c = new Connection();
  c->ssl = ssl;
  c->context = static_cast<Context*>(SSL_CTX_get_ex_data(ctx, gCtxIndex));
  c->in = BIO_new(BIO_s_mem());
  c->out = BIO_new(BIO_s_mem());
  if (c->in == nullptr || c->out == nullptr) {
    BIO_free(c->in);
    BIO_free(c->out);
    SSL_free(ssl);
    delete c;
    Throw(env, "javax/net/ssl/SSLException", "cannot create TLS buffers");
    return 0;
  }
  BIO_set_mem_eof_return(c->in, -1);  // empty: "retry" (SSL_ERROR_WANT_READ), never end of stream
  SSL_set_bio(ssl, c->in, c->out);
  SSL_set_ex_data(ssl, gSslIndex, c);
  SSL_set_connect_state(ssl);

  std::string error;
  std::string host = StringOf(env, sni);
  std::string list12 = StringOf(env, ciphers12);
  std::string list13 = StringOf(env, ciphers13);
  if (!host.empty() && SSL_set_tlsext_host_name(ssl, host.c_str()) != 1) error = "bad server name " + host;
  if (error.empty() && (SSL_set_min_proto_version(ssl, minVersion) != 1 || SSL_set_max_proto_version(ssl, maxVersion) != 1)) {
    error = "unsupported protocol versions";
  }
  // An empty TLS 1.2 list would fail SSL_set_cipher_list; the caller then limits the versions to
  // 1.3, so the 1.2 list is not used.
  if (error.empty() && !list12.empty() && SSL_set_cipher_list(ssl, list12.c_str()) != 1) error = "no usable cipher suites in " + list12;
  if (error.empty() && SSL_set_ciphersuites(ssl, list13.c_str()) != 1) error = "no usable TLS 1.3 cipher suites in " + list13;
  if (error.empty() && alpn != nullptr) {
    std::vector<unsigned char> wire = BytesOf(env, alpn);
    if (!wire.empty() && SSL_set_alpn_protos(ssl, wire.data(), static_cast<unsigned int>(wire.size())) != 0) error = "bad ALPN protocol list";
  }
  if (error.empty() && !tickets) SSL_set_options(ssl, SSL_OP_NO_TICKET);
  if (!error.empty()) {
    std::string reasons = DrainErrors();
    SSL_free(ssl);
    delete c;
    Throw(env, "java/lang/IllegalArgumentException", reasons.empty() ? error : error + ": " + reasons);
    return 0;
  }
  if (sessionKey != nullptr) {
    c->sessionKey = StringOf(env, sessionKey);
    SSL_SESSION* cached = c->context != nullptr ? c->context->Take(c->sessionKey) : nullptr;
    if (cached != nullptr) {
      SSL_set_session(ssl, cached);  // takes its own reference
      SSL_SESSION_free(cached);
    }
  }
  return static_cast<jlong>(reinterpret_cast<intptr_t>(c));
}

void NativeTls_sslFree(JNIEnv*, jclass, jlong handle) {
  Connection* c = Conn(handle);
  if (c == nullptr) return;
  SSL_free(c->ssl);  // frees both BIOs
  delete c;
}

// One handshake step: kStatusDone, or kStatusWantRead when it needs network bytes. Bytes it
// wrote are in the output BIO (takeOutput) either way, and after a failure too (the alert).
jint NativeTls_handshake(JNIEnv* env, jclass, jlong handle, jobject callback) {
  Connection* c = Conn(handle);
  ERR_clear_error();
  c->env = env;
  c->callback = callback;
  int result = SSL_do_handshake(c->ssl);
  c->env = nullptr;
  c->callback = nullptr;
  if (result == 1) return kStatusDone;
  int error = SSL_get_error(c->ssl, result);
  if (error == SSL_ERROR_WANT_READ && !env->ExceptionCheck()) return kStatusWantRead;
  if (env->ExceptionCheck()) {
    DrainErrors();
    return -1;  // the callback's exception, thrown as it is
  }
  ThrowSsl(env, "javax/net/ssl/SSLHandshakeException", c->ssl, result, "TLS handshake failed");
  return -1;
}

void NativeTls_putInput(JNIEnv* env, jclass, jlong handle, jbyteArray buf, jint off, jint len) {
  Connection* c = Conn(handle);
  jbyte* bytes = env->GetByteArrayElements(buf, nullptr);
  if (bytes == nullptr) return;
  int written = BIO_write(c->in, bytes + off, len);
  env->ReleaseByteArrayElements(buf, bytes, JNI_ABORT);
  if (written != len) Throw(env, "javax/net/ssl/SSLException", "cannot buffer network input");
}

jint NativeTls_pendingOutput(JNIEnv*, jclass, jlong handle) {
  return static_cast<jint>(BIO_ctrl_pending(Conn(handle)->out));
}

jint NativeTls_takeOutput(JNIEnv* env, jclass, jlong handle, jbyteArray buf, jint off, jint len) {
  Connection* c = Conn(handle);
  if (BIO_ctrl_pending(c->out) == 0) return 0;
  jbyte* bytes = env->GetByteArrayElements(buf, nullptr);
  if (bytes == nullptr) return 0;
  int n = BIO_read(c->out, bytes + off, len);
  env->ReleaseByteArrayElements(buf, bytes, 0);
  return n > 0 ? n : 0;
}

// Plaintext: n > 0 bytes read, kReadEof at the peer's close_notify, kReadWantInput when it needs
// network bytes.
jint NativeTls_read(JNIEnv* env, jclass, jlong handle, jbyteArray buf, jint off, jint len, jobject callback) {
  Connection* c = Conn(handle);
  unsigned char chunk[kIoChunk];
  int want = len < static_cast<jint>(sizeof(chunk)) ? len : static_cast<int>(sizeof(chunk));
  ERR_clear_error();
  c->env = env;
  c->callback = callback;
  int n = SSL_read(c->ssl, chunk, want);
  c->env = nullptr;
  c->callback = nullptr;
  if (n > 0) {
    env->SetByteArrayRegion(buf, off, n, reinterpret_cast<jbyte*>(chunk));
    OPENSSL_cleanse(chunk, static_cast<size_t>(n));
    return n;
  }
  int error = SSL_get_error(c->ssl, n);
  if (error == SSL_ERROR_ZERO_RETURN) return kReadEof;
  if (error == SSL_ERROR_WANT_READ) return kReadWantInput;
  ThrowSsl(env, "javax/net/ssl/SSLException", c->ssl, n, "TLS read failed");
  return kReadEof;
}

// Encrypts up to one record of plaintext into the output BIO; returns the bytes consumed.
jint NativeTls_write(JNIEnv* env, jclass, jlong handle, jbyteArray buf, jint off, jint len) {
  Connection* c = Conn(handle);
  unsigned char chunk[kIoChunk];
  int n = len < static_cast<jint>(sizeof(chunk)) ? len : static_cast<int>(sizeof(chunk));
  env->GetByteArrayRegion(buf, off, n, reinterpret_cast<jbyte*>(chunk));
  ERR_clear_error();
  int written = SSL_write(c->ssl, chunk, n);
  OPENSSL_cleanse(chunk, static_cast<size_t>(n));
  if (written > 0) return written;
  ThrowSsl(env, "javax/net/ssl/SSLException", c->ssl, written, "TLS write failed");
  return 0;
}

jint NativeTls_plaintextPending(JNIEnv*, jclass, jlong handle) { return SSL_pending(Conn(handle)->ssl); }

// Queues a close_notify alert in the output BIO.
void NativeTls_shutdown(JNIEnv*, jclass, jlong handle) {
  Connection* c = Conn(handle);
  ERR_clear_error();
  if (SSL_is_init_finished(c->ssl)) SSL_shutdown(c->ssl);
  DrainErrors();
}

// The negotiated session: {protocol ("TLSv1.3"), cipher suite (IANA name), session id, creation
// time (s), reused ("1"/"0"), ALPN protocol or null}; the strings as a String[] and the id hex.
jobjectArray NativeTls_sessionInfo(JNIEnv* env, jclass, jlong handle) {
  Connection* c = Conn(handle);
  SSL_SESSION* session = SSL_get_session(c->ssl);
  const SSL_CIPHER* cipher = SSL_get_current_cipher(c->ssl);
  std::string fields[6];
  fields[0] = SSL_get_version(c->ssl);
  fields[1] = cipher != nullptr && SSL_CIPHER_standard_name(cipher) != nullptr ? SSL_CIPHER_standard_name(cipher) : "SSL_NULL_WITH_NULL_NULL";
  if (session != nullptr) {
    unsigned int idLength = 0;
    const unsigned char* id = SSL_SESSION_get_id(session, &idLength);
    static const char kHex[] = "0123456789abcdef";
    for (unsigned int i = 0; i < idLength; i++) {
      fields[2] += kHex[id[i] >> 4];
      fields[2] += kHex[id[i] & 15];
    }
    fields[3] = std::to_string(SSL_SESSION_get_time_ex(session));
  } else {
    fields[3] = "0";
  }
  fields[4] = SSL_session_reused(c->ssl) ? "1" : "0";
  const unsigned char* alpn = nullptr;
  unsigned int alpnLength = 0;
  SSL_get0_alpn_selected(c->ssl, &alpn, &alpnLength);
  jobjectArray out = env->NewObjectArray(6, gStringClass, nullptr);
  if (out == nullptr) return nullptr;
  for (int i = 0; i < 5; i++) {
    jstring s = env->NewStringUTF(fields[i].c_str());
    env->SetObjectArrayElement(out, i, s);
    env->DeleteLocalRef(s);
  }
  if (alpnLength > 0) {
    jstring s = env->NewStringUTF(std::string(reinterpret_cast<const char*>(alpn), alpnLength).c_str());
    env->SetObjectArrayElement(out, 5, s);
    env->DeleteLocalRef(s);
  }
  return out;
}

// The peer's certificate chain as it sent it, leaf first (DER), or null before a handshake.
jobjectArray NativeTls_peerCertificates(JNIEnv* env, jclass, jlong handle) {
  STACK_OF(X509)* chain = SSL_get_peer_cert_chain(Conn(handle)->ssl);
  if (chain == nullptr) return nullptr;
  std::vector<X509*> certs;
  for (int i = 0; i < sk_X509_num(chain); i++) certs.push_back(sk_X509_value(chain, i));
  return DerArray(env, certs);
}

// The certificate this side sent (a client certificate), leaf first, or null.
jobjectArray NativeTls_localCertificates(JNIEnv* env, jclass, jlong handle) {
  X509* leaf = SSL_get_certificate(Conn(handle)->ssl);
  if (leaf == nullptr) return nullptr;
  std::vector<X509*> certs{leaf};
  STACK_OF(X509)* extra = nullptr;
  if (SSL_get0_chain_certs(Conn(handle)->ssl, &extra) == 1) {
    for (int i = 0; extra != nullptr && i < sk_X509_num(extra); i++) certs.push_back(sk_X509_value(extra, i));
  }
  return DerArray(env, certs);
}

// ---- trust: macOS's evaluation

struct CfRelease {
  CFTypeRef ref;
  explicit CfRelease(CFTypeRef r) : ref(r) {}
  ~CfRelease() {
    if (ref != nullptr) CFRelease(ref);
  }
  CfRelease(const CfRelease&) = delete;
  CfRelease& operator=(const CfRelease&) = delete;
};

std::string CfString(CFStringRef s) {
  if (s == nullptr) return std::string();
  CFIndex length = CFStringGetMaximumSizeForEncoding(CFStringGetLength(s), kCFStringEncodingUTF8) + 1;
  std::vector<char> buf(static_cast<size_t>(length));
  if (!CFStringGetCString(s, buf.data(), length, kCFStringEncodingUTF8)) return std::string();
  return std::string(buf.data());
}

// Java byte[][] (DER) -> CFArray of SecCertificate, or null with a CertificateException thrown.
CFMutableArrayRef CertificatesOf(JNIEnv* env, jobjectArray der, const char* what) {
  CFMutableArrayRef out = CFArrayCreateMutable(nullptr, 0, &kCFTypeArrayCallBacks);
  jsize count = env->GetArrayLength(der);
  for (jsize i = 0; i < count; i++) {
    jbyteArray item = static_cast<jbyteArray>(env->GetObjectArrayElement(der, i));
    if (item == nullptr) continue;
    std::vector<unsigned char> bytes = BytesOf(env, item);
    env->DeleteLocalRef(item);
    CFDataRef data = CFDataCreate(nullptr, bytes.data(), static_cast<CFIndex>(bytes.size()));
    SecCertificateRef cert = data != nullptr ? SecCertificateCreateWithData(nullptr, data) : nullptr;
    if (data != nullptr) CFRelease(data);
    if (cert == nullptr) {
      CFRelease(out);
      Throw(env, "java/security/cert/CertificateException",
            std::string(what) + " certificate " + std::to_string(i) + " is not a valid X.509 certificate");
      return nullptr;
    }
    CFArrayAppendValue(out, cert);
    CFRelease(cert);
  }
  return out;
}

jobjectArray DerArrayOf(JNIEnv* env, CFArrayRef certs) {
  CFIndex count = certs != nullptr ? CFArrayGetCount(certs) : 0;
  jobjectArray out = env->NewObjectArray(static_cast<jsize>(count), gByteArrayClass, nullptr);
  for (CFIndex i = 0; out != nullptr && i < count; i++) {
    SecCertificateRef cert = static_cast<SecCertificateRef>(const_cast<void*>(CFArrayGetValueAtIndex(certs, i)));
    CFDataRef data = SecCertificateCopyData(cert);
    if (data == nullptr) continue;
    jbyteArray der = ToJavaBytes(env, CFDataGetBytePtr(data), static_cast<size_t>(CFDataGetLength(data)));
    CFRelease(data);
    if (der == nullptr) return nullptr;
    env->SetObjectArrayElement(out, static_cast<jsize>(i), der);
    env->DeleteLocalRef(der);
  }
  return out;
}

// Evaluates chain (leaf first, DER) for a TLS server (server=true) or client, as macOS does:
// SecTrust with the SSL policy. host: also check the leaf names it (null: no name check).
// anchors: trust only these (null: the Mac's roots and trust settings). Returns the chain macOS
// built, leaf to anchor; throws CertificateException with macOS's reason when it is not trusted.
jobjectArray NativeTls_verifyChain(JNIEnv* env, jclass, jobjectArray chain, jstring host, jobjectArray anchors, jboolean server) {
  if (chain == nullptr || env->GetArrayLength(chain) == 0) {
    Throw(env, "java/lang/IllegalArgumentException", "empty certificate chain");
    return nullptr;
  }
  CFMutableArrayRef certs = CertificatesOf(env, chain, "peer");
  if (certs == nullptr) return nullptr;
  CfRelease releaseCerts(certs);
  CFStringRef hostname = nullptr;
  std::string hostText = StringOf(env, host);
  if (!hostText.empty()) hostname = CFStringCreateWithCString(nullptr, hostText.c_str(), kCFStringEncodingUTF8);
  CfRelease releaseHost(hostname);
  SecPolicyRef policy = SecPolicyCreateSSL(server == JNI_TRUE, hostname);
  CfRelease releasePolicy(policy);
  SecTrustRef trust = nullptr;
  if (policy == nullptr || SecTrustCreateWithCertificates(certs, policy, &trust) != errSecSuccess || trust == nullptr) {
    Throw(env, "java/security/cert/CertificateException", "cannot evaluate the certificate chain");
    return nullptr;
  }
  CfRelease releaseTrust(trust);
  if (anchors != nullptr) {
    CFMutableArrayRef anchorCerts = CertificatesOf(env, anchors, "trusted");
    if (anchorCerts == nullptr) return nullptr;
    CfRelease releaseAnchors(anchorCerts);
    SecTrustSetAnchorCertificates(trust, anchorCerts);
    SecTrustSetAnchorCertificatesOnly(trust, true);
  }
  CFErrorRef error = nullptr;
  bool trusted = SecTrustEvaluateWithError(trust, &error);
  if (!trusted) {
    std::string reason = "the certificate chain is not trusted";
    if (error != nullptr) {
      CFStringRef description = CFErrorCopyDescription(error);
      std::string text = CfString(description);
      if (description != nullptr) CFRelease(description);
      if (!text.empty()) reason = text;
      CFRelease(error);
    }
    Throw(env, "java/security/cert/CertificateException", reason);
    return nullptr;
  }
  CFArrayRef built = SecTrustCopyCertificateChain(trust);
  CfRelease releaseBuilt(built);
  return DerArrayOf(env, built);
}

// The Mac's system root certificates (DER), for KeyStore "AndroidCAStore" and getAcceptedIssuers.
jobjectArray NativeTls_systemAnchors(JNIEnv* env, jclass) {
  CFArrayRef anchors = nullptr;
  if (SecTrustCopyAnchorCertificates(&anchors) != errSecSuccess || anchors == nullptr) {
    Throw(env, "java/security/KeyStoreException", "cannot read the system root certificates");
    return nullptr;
  }
  CfRelease releaseAnchors(anchors);
  return DerArrayOf(env, anchors);
}

// OpenSSL's old subject-name hash of a certificate (what Android's CA store aliases are named
// after: system:<hash>.0), or 0 when the DER does not parse.
jint NativeTls_subjectHash(JNIEnv* env, jclass, jbyteArray der) {
  std::vector<unsigned char> bytes = BytesOf(env, der);
  const unsigned char* p = bytes.data();
  X509* cert = d2i_X509(nullptr, &p, static_cast<long>(bytes.size()));
  if (cert == nullptr) {
    DrainErrors();
    return 0;
  }
  jint hash = static_cast<jint>(X509_subject_name_hash_old(cert));
  X509_free(cert);
  return hash;
}

#define NM(name, sig, fn) {const_cast<char*>(name), const_cast<char*>(sig), reinterpret_cast<void*>(fn)}

}  // namespace

// The dylib's entry point (denizen-art's TlsLoader.nativeLoad finds it with dlsym): sets up
// OpenSSL and registers NativeTls's natives. Throws (pending exception) when it cannot.
extern "C" __attribute__((visibility("default"))) void DzRegisterTlsNatives(JNIEnv* env) {
  // No openssl.cnf: the same behaviour on every Mac, whatever a Homebrew OpenSSL there configures.
  if (OPENSSL_init_ssl(OPENSSL_INIT_NO_LOAD_CONFIG, nullptr) != 1) {
    Throw(env, "java/lang/UnsatisfiedLinkError", "cannot initialise OpenSSL: " + DrainErrors());
    return;
  }
  gCtxIndex = SSL_CTX_get_ex_new_index(0, nullptr, nullptr, nullptr, FreeContext);
  gSslIndex = SSL_get_ex_new_index(0, nullptr, nullptr, nullptr, nullptr);
  jclass bytes = env->FindClass("[B");
  jclass strings = env->FindClass("java/lang/String");
  jclass socket = env->FindClass("com/android/internal/net/tls/DzSslSocket");
  jclass natives = env->FindClass("com/android/internal/net/tls/NativeTls");
  if (bytes == nullptr || strings == nullptr || socket == nullptr || natives == nullptr || gCtxIndex < 0 || gSslIndex < 0) {
    Throw(env, "java/lang/UnsatisfiedLinkError", "libdenizen-tls: framework classes missing");
    return;
  }
  gByteArrayClass = static_cast<jclass>(env->NewGlobalRef(bytes));
  gStringClass = static_cast<jclass>(env->NewGlobalRef(strings));
  gVerifyPeer = env->GetMethodID(socket, "verifyPeer", "([[BLjava/lang/String;)Z");
  gChooseClientCredentials = env->GetMethodID(socket, "chooseClientCredentials", "([Ljava/lang/String;[[B)[Ljava/lang/Object;");
  if (gVerifyPeer == nullptr || gChooseClientCredentials == nullptr) return;  // NoSuchMethodError pending
  static const JNINativeMethod methods[] = {
      NM("ctxNew", "()J", NativeTls_ctxNew),
      NM("ctxFree", "(J)V", NativeTls_ctxFree),
      NM("cipherSuites", "(J)[Ljava/lang/String;", NativeTls_cipherSuites),
      NM("sslNew", "(JLjava/lang/String;Ljava/lang/String;IILjava/lang/String;Ljava/lang/String;[BZ)J", NativeTls_sslNew),
      NM("sslFree", "(J)V", NativeTls_sslFree),
      NM("handshake", "(JLjava/lang/Object;)I", NativeTls_handshake),
      NM("putInput", "(J[BII)V", NativeTls_putInput),
      NM("pendingOutput", "(J)I", NativeTls_pendingOutput),
      NM("takeOutput", "(J[BII)I", NativeTls_takeOutput),
      NM("read", "(J[BIILjava/lang/Object;)I", NativeTls_read),
      NM("write", "(J[BII)I", NativeTls_write),
      NM("plaintextPending", "(J)I", NativeTls_plaintextPending),
      NM("shutdown", "(J)V", NativeTls_shutdown),
      NM("sessionInfo", "(J)[Ljava/lang/String;", NativeTls_sessionInfo),
      NM("peerCertificates", "(J)[[B", NativeTls_peerCertificates),
      NM("localCertificates", "(J)[[B", NativeTls_localCertificates),
      NM("verifyChain", "([[BLjava/lang/String;[[BZ)[[B", NativeTls_verifyChain),
      NM("systemAnchors", "()[[B", NativeTls_systemAnchors),
      NM("subjectHash", "([B)I", NativeTls_subjectHash),
  };
  env->RegisterNatives(natives, methods, sizeof(methods) / sizeof(methods[0]));
}
