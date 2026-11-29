// The SHA-1 subset of OpenSSL that dex2oat uses (the oat file's build id),
// on CommonCrypto, which macOS ships.
#ifndef DENIZEN_OPENSSL_SHA_H_
#define DENIZEN_OPENSSL_SHA_H_

#include <CommonCrypto/CommonDigest.h>

#define SHA_DIGEST_LENGTH CC_SHA1_DIGEST_LENGTH
typedef CC_SHA1_CTX SHA_CTX;

static inline int SHA1_Init(SHA_CTX* c) { return CC_SHA1_Init(c); }
static inline int SHA1_Update(SHA_CTX* c, const void* data, size_t len) {
  return CC_SHA1_Update(c, data, static_cast<CC_LONG>(len));
}
static inline int SHA1_Final(unsigned char* md, SHA_CTX* c) { return CC_SHA1_Final(md, c); }

#endif  // DENIZEN_OPENSSL_SHA_H_
