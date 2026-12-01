// denizenjni: a JavaVM/JNIEnv with no Java behind it.
//
// Flutter plugins built with jnigen (path_provider, shared_preferences, …)
// call Android's Java APIs from Dart through package:jni, whose native half
// (libdartjni) talks to a JNIEnv. We compile the app's own libdartjni source
// for macOS and hand it this fake VM: a small Java object model with the
// classes those plugins actually touch, implemented natively.
//
// Unknown classes are created on demand and unknown methods throw a Java
// exception (never crash), so a plugin we don't cover fails like a missing
// API on an old Android version.
#import <Foundation/Foundation.h>
#include <dlfcn.h>
#include <stdarg.h>

#include "third_party/jni.h"

#pragma mark - object model

@class AJClass;

@interface AJObj : NSObject
@property(nonatomic, strong) AJClass* cls;
@property(nonatomic, strong) id value;  // NSString, NSNumber, NSMutableArray, NSMutableDictionary, NSMutableData…
@property(nonatomic, strong) NSMutableDictionary<NSString*, id>* fields;
@end

typedef jvalue (^AJImpl)(AJObj* self, const jvalue* args);

@interface AJClass : AJObj
@property(nonatomic, copy) NSString* name;  // "java/lang/String"
@property(nonatomic, strong) AJClass* parent;
@property(nonatomic, strong) NSMutableArray<AJClass*>* interfaces;
@property(nonatomic, strong) NSMutableDictionary<NSString*, AJImpl>* methods;  // "name(sig)" and "static name(sig)"
@property(nonatomic, strong) NSMutableDictionary<NSString*, AJObj*>* staticFields;
/// Called for methods with no explicit implementation (pigeon proxies).
@property(nonatomic, copy) jvalue (^fallback)(AJObj* self, NSString* name, NSString* sig, const jvalue* args);
@end

@implementation AJObj
@end
@implementation AJClass
@end

typedef struct {
  __unsafe_unretained AJClass* cls;
  __unsafe_unretained NSString* name;
  __unsafe_unretained NSString* sig;
  BOOL isStatic;
} AJMember;

static NSMutableDictionary<NSString*, AJClass*>* gClasses;
static NSMutableArray* gKeepAlive;      // classes, method names: never freed
static NSMapTable* gRefs;               // AJObj* -> NSNumber refcount (strong keys)
static __thread jthrowable gPending;    // pending Java exception (thread-local)
static NSString* gDataDir;
static NSString* gPackage;

static jobject ref(AJObj* o) {
  if (!o) return NULL;
  @synchronized(gRefs) {
    NSNumber* n = [gRefs objectForKey:o];
    [gRefs setObject:@(n.integerValue + 1) forKey:o];
  }
  return (__bridge jobject)o;
}

static AJObj* obj(jobject r) { return (__bridge AJObj*)r; }

static void unref(jobject r) {
  if (!r) return;
  AJObj* o = obj(r);
  @synchronized(gRefs) {
    NSNumber* n = [gRefs objectForKey:o];
    if (!n) return;
    if (n.integerValue <= 1) [gRefs removeObjectForKey:o];
    else [gRefs setObject:@(n.integerValue - 1) forKey:o];
  }
}

static AJClass* findClass(NSString* name);

static AJClass* defineClass(NSString* name, NSString* superName, NSArray<NSString*>* interfaces) {
  AJClass* c = gClasses[name];
  if (!c) {
    c = [AJClass new];
    c.name = name;
    c.methods = [NSMutableDictionary dictionary];
    c.staticFields = [NSMutableDictionary dictionary];
    c.interfaces = [NSMutableArray array];
    gClasses[name] = c;
    [gKeepAlive addObject:c];
  }
  if (superName) c.parent = findClass(superName);
  for (NSString* i in interfaces) [c.interfaces addObject:findClass(i)];
  c.cls = gClasses[@"java/lang/Class"];
  return c;
}

/// Unknown classes are made up on demand, extending Object.
static AJClass* findClass(NSString* name) {
  name = [name stringByReplacingOccurrencesOfString:@"." withString:@"/"];
  AJClass* c = gClasses[name];
  if (c) return c;
  return defineClass(name, [name isEqualToString:@"java/lang/Object"] ? nil : @"java/lang/Object", nil);
}

static AJObj* newObj(NSString* className, id value) {
  AJObj* o = [AJObj new];
  o.cls = findClass(className);
  o.value = value;
  return o;
}

static BOOL isSubclass(AJClass* c, AJClass* target) {
  for (AJClass* k = c; k; k = k.parent) {
    if (k == target) return YES;
    for (AJClass* i in k.interfaces) {
      if (isSubclass(i, target)) return YES;
    }
  }
  return NO;
}

static void method(NSString* cls, NSString* name, NSString* sig, AJImpl impl) {
  findClass(cls).methods[[NSString stringWithFormat:@"%@%@", name, sig]] = impl;
}

static void staticMethod(NSString* cls, NSString* name, NSString* sig, AJImpl impl) {
  findClass(cls).methods[[NSString stringWithFormat:@"static %@%@", name, sig]] = impl;
}

#pragma mark - values

static jvalue J(jlong v) { jvalue r; r.j = v; return r; }
static jvalue I(jint v) { jvalue r = {0}; r.i = v; return r; }
static jvalue Z(BOOL v) { jvalue r = {0}; r.z = v ? JNI_TRUE : JNI_FALSE; return r; }
static jvalue D(jdouble v) { jvalue r; r.d = v; return r; }
static jvalue L(AJObj* o) { jvalue r = {0}; r.l = ref(o); return r; }
static jvalue NONE(void) { jvalue r = {0}; return r; }

static AJObj* jstr(NSString* s) { return s ? newObj(@"java/lang/String", [s copy]) : nil; }
static NSString* nsstr(jobject r) {
  AJObj* o = obj(r);
  return [o.value isKindOfClass:[NSString class]] ? o.value : nil;
}

static void throwNew(NSString* cls, NSString* message) {
  AJObj* t = newObj(cls, nil);
  t.fields = [@{@"message" : message ?: @""} mutableCopy];
  if (gPending) unref(gPending);
  gPending = ref(t);
  NSLog(@"[denizenjni] throw %@: %@", cls, message);
}

/// Foundation <-> Java, for the pigeon bridge.
static AJObj* toJava(id v) {
  if (!v || v == [NSNull null]) return nil;
  if ([v isKindOfClass:[NSString class]]) return jstr(v);
  if ([v isKindOfClass:[NSNumber class]]) {
    NSNumber* n = v;
    const char* t = n.objCType;
    if (n == (id)kCFBooleanTrue || n == (id)kCFBooleanFalse || !strcmp(t, "c") || !strcmp(t, "B"))
      return newObj(@"java/lang/Boolean", @(n.boolValue));
    if (!strcmp(t, "d") || !strcmp(t, "f")) return newObj(@"java/lang/Double", @(n.doubleValue));
    return newObj(@"java/lang/Long", @(n.longLongValue));
  }
  if ([v isKindOfClass:[NSArray class]]) {
    NSMutableArray* a = [NSMutableArray array];
    for (id x in v) [a addObject:toJava(x) ?: [NSNull null]];
    return newObj(@"java/util/ArrayList", a);
  }
  if ([v isKindOfClass:[NSDictionary class]]) {
    NSMutableDictionary* m = [NSMutableDictionary dictionary];
    [v enumerateKeysAndObjectsUsingBlock:^(id k, id x, BOOL* stop) { m[k] = toJava(x) ?: [NSNull null]; }];
    return newObj(@"java/util/HashMap", m);
  }
  if ([v isKindOfClass:[NSData class]]) return newObj(@"[B", [v mutableCopy]);
  return jstr([v description]);
}

static id fromJava(AJObj* o) {
  if (!o) return [NSNull null];
  if (o.fields[@"pigeonArgs"]) return o.fields[@"pigeonArgs"];
  id v = o.value;
  if ([v isKindOfClass:[NSArray class]]) {
    NSMutableArray* a = [NSMutableArray array];
    for (id x in v) [a addObject:x == [NSNull null] ? x : fromJava(x)];
    return a;
  }
  if ([v isKindOfClass:[NSDictionary class]]) {
    NSMutableDictionary* m = [NSMutableDictionary dictionary];
    [v enumerateKeysAndObjectsUsingBlock:^(id k, id x, BOOL* stop) { m[k] = x == [NSNull null] ? x : fromJava(x); }];
    return m;
  }
  return v ?: [NSNull null];
}

/// Map keys are Java objects; store them by value (strings, numbers).
static id mapKey(jobject k) {
  AJObj* o = obj(k);
  return o.value ?: [NSValue valueWithNonretainedObject:o];
}

#pragma mark - signatures

/// Parameter type chars of a JNI signature: "(JLjava/lang/String;Z)V" -> "JLZ".
static NSString* paramTypes(NSString* sig) {
  NSMutableString* out = [NSMutableString string];
  const char* s = sig.UTF8String;
  if (*s == '(') s++;
  while (*s && *s != ')') {
    char c = *s;
    if (c == '[') {
      while (*s == '[') s++;
      if (*s == 'L') while (*s && *s != ';') s++;
      s++;
      [out appendString:@"L"];
      continue;
    }
    if (c == 'L') {
      while (*s && *s != ';') s++;
      s++;
      [out appendString:@"L"];
      continue;
    }
    [out appendFormat:@"%c", c];
    s++;
  }
  return out;
}

static void argsFromVA(NSString* sig, va_list ap, jvalue* out, int max) {
  NSString* p = paramTypes(sig);
  for (NSUInteger i = 0; i < p.length && i < (NSUInteger)max; i++) {
    switch ([p characterAtIndex:i]) {
      case 'Z': case 'B': case 'C': case 'S': case 'I': out[i].i = va_arg(ap, jint); break;
      case 'J': out[i].j = va_arg(ap, jlong); break;
      case 'F': out[i].f = (jfloat)va_arg(ap, jdouble); break;
      case 'D': out[i].d = va_arg(ap, jdouble); break;
      default: out[i].l = va_arg(ap, jobject); break;
    }
  }
}

#pragma mark - dispatch

/// A method from an interface or any interface it extends (HashSet -> Set -> Collection -> Iterable).
static AJImpl interfaceMethod(AJClass* c, NSString* key) {
  for (AJClass* i in c.interfaces) {
    AJImpl impl = i.methods[key] ?: interfaceMethod(i, key);
    if (impl) return impl;
  }
  return nil;
}

static jvalue invoke(jobject self, jmethodID mid, const jvalue* args) {
  AJMember* m = (AJMember*)mid;
  if (!m) {
    throwNew(@"java/lang/NoSuchMethodError", @"null method id");
    return NONE();
  }
  NSString* key = [NSString stringWithFormat:@"%@%@%@", m->isStatic ? @"static " : @"", m->name, m->sig];
  AJObj* target = obj(self);
  AJClass* start = m->isStatic ? m->cls : (target.cls ?: m->cls);
  for (AJClass* c = start; c; c = c.parent) {
    AJImpl impl = c.methods[key] ?: interfaceMethod(c, key);
    if (impl) return impl(target, args);
    if (c.fallback) return c.fallback(target, m->name, m->sig, args);
  }
  throwNew(@"java/lang/NoSuchMethodError", [NSString stringWithFormat:@"%@.%@%@ is not available on Denizen", start.name, m->name, m->sig]);
  return NONE();
}

#pragma mark - JNIEnv functions

static jint GetVersion(JNIEnv* e) { return JNI_VERSION_1_6; }
static jclass FindClass(JNIEnv* e, const char* name) { return (jclass)ref(findClass(@(name))); }
static jclass GetSuperclass(JNIEnv* e, jclass c) { return (jclass)ref(((AJClass*)obj(c)).parent); }
static jboolean IsAssignableFrom(JNIEnv* e, jclass a, jclass b) { return isSubclass((AJClass*)obj(a), (AJClass*)obj(b)); }
static jclass GetObjectClass(JNIEnv* e, jobject o) { return (jclass)ref(obj(o).cls); }
static jboolean IsInstanceOf(JNIEnv* e, jobject o, jclass c) { return !o || isSubclass(obj(o).cls, (AJClass*)obj(c)); }
static jboolean IsSameObject(JNIEnv* e, jobject a, jobject b) {
  if (a == b) return JNI_TRUE;
  id va = obj(a).value, vb = obj(b).value;
  return va && [va isEqual:vb] && obj(a).cls == obj(b).cls;
}

static jint Throw(JNIEnv* e, jthrowable t) {
  if (gPending) unref(gPending);
  gPending = (jthrowable)ref(obj(t));
  return 0;
}
static jint ThrowNew(JNIEnv* e, jclass c, const char* msg) {
  throwNew(((AJClass*)obj(c)).name, msg ? @(msg) : nil);
  return 0;
}
static jthrowable ExceptionOccurred(JNIEnv* e) { return gPending ? (jthrowable)ref(obj(gPending)) : NULL; }
static void ExceptionDescribe(JNIEnv* e) {}
static void ExceptionClear(JNIEnv* e) {
  if (gPending) unref(gPending);
  gPending = NULL;
}
static jboolean ExceptionCheck(JNIEnv* e) { return gPending != NULL; }
static void FatalError(JNIEnv* e, const char* msg) { NSLog(@"[denizenjni] FatalError: %s", msg); }

static jint PushLocalFrame(JNIEnv* e, jint n) { return 0; }
static jobject PopLocalFrame(JNIEnv* e, jobject r) { return r; }
static jint EnsureLocalCapacity(JNIEnv* e, jint n) { return 0; }
static jobject NewGlobalRef(JNIEnv* e, jobject o) { return ref(obj(o)); }
static void DeleteGlobalRef(JNIEnv* e, jobject o) { unref(o); }
static void DeleteLocalRef(JNIEnv* e, jobject o) { unref(o); }
static jobject NewLocalRef(JNIEnv* e, jobject o) { return ref(obj(o)); }
static jweak NewWeakGlobalRef(JNIEnv* e, jobject o) { return ref(obj(o)); }
static void DeleteWeakGlobalRef(JNIEnv* e, jweak o) { unref(o); }
static jobjectRefType GetObjectRefType(JNIEnv* e, jobject o) { return o ? JNIGlobalRefType : JNIInvalidRefType; }

static jmethodID memberID(jclass c, const char* name, const char* sig, BOOL isStatic) {
  AJMember* m = calloc(1, sizeof(AJMember));
  NSString* n = @(name), *s = @(sig);
  [gKeepAlive addObject:n];
  [gKeepAlive addObject:s];
  m->cls = (AJClass*)obj(c);
  m->name = n;
  m->sig = s;
  m->isStatic = isStatic;
  return (jmethodID)m;
}
static jmethodID GetMethodID(JNIEnv* e, jclass c, const char* n, const char* s) { return memberID(c, n, s, NO); }
static jmethodID GetStaticMethodID(JNIEnv* e, jclass c, const char* n, const char* s) { return memberID(c, n, s, YES); }
static jfieldID GetFieldID(JNIEnv* e, jclass c, const char* n, const char* s) { return (jfieldID)memberID(c, n, s, NO); }
static jfieldID GetStaticFieldID(JNIEnv* e, jclass c, const char* n, const char* s) { return (jfieldID)memberID(c, n, s, YES); }

static jobject AllocObject(JNIEnv* e, jclass c) {
  AJObj* o = [AJObj new];
  o.cls = (AJClass*)obj(c);
  return ref(o);
}
static jobject NewObjectA(JNIEnv* e, jclass c, jmethodID mid, const jvalue* args) {
  AJObj* o = [AJObj new];
  o.cls = (AJClass*)obj(c);
  jobject r = ref(o);
  jvalue unused = invoke(r, mid, args);
  (void)unused;
  if (gPending) {
    unref(r);
    return NULL;
  }
  return r;
}
static jobject NewObjectV(JNIEnv* e, jclass c, jmethodID mid, va_list ap) {
  jvalue a[16] = {0};
  argsFromVA(((AJMember*)mid)->sig, ap, a, 16);
  return NewObjectA(e, c, mid, a);
}
static jobject NewObject(JNIEnv* e, jclass c, jmethodID mid, ...) {
  va_list ap;
  va_start(ap, mid);
  jobject r = NewObjectV(e, c, mid, ap);
  va_end(ap);
  return r;
}

// Call<Type>Method{,V,A} for instance, static and nonvirtual calls.
#define CALLS(Type, jtype, field)                                                                             \
  static jtype Call##Type##MethodA(JNIEnv* e, jobject o, jmethodID m, const jvalue* a) {                     \
    return invoke(o, m, a).field;                                                                             \
  }                                                                                                           \
  static jtype Call##Type##MethodV(JNIEnv* e, jobject o, jmethodID m, va_list ap) {                          \
    jvalue a[16] = {0};                                                                                       \
    argsFromVA(((AJMember*)m)->sig, ap, a, 16);                                                               \
    return invoke(o, m, a).field;                                                                             \
  }                                                                                                           \
  static jtype Call##Type##Method(JNIEnv* e, jobject o, jmethodID m, ...) {                                  \
    va_list ap;                                                                                               \
    va_start(ap, m);                                                                                          \
    jtype r = Call##Type##MethodV(e, o, m, ap);                                                               \
    va_end(ap);                                                                                               \
    return r;                                                                                                 \
  }                                                                                                           \
  static jtype CallStatic##Type##MethodA(JNIEnv* e, jclass c, jmethodID m, const jvalue* a) {                \
    return invoke(NULL, m, a).field;                                                                          \
  }                                                                                                           \
  static jtype CallStatic##Type##MethodV(JNIEnv* e, jclass c, jmethodID m, va_list ap) {                     \
    jvalue a[16] = {0};                                                                                       \
    argsFromVA(((AJMember*)m)->sig, ap, a, 16);                                                               \
    return invoke(NULL, m, a).field;                                                                          \
  }                                                                                                           \
  static jtype CallStatic##Type##Method(JNIEnv* e, jclass c, jmethodID m, ...) {                             \
    va_list ap;                                                                                               \
    va_start(ap, m);                                                                                          \
    jtype r = CallStatic##Type##MethodV(e, c, m, ap);                                                         \
    va_end(ap);                                                                                               \
    return r;                                                                                                 \
  }                                                                                                           \
  static jtype CallNonvirtual##Type##MethodA(JNIEnv* e, jobject o, jclass c, jmethodID m, const jvalue* a) { \
    return invoke(o, m, a).field;                                                                             \
  }                                                                                                           \
  static jtype CallNonvirtual##Type##MethodV(JNIEnv* e, jobject o, jclass c, jmethodID m, va_list ap) {      \
    jvalue a[16] = {0};                                                                                       \
    argsFromVA(((AJMember*)m)->sig, ap, a, 16);                                                               \
    return invoke(o, m, a).field;                                                                             \
  }

CALLS(Object, jobject, l)
CALLS(Boolean, jboolean, z)
CALLS(Byte, jbyte, b)
CALLS(Char, jchar, c)
CALLS(Short, jshort, s)
CALLS(Int, jint, i)
CALLS(Long, jlong, j)
CALLS(Float, jfloat, f)
CALLS(Double, jdouble, d)

static void CallVoidMethodA(JNIEnv* e, jobject o, jmethodID m, const jvalue* a) { invoke(o, m, a); }
static void CallVoidMethodV(JNIEnv* e, jobject o, jmethodID m, va_list ap) {
  jvalue a[16] = {0};
  argsFromVA(((AJMember*)m)->sig, ap, a, 16);
  invoke(o, m, a);
}
static void CallVoidMethod(JNIEnv* e, jobject o, jmethodID m, ...) {
  va_list ap;
  va_start(ap, m);
  CallVoidMethodV(e, o, m, ap);
  va_end(ap);
}
static void CallStaticVoidMethodA(JNIEnv* e, jclass c, jmethodID m, const jvalue* a) { invoke(NULL, m, a); }
static void CallStaticVoidMethodV(JNIEnv* e, jclass c, jmethodID m, va_list ap) {
  jvalue a[16] = {0};
  argsFromVA(((AJMember*)m)->sig, ap, a, 16);
  invoke(NULL, m, a);
}
static void CallStaticVoidMethod(JNIEnv* e, jclass c, jmethodID m, ...) {
  va_list ap;
  va_start(ap, m);
  CallStaticVoidMethodV(e, c, m, ap);
  va_end(ap);
}
static void CallNonvirtualVoidMethodA(JNIEnv* e, jobject o, jclass c, jmethodID m, const jvalue* a) { invoke(o, m, a); }

// Fields: instance fields live in obj.fields; static ones in class.staticFields
// (objects) or the "static name(sig)" getter convention ("<get>FIELD").
static jvalue fieldValue(jobject o, jfieldID f) {
  AJMember* m = (AJMember*)f;
  if (m->isStatic) {
    AJObj* v = m->cls.staticFields[m->name];
    if (v) return L(v);
    AJImpl getter = m->cls.methods[[NSString stringWithFormat:@"static <get>%@", m->name]];
    if (getter) return getter(nil, NULL);
    throwNew(@"java/lang/NoSuchFieldError", [NSString stringWithFormat:@"%@.%@", m->cls.name, m->name]);
    return NONE();
  }
  id v = obj(o).fields[m->name];
  if ([v isKindOfClass:[AJObj class]]) return L(v);
  if ([v isKindOfClass:[NSNumber class]]) return J([v longLongValue]);
  return NONE();
}
static jobject GetObjectField(JNIEnv* e, jobject o, jfieldID f) { return fieldValue(o, f).l; }
static jint GetIntField(JNIEnv* e, jobject o, jfieldID f) { return (jint)fieldValue(o, f).j; }
static jlong GetLongField(JNIEnv* e, jobject o, jfieldID f) { return fieldValue(o, f).j; }
static jboolean GetBooleanField(JNIEnv* e, jobject o, jfieldID f) { return fieldValue(o, f).j != 0; }
static jobject GetStaticObjectField(JNIEnv* e, jclass c, jfieldID f) { return fieldValue(NULL, f).l; }
static jint GetStaticIntField(JNIEnv* e, jclass c, jfieldID f) { return (jint)fieldValue(NULL, f).j; }
static jlong GetStaticLongField(JNIEnv* e, jclass c, jfieldID f) { return fieldValue(NULL, f).j; }
static void SetObjectField(JNIEnv* e, jobject o, jfieldID f, jobject v) {
  AJObj* t = obj(o);
  if (!t.fields) t.fields = [NSMutableDictionary dictionary];
  t.fields[((AJMember*)f)->name] = obj(v) ?: [NSNull null];
}
static void SetLongField(JNIEnv* e, jobject o, jfieldID f, jlong v) {
  AJObj* t = obj(o);
  if (!t.fields) t.fields = [NSMutableDictionary dictionary];
  t.fields[((AJMember*)f)->name] = @(v);
}
static void SetIntField(JNIEnv* e, jobject o, jfieldID f, jint v) { SetLongField(e, o, f, v); }
static void SetBooleanField(JNIEnv* e, jobject o, jfieldID f, jboolean v) { SetLongField(e, o, f, v); }

// Strings.
static jstring NewStringUTF(JNIEnv* e, const char* s) { return (jstring)ref(jstr(s ? @(s) : @"")); }
static jstring NewString(JNIEnv* e, const jchar* u, jsize n) {
  return (jstring)ref(jstr([[NSString alloc] initWithCharacters:u length:n]));
}
static jsize GetStringLength(JNIEnv* e, jstring s) { return (jsize)nsstr(s).length; }
static jsize GetStringUTFLength(JNIEnv* e, jstring s) {
  return (jsize)[nsstr(s) lengthOfBytesUsingEncoding:NSUTF8StringEncoding];
}
static const char* GetStringUTFChars(JNIEnv* e, jstring s, jboolean* copy) {
  if (copy) *copy = JNI_TRUE;
  return strdup(nsstr(s).UTF8String ?: "");
}
static void ReleaseStringUTFChars(JNIEnv* e, jstring s, const char* c) { free((void*)c); }
static const jchar* GetStringChars(JNIEnv* e, jstring s, jboolean* copy) {
  NSString* str = nsstr(s) ?: @"";
  jchar* buf = malloc((str.length + 1) * sizeof(jchar));
  [str getCharacters:buf range:NSMakeRange(0, str.length)];
  buf[str.length] = 0;
  if (copy) *copy = JNI_TRUE;
  return buf;
}
static void ReleaseStringChars(JNIEnv* e, jstring s, const jchar* c) { free((void*)c); }
static const jchar* GetStringCritical(JNIEnv* e, jstring s, jboolean* copy) { return GetStringChars(e, s, copy); }
static void ReleaseStringCritical(JNIEnv* e, jstring s, const jchar* c) { free((void*)c); }
static void GetStringRegion(JNIEnv* e, jstring s, jsize start, jsize len, jchar* buf) {
  [nsstr(s) getCharacters:buf range:NSMakeRange(start, len)];
}
static void GetStringUTFRegion(JNIEnv* e, jstring s, jsize start, jsize len, char* buf) {
  NSString* sub = [nsstr(s) substringWithRange:NSMakeRange(start, len)];
  strcpy(buf, sub.UTF8String ?: "");
}

// Arrays: primitive arrays are NSMutableData; object arrays NSMutableArray.
static jsize GetArrayLength(JNIEnv* e, jarray a) {
  id v = obj(a).value;
  if ([v isKindOfClass:[NSArray class]]) return (jsize)[v count];
  NSString* n = obj(a).cls.name;
  NSUInteger elem = [n isEqualToString:@"[J"] || [n isEqualToString:@"[D"] ? 8
                    : [n isEqualToString:@"[I"] || [n isEqualToString:@"[F"] ? 4
                    : [n isEqualToString:@"[S"] || [n isEqualToString:@"[C"] ? 2 : 1;
  return (jsize)([v length] / elem);
}
static jobjectArray NewObjectArray(JNIEnv* e, jsize n, jclass c, jobject init) {
  NSMutableArray* a = [NSMutableArray arrayWithCapacity:n];
  for (jsize i = 0; i < n; i++) [a addObject:obj(init) ?: [NSNull null]];
  AJClass* elem = (AJClass*)obj(c);
  return (jobjectArray)ref(newObj([NSString stringWithFormat:@"[L%@;", elem.name ?: @"java/lang/Object"], a));
}
static jobject GetObjectArrayElement(JNIEnv* e, jobjectArray a, jsize i) {
  NSArray* v = obj(a).value;
  if (i < 0 || (NSUInteger)i >= v.count) {
    throwNew(@"java/lang/ArrayIndexOutOfBoundsException", @(i).stringValue);
    return NULL;
  }
  id x = v[i];
  return x == [NSNull null] ? NULL : ref(x);
}
static void SetObjectArrayElement(JNIEnv* e, jobjectArray a, jsize i, jobject v) {
  NSMutableArray* arr = obj(a).value;
  if (i >= 0 && (NSUInteger)i < arr.count) arr[i] = obj(v) ?: [NSNull null];
}

#define PRIM_ARRAY(Name, jtype, arrayType, sigChar)                                                            \
  static arrayType New##Name##Array(JNIEnv* e, jsize n) {                                                       \
    return (arrayType)ref(newObj(@"[" sigChar, [NSMutableData dataWithLength:n * sizeof(jtype)]));            \
  }                                                                                                             \
  static void Get##Name##ArrayRegion(JNIEnv* e, arrayType a, jsize s, jsize n, jtype* buf) {                   \
    memcpy(buf, (const jtype*)[obj(a).value bytes] + s, n * sizeof(jtype));                                     \
  }                                                                                                             \
  static void Set##Name##ArrayRegion(JNIEnv* e, arrayType a, jsize s, jsize n, const jtype* buf) {             \
    memcpy((jtype*)[obj(a).value mutableBytes] + s, buf, n * sizeof(jtype));                                    \
  }                                                                                                             \
  static jtype* Get##Name##ArrayElements(JNIEnv* e, arrayType a, jboolean* copy) {                             \
    if (copy) *copy = JNI_FALSE;                                                                                \
    return (jtype*)[obj(a).value mutableBytes];                                                                 \
  }                                                                                                             \
  static void Release##Name##ArrayElements(JNIEnv* e, arrayType a, jtype* p, jint mode) {}

PRIM_ARRAY(Boolean, jboolean, jbooleanArray, "Z")
PRIM_ARRAY(Byte, jbyte, jbyteArray, "B")
PRIM_ARRAY(Char, jchar, jcharArray, "C")
PRIM_ARRAY(Short, jshort, jshortArray, "S")
PRIM_ARRAY(Int, jint, jintArray, "I")
PRIM_ARRAY(Long, jlong, jlongArray, "J")
PRIM_ARRAY(Float, jfloat, jfloatArray, "F")
PRIM_ARRAY(Double, jdouble, jdoubleArray, "D")

static void* GetPrimitiveArrayCritical(JNIEnv* e, jarray a, jboolean* copy) {
  if (copy) *copy = JNI_FALSE;
  return [obj(a).value mutableBytes];
}
static void ReleasePrimitiveArrayCritical(JNIEnv* e, jarray a, void* p, jint mode) {}

static jint MonitorEnter(JNIEnv* e, jobject o) { return 0; }
static jint MonitorExit(JNIEnv* e, jobject o) { return 0; }
static jint RegisterNatives(JNIEnv* e, jclass c, const JNINativeMethod* m, jint n) { return 0; }
static jint UnregisterNatives(JNIEnv* e, jclass c) { return 0; }

static JavaVM gVM;
static jint GetJavaVM(JNIEnv* e, JavaVM** vm) {
  *vm = &gVM;
  return 0;
}

/// Anything not implemented raises UnsupportedOperationException instead of
/// crashing. The slot index is logged once to show what to add next.
static long unsupported(void) {
  throwNew(@"java/lang/UnsupportedOperationException", @"JNI function not implemented in denizenjni");
  return 0;
}

#pragma mark - JavaVM

static struct JNINativeInterface gEnvTable;
static JNIEnv gEnv = &gEnvTable;
static struct JNIInvokeInterface gVMTable;

static jint DestroyJavaVM(JavaVM* vm) { return 0; }
static jint AttachCurrentThread(JavaVM* vm, JNIEnv** env, void* args) {
  *env = &gEnv;
  return 0;
}
static jint DetachCurrentThread(JavaVM* vm) { return 0; }
static jint GetEnv(JavaVM* vm, void** env, jint version) {
  *env = &gEnv;
  return JNI_OK;
}

static void buildTables(void) {
  void** slots = (void**)&gEnvTable;
  for (size_t i = 4; i < sizeof(gEnvTable) / sizeof(void*); i++) slots[i] = (void*)unsupported;
#define SET(f) gEnvTable.f = f
  SET(GetVersion); SET(FindClass); SET(GetSuperclass); SET(IsAssignableFrom);
  SET(Throw); SET(ThrowNew); SET(ExceptionOccurred); SET(ExceptionDescribe); SET(ExceptionClear); SET(FatalError);
  SET(PushLocalFrame); SET(PopLocalFrame); SET(NewGlobalRef); SET(DeleteGlobalRef); SET(DeleteLocalRef);
  SET(IsSameObject); SET(NewLocalRef); SET(EnsureLocalCapacity); SET(AllocObject);
  SET(NewObject); SET(NewObjectV); SET(NewObjectA); SET(GetObjectClass); SET(IsInstanceOf); SET(GetMethodID);
#define SET_CALLS(T) SET(Call##T##Method); SET(Call##T##MethodV); SET(Call##T##MethodA); \
  SET(CallStatic##T##Method); SET(CallStatic##T##MethodV); SET(CallStatic##T##MethodA); \
  SET(CallNonvirtual##T##MethodA); SET(CallNonvirtual##T##MethodV)
  SET_CALLS(Object); SET_CALLS(Boolean); SET_CALLS(Byte); SET_CALLS(Char); SET_CALLS(Short);
  SET_CALLS(Int); SET_CALLS(Long); SET_CALLS(Float); SET_CALLS(Double);
  SET(CallVoidMethod); SET(CallVoidMethodV); SET(CallVoidMethodA);
  SET(CallStaticVoidMethod); SET(CallStaticVoidMethodV); SET(CallStaticVoidMethodA); SET(CallNonvirtualVoidMethodA);
  SET(GetFieldID); SET(GetStaticFieldID); SET(GetStaticMethodID);
  SET(GetObjectField); SET(GetIntField); SET(GetLongField); SET(GetBooleanField);
  SET(SetObjectField); SET(SetLongField); SET(SetIntField); SET(SetBooleanField);
  SET(GetStaticObjectField); SET(GetStaticIntField); SET(GetStaticLongField);
  SET(NewString); SET(GetStringLength); SET(GetStringChars); SET(ReleaseStringChars);
  SET(NewStringUTF); SET(GetStringUTFLength); SET(GetStringUTFChars); SET(ReleaseStringUTFChars);
  SET(GetStringRegion); SET(GetStringUTFRegion); SET(GetStringCritical); SET(ReleaseStringCritical);
  SET(GetArrayLength); SET(NewObjectArray); SET(GetObjectArrayElement); SET(SetObjectArrayElement);
#define SET_PRIM(N) SET(New##N##Array); SET(Get##N##ArrayRegion); SET(Set##N##ArrayRegion); \
  SET(Get##N##ArrayElements); SET(Release##N##ArrayElements)
  SET_PRIM(Boolean); SET_PRIM(Byte); SET_PRIM(Char); SET_PRIM(Short);
  SET_PRIM(Int); SET_PRIM(Long); SET_PRIM(Float); SET_PRIM(Double);
  SET(GetPrimitiveArrayCritical); SET(ReleasePrimitiveArrayCritical);
  SET(MonitorEnter); SET(MonitorExit); SET(RegisterNatives); SET(UnregisterNatives); SET(GetJavaVM);
  SET(NewWeakGlobalRef); SET(DeleteWeakGlobalRef); SET(ExceptionCheck); SET(GetObjectRefType);
#undef SET

  gVMTable.DestroyJavaVM = DestroyJavaVM;
  gVMTable.AttachCurrentThread = AttachCurrentThread;
  gVMTable.DetachCurrentThread = DetachCurrentThread;
  gVMTable.GetEnv = GetEnv;
  gVMTable.AttachCurrentThreadAsDaemon = AttachCurrentThread;
  gVM = &gVMTable;
}

#pragma mark - Java classes

static jvalue unbox(AJObj* o) {
  NSNumber* n = o.value;
  jvalue r;
  r.j = n.longLongValue;
  return r;
}

static void defineJavaLang(void) {
  defineClass(@"java/lang/Object", nil, nil);
  defineClass(@"java/lang/Class", @"java/lang/Object", nil);
  for (AJClass* c in gClasses.allValues) c.cls = gClasses[@"java/lang/Class"];
  method(@"java/lang/Object", @"<init>", @"()V", ^jvalue(AJObj* s, const jvalue* a) { return NONE(); });
  method(@"java/lang/Object", @"toString", @"()Ljava/lang/String;", ^jvalue(AJObj* s, const jvalue* a) {
    return L(jstr(s.value ? [s.value description] : [NSString stringWithFormat:@"%@@%p", s.cls.name, s]));
  });
  method(@"java/lang/Object", @"hashCode", @"()I", ^jvalue(AJObj* s, const jvalue* a) { return I((jint)[s.value ?: s hash]); });
  method(@"java/lang/Object", @"equals", @"(Ljava/lang/Object;)Z", ^jvalue(AJObj* s, const jvalue* a) {
    AJObj* o = obj(a[0].l);
    return Z(s == o || (s.value && [s.value isEqual:o.value]));
  });
  method(@"java/lang/Object", @"getClass", @"()Ljava/lang/Class;", ^jvalue(AJObj* s, const jvalue* a) { return L(s.cls); });
  method(@"java/lang/Class", @"getName", @"()Ljava/lang/String;", ^jvalue(AJObj* s, const jvalue* a) {
    return L(jstr([((AJClass*)s).name stringByReplacingOccurrencesOfString:@"/" withString:@"."]));
  });

  defineClass(@"java/lang/CharSequence", @"java/lang/Object", nil);
  defineClass(@"java/lang/String", @"java/lang/Object", @[ @"java/lang/CharSequence" ]);
  method(@"java/lang/String", @"length", @"()I", ^jvalue(AJObj* s, const jvalue* a) { return I((jint)[s.value length]); });
  method(@"java/lang/String", @"<init>", @"()V", ^jvalue(AJObj* s, const jvalue* a) { s.value = @""; return NONE(); });

  // Boxed numbers.
  NSDictionary* boxes = @{
    @"java/lang/Long" : @"J", @"java/lang/Integer" : @"I", @"java/lang/Short" : @"S", @"java/lang/Byte" : @"B",
    @"java/lang/Double" : @"D", @"java/lang/Float" : @"F",
  };
  defineClass(@"java/lang/Number", @"java/lang/Object", nil);
  [boxes enumerateKeysAndObjectsUsingBlock:^(NSString* cls, NSString* t, BOOL* stop) {
    defineClass(cls, @"java/lang/Number", nil);
    BOOL fp = [t isEqualToString:@"D"] || [t isEqualToString:@"F"];
    NSString* sig = [NSString stringWithFormat:@"(%@)L%@;", t, cls];
    staticMethod(cls, @"valueOf", sig, ^jvalue(AJObj* s, const jvalue* a) {
      return L(newObj(cls, fp ? @([t isEqualToString:@"F"] ? a[0].f : a[0].d)
                              : @([t isEqualToString:@"J"] ? a[0].j : a[0].i)));
    });
    method(cls, @"<init>", [NSString stringWithFormat:@"(%@)V", t], ^jvalue(AJObj* s, const jvalue* a) {
      s.value = fp ? @([t isEqualToString:@"F"] ? a[0].f : a[0].d) : @([t isEqualToString:@"J"] ? a[0].j : a[0].i);
      return NONE();
    });
  }];
  method(@"java/lang/Number", @"longValue", @"()J", ^jvalue(AJObj* s, const jvalue* a) { return J([s.value longLongValue]); });
  method(@"java/lang/Number", @"intValue", @"()I", ^jvalue(AJObj* s, const jvalue* a) { return I([s.value intValue]); });
  method(@"java/lang/Number", @"shortValue", @"()S", ^jvalue(AJObj* s, const jvalue* a) { jvalue r = {0}; r.s = [s.value shortValue]; return r; });
  method(@"java/lang/Number", @"byteValue", @"()B", ^jvalue(AJObj* s, const jvalue* a) { jvalue r = {0}; r.b = [s.value charValue]; return r; });
  method(@"java/lang/Number", @"doubleValue", @"()D", ^jvalue(AJObj* s, const jvalue* a) { return D([s.value doubleValue]); });
  method(@"java/lang/Number", @"floatValue", @"()F", ^jvalue(AJObj* s, const jvalue* a) { jvalue r = {0}; r.f = [s.value floatValue]; return r; });
  defineClass(@"java/lang/Boolean", @"java/lang/Object", nil);
  staticMethod(@"java/lang/Boolean", @"valueOf", @"(Z)Ljava/lang/Boolean;", ^jvalue(AJObj* s, const jvalue* a) {
    return L(newObj(@"java/lang/Boolean", @(a[0].z != 0)));
  });
  method(@"java/lang/Boolean", @"<init>", @"(Z)V", ^jvalue(AJObj* s, const jvalue* a) { s.value = @(a[0].z != 0); return NONE(); });
  method(@"java/lang/Boolean", @"booleanValue", @"()Z", ^jvalue(AJObj* s, const jvalue* a) { return Z([s.value boolValue]); });
  defineClass(@"java/lang/Character", @"java/lang/Object", nil);
  method(@"java/lang/Character", @"charValue", @"()C", ^jvalue(AJObj* s, const jvalue* a) { jvalue r = {0}; r.c = [s.value unsignedShortValue]; return r; });
  (void)unbox;

  // Throwables. Message lives in fields["message"].
  defineClass(@"java/lang/Throwable", @"java/lang/Object", nil);
  for (NSString* c in @[ @"java/lang/Exception", @"java/lang/Error" ]) defineClass(c, @"java/lang/Throwable", nil);
  for (NSString* c in @[ @"java/lang/RuntimeException", @"java/io/IOException" ]) defineClass(c, @"java/lang/Exception", nil);
  for (NSString* c in @[ @"java/lang/UnsupportedOperationException", @"java/lang/IllegalArgumentException",
                         @"java/lang/IllegalStateException", @"java/lang/NullPointerException",
                         @"java/lang/ArrayIndexOutOfBoundsException", @"java/lang/ClassCastException" ])
    defineClass(c, @"java/lang/RuntimeException", nil);
  for (NSString* c in @[ @"java/lang/NoSuchMethodError", @"java/lang/NoSuchFieldError", @"java/lang/NoClassDefFoundError" ])
    defineClass(c, @"java/lang/Error", nil);
  AJImpl ctor = ^jvalue(AJObj* s, const jvalue* a) {
    s.fields = [@{@"message" : nsstr(a ? a[0].l : NULL) ?: @""} mutableCopy];
    return NONE();
  };
  method(@"java/lang/Throwable", @"<init>", @"(Ljava/lang/String;)V", ctor);
  method(@"java/lang/Throwable", @"<init>", @"()V", ^jvalue(AJObj* s, const jvalue* a) { return NONE(); });
  method(@"java/lang/Throwable", @"<init>", @"(Ljava/lang/String;Ljava/lang/Throwable;)V", ctor);
  method(@"java/lang/Throwable", @"getMessage", @"()Ljava/lang/String;", ^jvalue(AJObj* s, const jvalue* a) {
    return L(jstr(s.fields[@"message"]));
  });
  method(@"java/lang/Throwable", @"toString", @"()Ljava/lang/String;", ^jvalue(AJObj* s, const jvalue* a) {
    NSString* n = [s.cls.name stringByReplacingOccurrencesOfString:@"/" withString:@"."];
    NSString* m = s.fields[@"message"];
    return L(jstr(m.length ? [NSString stringWithFormat:@"%@: %@", n, m] : n));
  });
  method(@"java/lang/Throwable", @"printStackTrace", @"(Ljava/io/PrintStream;)V", ^jvalue(AJObj* s, const jvalue* a) {
    return NONE();
  });
  defineClass(@"java/io/OutputStream", @"java/lang/Object", nil);
  defineClass(@"java/io/ByteArrayOutputStream", @"java/io/OutputStream", nil);
  method(@"java/io/ByteArrayOutputStream", @"toString", @"()Ljava/lang/String;", ^jvalue(AJObj* s, const jvalue* a) {
    return L(jstr(@"\tat <Denizen>"));
  });
  defineClass(@"java/io/PrintStream", @"java/io/OutputStream", nil);
  method(@"java/io/PrintStream", @"<init>", @"(Ljava/io/OutputStream;)V", ^jvalue(AJObj* s, const jvalue* a) { return NONE(); });
}

static void defineJavaUtil(void) {
  defineClass(@"java/lang/Iterable", @"java/lang/Object", nil);
  defineClass(@"java/util/Collection", @"java/lang/Object", @[ @"java/lang/Iterable" ]);
  defineClass(@"java/util/List", @"java/lang/Object", @[ @"java/util/Collection" ]);
  defineClass(@"java/util/Set", @"java/lang/Object", @[ @"java/util/Collection" ]);
  defineClass(@"java/util/AbstractList", @"java/lang/Object", @[ @"java/util/List" ]);
  defineClass(@"java/util/ArrayList", @"java/util/AbstractList", @[ @"java/util/List" ]);
  defineClass(@"java/util/HashSet", @"java/lang/Object", @[ @"java/util/Set" ]);
  defineClass(@"java/util/Iterator", @"java/lang/Object", nil);
  defineClass(@"java/util/Map", @"java/lang/Object", nil);
  defineClass(@"java/util/AbstractMap", @"java/lang/Object", @[ @"java/util/Map" ]);
  defineClass(@"java/util/HashMap", @"java/util/AbstractMap", @[ @"java/util/Map" ]);
  defineClass(@"java/util/LinkedHashMap", @"java/util/HashMap", nil);
  defineClass(@"java/util/Map$Entry", @"java/lang/Object", nil);

  // Lists (ArrayList and any List) over NSMutableArray of AJObj/NSNull.
  AJImpl listInit = ^jvalue(AJObj* s, const jvalue* a) { s.value = [NSMutableArray array]; return NONE(); };
  method(@"java/util/ArrayList", @"<init>", @"()V", listInit);
  method(@"java/util/ArrayList", @"<init>", @"(I)V", listInit);
  method(@"java/util/List", @"size", @"()I", ^jvalue(AJObj* s, const jvalue* a) { return I((jint)[s.value count]); });
  method(@"java/util/Collection", @"size", @"()I", ^jvalue(AJObj* s, const jvalue* a) { return I((jint)[s.value count]); });
  method(@"java/util/List", @"get", @"(I)Ljava/lang/Object;", ^jvalue(AJObj* s, const jvalue* a) {
    NSArray* v = s.value;
    if (a[0].i < 0 || (NSUInteger)a[0].i >= v.count) {
      throwNew(@"java/lang/ArrayIndexOutOfBoundsException", @(a[0].i).stringValue);
      return NONE();
    }
    id x = v[a[0].i];
    return x == [NSNull null] ? NONE() : L(x);
  });
  AJImpl add = ^jvalue(AJObj* s, const jvalue* a) {
    if (!s.value) s.value = [NSMutableArray array];
    [s.value addObject:obj(a[0].l) ?: [NSNull null]];
    return Z(YES);
  };
  method(@"java/util/List", @"add", @"(Ljava/lang/Object;)Z", add);
  method(@"java/util/Collection", @"add", @"(Ljava/lang/Object;)Z", add);
  AJImpl iterator = ^jvalue(AJObj* s, const jvalue* a) {
    AJObj* it = newObj(@"java/util/Iterator", [s.value isKindOfClass:[NSDictionary class]] ? [s.value allValues] : [s.value copy]);
    it.fields = [@{@"i" : @0} mutableCopy];
    return L(it);
  };
  method(@"java/lang/Iterable", @"iterator", @"()Ljava/util/Iterator;", iterator);
  method(@"java/util/Iterator", @"hasNext", @"()Z", ^jvalue(AJObj* s, const jvalue* a) {
    return Z([s.fields[@"i"] integerValue] < (NSInteger)[s.value count]);
  });
  method(@"java/util/Iterator", @"next", @"()Ljava/lang/Object;", ^jvalue(AJObj* s, const jvalue* a) {
    NSInteger i = [s.fields[@"i"] integerValue];
    s.fields[@"i"] = @(i + 1);
    id x = i < (NSInteger)[s.value count] ? s.value[i] : [NSNull null];
    return x == [NSNull null] ? NONE() : L(x);
  });

  // Maps over NSMutableDictionary keyed by value; Entry objects carry both.
  AJImpl mapInit = ^jvalue(AJObj* s, const jvalue* a) { s.value = [NSMutableDictionary dictionary]; return NONE(); };
  method(@"java/util/HashMap", @"<init>", @"()V", mapInit);
  method(@"java/util/HashMap", @"<init>", @"(I)V", mapInit);
  method(@"java/util/Map", @"size", @"()I", ^jvalue(AJObj* s, const jvalue* a) { return I((jint)[s.value count]); });
  method(@"java/util/Map", @"put", @"(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", ^jvalue(AJObj* s, const jvalue* a) {
    if (!s.value) s.value = [NSMutableDictionary dictionary];
    if (!s.fields) s.fields = [NSMutableDictionary dictionary];
    id k = mapKey(a[0].l);
    id old = s.value[k];
    s.value[k] = obj(a[1].l) ?: [NSNull null];
    s.fields[[NSString stringWithFormat:@"key:%@", k]] = obj(a[0].l) ?: [NSNull null];
    return (old && old != [NSNull null]) ? L(old) : NONE();
  });
  method(@"java/util/Map", @"get", @"(Ljava/lang/Object;)Ljava/lang/Object;", ^jvalue(AJObj* s, const jvalue* a) {
    id x = s.value[mapKey(a[0].l)];
    return (x && x != [NSNull null]) ? L(x) : NONE();
  });
  method(@"java/util/Map", @"containsKey", @"(Ljava/lang/Object;)Z", ^jvalue(AJObj* s, const jvalue* a) {
    return Z(s.value[mapKey(a[0].l)] != nil);
  });
  AJImpl entrySet = ^jvalue(AJObj* s, const jvalue* a) {
    NSMutableArray* entries = [NSMutableArray array];
    [s.value enumerateKeysAndObjectsUsingBlock:^(id k, id v, BOOL* stop) {
      AJObj* keyObj = s.fields[[NSString stringWithFormat:@"key:%@", k]];
      if (!keyObj || (id)keyObj == [NSNull null]) keyObj = [k isKindOfClass:[NSString class]] ? jstr(k) : toJava(k);
      AJObj* e = newObj(@"java/util/Map$Entry", nil);
      e.fields = [@{@"k" : keyObj ?: [NSNull null], @"v" : v} mutableCopy];
      [entries addObject:e];
    }];
    return L(newObj(@"java/util/HashSet", entries));
  };
  method(@"java/util/Map", @"entrySet", @"()Ljava/util/Set;", entrySet);
  method(@"java/util/Map", @"keySet", @"()Ljava/util/Set;", ^jvalue(AJObj* s, const jvalue* a) {
    NSMutableArray* keys = [NSMutableArray array];
    for (id k in s.value) {
      AJObj* keyObj = s.fields[[NSString stringWithFormat:@"key:%@", k]];
      [keys addObject:(keyObj && (id)keyObj != [NSNull null]) ? keyObj : toJava(k)];
    }
    return L(newObj(@"java/util/HashSet", keys));
  });
  method(@"java/util/Map$Entry", @"getKey", @"()Ljava/lang/Object;", ^jvalue(AJObj* s, const jvalue* a) {
    id k = s.fields[@"k"];
    return k == [NSNull null] ? NONE() : L(k);
  });
  method(@"java/util/Map$Entry", @"getValue", @"()Ljava/lang/Object;", ^jvalue(AJObj* s, const jvalue* a) {
    id v = s.fields[@"v"];
    return v == [NSNull null] ? NONE() : L(v);
  });
}

static void defineKotlin(void) {
  defineClass(@"kotlin/Unit", @"java/lang/Object", nil);
  findClass(@"kotlin/Unit").staticFields[@"INSTANCE"] = newObj(@"kotlin/Unit", nil);
  defineClass(@"kotlin/coroutines/intrinsics/CoroutineSingletons", @"java/lang/Object", nil);
  AJObj* suspended = newObj(@"kotlin/coroutines/intrinsics/CoroutineSingletons", nil);
  findClass(@"kotlin/coroutines/intrinsics/CoroutineSingletons").staticFields[@"COROUTINE_SUSPENDED"] = suspended;
  staticMethod(@"kotlin/coroutines/intrinsics/IntrinsicsKt", @"getCOROUTINE_SUSPENDED", @"()Ljava/lang/Object;",
               ^jvalue(AJObj* s, const jvalue* a) { return L(suspended); });
  defineClass(@"kotlin/coroutines/Continuation", @"java/lang/Object", nil);
  defineClass(@"com/github/dart_lang/jni/PortContinuation", @"java/lang/Object", @[ @"kotlin/coroutines/Continuation" ]);
  method(@"com/github/dart_lang/jni/PortContinuation", @"<init>", @"(J)V", ^jvalue(AJObj* s, const jvalue* a) {
    s.fields = [@{@"port" : @(a[0].j)} mutableCopy];
    return NONE();
  });
}

#pragma mark - Android

static AJObj* gContext;

static AJObj* file(NSString* path) {
  [NSFileManager.defaultManager createDirectoryAtPath:path withIntermediateDirectories:YES attributes:nil error:nil];
  return newObj(@"java/io/File", path);
}

static NSString* dataPath(NSString* sub) { return [gDataDir stringByAppendingPathComponent:sub]; }

static void defineAndroid(void) {
  defineClass(@"java/io/File", @"java/lang/Object", nil);
  method(@"java/io/File", @"<init>", @"(Ljava/lang/String;)V", ^jvalue(AJObj* s, const jvalue* a) { s.value = nsstr(a[0].l); return NONE(); });
  method(@"java/io/File", @"<init>", @"(Ljava/io/File;Ljava/lang/String;)V", ^jvalue(AJObj* s, const jvalue* a) {
    s.value = [obj(a[0].l).value stringByAppendingPathComponent:nsstr(a[1].l)];
    return NONE();
  });
  for (NSString* n in @[ @"getPath", @"getAbsolutePath", @"getCanonicalPath", @"toString" ]) {
    method(@"java/io/File", n, @"()Ljava/lang/String;", ^jvalue(AJObj* s, const jvalue* a) { return L(jstr(s.value)); });
  }
  method(@"java/io/File", @"exists", @"()Z", ^jvalue(AJObj* s, const jvalue* a) {
    return Z([NSFileManager.defaultManager fileExistsAtPath:s.value]);
  });
  method(@"java/io/File", @"mkdirs", @"()Z", ^jvalue(AJObj* s, const jvalue* a) {
    return Z([NSFileManager.defaultManager createDirectoryAtPath:s.value withIntermediateDirectories:YES attributes:nil error:nil]);
  });

  defineClass(@"android/content/Context", @"java/lang/Object", nil);
  defineClass(@"android/content/ContextWrapper", @"android/content/Context", nil);
  defineClass(@"android/app/Application", @"android/content/ContextWrapper", nil);
  gContext = newObj(@"android/app/Application", nil);
  [gKeepAlive addObject:gContext];
  NSString* C = @"android/content/Context";
  NSDictionary* dirs = @{
    @"getFilesDir" : @"files", @"getCacheDir" : @"cache", @"getCodeCacheDir" : @"code_cache",
    @"getNoBackupFilesDir" : @"no_backup", @"getDataDir" : @"", @"getExternalCacheDir" : @"external/cache",
    @"getObbDir" : @"external/obb",
  };
  [dirs enumerateKeysAndObjectsUsingBlock:^(NSString* m, NSString* sub, BOOL* stop) {
    method(C, m, @"()Ljava/io/File;", ^jvalue(AJObj* s, const jvalue* a) { return L(file(sub.length ? dataPath(sub) : gDataDir)); });
  }];
  method(C, @"getExternalFilesDir", @"(Ljava/lang/String;)Ljava/io/File;", ^jvalue(AJObj* s, const jvalue* a) {
    NSString* type = nsstr(a[0].l);
    return L(file(dataPath(type.length ? [@"external/files" stringByAppendingPathComponent:type] : @"external/files")));
  });
  method(C, @"getExternalFilesDirs", @"(Ljava/lang/String;)[Ljava/io/File;", ^jvalue(AJObj* s, const jvalue* a) {
    NSString* type = nsstr(a[0].l);
    AJObj* f = file(dataPath(type.length ? [@"external/files" stringByAppendingPathComponent:type] : @"external/files"));
    return L(newObj(@"[Ljava/io/File;", [@[ f ] mutableCopy]));
  });
  method(C, @"getExternalCacheDirs", @"()[Ljava/io/File;", ^jvalue(AJObj* s, const jvalue* a) {
    return L(newObj(@"[Ljava/io/File;", [@[ file(dataPath(@"external/cache")) ] mutableCopy]));
  });
  method(C, @"getExternalMediaDirs", @"()[Ljava/io/File;", ^jvalue(AJObj* s, const jvalue* a) {
    return L(newObj(@"[Ljava/io/File;", [@[ file(dataPath(@"external/media")) ] mutableCopy]));
  });
  method(C, @"getDir", @"(Ljava/lang/String;I)Ljava/io/File;", ^jvalue(AJObj* s, const jvalue* a) {
    return L(file(dataPath([@"app_" stringByAppendingString:nsstr(a[0].l) ?: @"dir"])));
  });
  method(C, @"getPackageName", @"()Ljava/lang/String;", ^jvalue(AJObj* s, const jvalue* a) { return L(jstr(gPackage)); });
  method(C, @"getApplicationContext", @"()Landroid/content/Context;", ^jvalue(AJObj* s, const jvalue* a) { return L(gContext); });

  defineClass(@"android/os/Environment", @"java/lang/Object", nil);
  staticMethod(@"android/os/Environment", @"getExternalStorageDirectory", @"()Ljava/io/File;", ^jvalue(AJObj* s, const jvalue* a) {
    return L(file(dataPath(@"external")));
  });
  staticMethod(@"android/os/Environment", @"getExternalStoragePublicDirectory", @"(Ljava/lang/String;)Ljava/io/File;",
               ^jvalue(AJObj* s, const jvalue* a) {
                 NSString* t = nsstr(a[0].l);
                 // Map the well-known public folders onto the Mac's.
                 NSDictionary* mac = @{
                   @"Download" : @"Downloads", @"Documents" : @"Documents", @"Pictures" : @"Pictures",
                   @"Movies" : @"Movies", @"Music" : @"Music", @"DCIM" : @"Pictures",
                 };
                 NSString* home = NSHomeDirectory();
                 return L(newObj(@"java/io/File", mac[t] ? [home stringByAppendingPathComponent:mac[t]]
                                                         : dataPath([@"external" stringByAppendingPathComponent:t ?: @""])));
               });
  for (NSString* d in @[ @"Music", @"Podcasts", @"Ringtones", @"Alarms", @"Notifications", @"Pictures", @"Movies",
                         @"Download", @"DCIM", @"Documents", @"Recordings", @"Audiobooks", @"Screenshots" ]) {
    NSString* field = [@"DIRECTORY_" stringByAppendingString:d.uppercaseString];
    findClass(@"android/os/Environment").staticFields[field] = jstr(d);
  }
  findClass(@"android/os/Environment").staticFields[@"DIRECTORY_DOWNLOADS"] = jstr(@"Download");

  // jni_flutter: how jnigen plugins get the Application context.
  staticMethod(@"com/github/dart_lang/jni_flutter/JniFlutterPlugin", @"getApplicationContext", @"()Landroid/content/Context;",
               ^jvalue(AJObj* s, const jvalue* a) { return L(gContext); });
  staticMethod(@"com/github/dart_lang/jni_flutter/JniFlutterPlugin", @"getActivity", @"(J)Landroid/app/Activity;",
               ^jvalue(AJObj* s, const jvalue* a) { return NONE(); });
}

#pragma mark - pigeon over JNI

// Pigeon "native interop" Kotlin classes: <Api>Registrar.pigeonResolveInstance
// returns an API object whose methods are the same as the message-channel
// API. We answer them through the host's channel handlers
// (denizen_pigeon_invoke, exported by denizen-host).
typedef CFTypeRef (*PigeonInvokeFn)(CFStringRef channel, CFArrayRef args, CFStringRef* errorCode, CFStringRef* errorMessage);

static NSDictionary<NSString*, NSString*>* gPigeonPackages;

static NSString* pigeonChannelFor(NSString* registrarClass, NSString* method) {
  NSString* pkgPath = [registrarClass stringByDeletingLastPathComponent];
  NSString* api = [[registrarClass lastPathComponent] stringByReplacingOccurrencesOfString:@"Registrar" withString:@""];
  NSString* dartPkg = gPigeonPackages[pkgPath];
  if (!dartPkg) return nil;
  return [NSString stringWithFormat:@"dev.flutter.pigeon.%@.%@.%@", dartPkg, api, method];
}

static void definePigeonRegistrar(AJClass* registrar) {
  NSString* name = registrar.name;
  staticMethod(name, @"pigeonResolveInstance",
               [NSString stringWithFormat:@"(JJLjava/lang/String;)L%@;", name], ^jvalue(AJObj* s, const jvalue* a) {
                 AJObj* api = newObj(name, nil);
                 api.fields = [@{@"engineKey" : @(a[0].j)} mutableCopy];
                 return L(api);
               });
  staticMethod(name, @"pigeonEngineKeyOf", [NSString stringWithFormat:@"(L%@;)J", name], ^jvalue(AJObj* s, const jvalue* a) {
    return J([obj(a[0].l).fields[@"engineKey"] longLongValue]);
  });
  // Newer pigeon: `Registrar().getInstance(channelSuffix)` hands back the API object.
  method(name, @"<init>", @"()V", ^jvalue(AJObj* s, const jvalue* a) { return NONE(); });
  method(name, @"getInstance", [NSString stringWithFormat:@"(Ljava/lang/String;)L%@;", name], ^jvalue(AJObj* s, const jvalue* a) {
    AJObj* api = newObj(name, nil);
    NSString* suffix = fromJava(obj(a[0].l));
    api.fields = [@{@"suffix" : [suffix isKindOfClass:[NSString class]] ? suffix : @""} mutableCopy];
    return L(api);
  });
  registrar.fallback = ^jvalue(AJObj* self, NSString* methodName, NSString* sig, const jvalue* args) {
    NSString* channel = pigeonChannelFor(name, methodName);
    NSString* suffix = self.fields[@"suffix"];
    if (channel && [suffix isKindOfClass:[NSString class]] && suffix.length)
      channel = [channel stringByAppendingFormat:@".%@", suffix];
    PigeonInvokeFn invokeFn = (PigeonInvokeFn)dlsym(RTLD_DEFAULT, "denizen_pigeon_invoke");
    CFTypeRef (*decodeFn)(CFDataRef) = dlsym(RTLD_DEFAULT, "denizen_standard_decode");
    CFDataRef (*encodeFn)(CFTypeRef) = dlsym(RTLD_DEFAULT, "denizen_standard_encode");
    if (!channel || !invokeFn) {
      throwNew(@"java/lang/UnsupportedOperationException", [NSString stringWithFormat:@"%@.%@ has no host handler", name, methodName]);
      return NONE();
    }
    // Arguments: every object param except a trailing Continuation.
    NSString* types = paramTypes(sig);
    BOOL suspends = [sig containsString:@"Lkotlin/coroutines/Continuation;)"];
    NSUInteger count = types.length - (suspends ? 1 : 0);
    NSMutableArray* dartArgs = [NSMutableArray array];
    for (NSUInteger i = 0; i < count; i++) {
      unichar t = [types characterAtIndex:i];
      switch (t) {
        case 'Z': [dartArgs addObject:@(args[i].z != 0)]; break;
        case 'J': [dartArgs addObject:@(args[i].j)]; break;
        case 'I': [dartArgs addObject:@(args[i].i)]; break;
        case 'D': [dartArgs addObject:@(args[i].d)]; break;
        default: {
          AJObj* a = obj(args[i].l);
          // Complex values arrive as byte[] holding the standard-codec
          // encoding; an encoded list is a group of arguments.
          if ([a.cls.name isEqualToString:@"[B"] && decodeFn) {
            id v = (__bridge_transfer id)decodeFn((__bridge CFDataRef)a.value);
            if ([v isKindOfClass:[NSArray class]]) [dartArgs addObjectsFromArray:v];
            else [dartArgs addObject:v ?: [NSNull null]];
          } else {
            [dartArgs addObject:fromJava(a)];
          }
          break;
        }
      }
    }
    CFStringRef code = NULL, message = NULL;
    CFTypeRef result = invokeFn((__bridge CFStringRef)channel, (__bridge CFArrayRef)dartArgs, &code, &message);
    if (code) {
      NSString* errClass = [[name stringByDeletingLastPathComponent] stringByAppendingPathComponent:@"FlutterError"];
      AJObj* err = newObj(errClass, nil);
      err.fields = [@{@"message" : (__bridge_transfer NSString*)message ?: @"", @"code" : (__bridge_transfer NSString*)code} mutableCopy];
      if (!findClass(errClass).parent || findClass(errClass).parent == findClass(@"java/lang/Object"))
        findClass(errClass).parent = findClass(@"java/lang/RuntimeException");
      method(errClass, @"getCode", @"()Ljava/lang/String;", ^jvalue(AJObj* s, const jvalue* a) { return L(jstr(s.fields[@"code"])); });
      method(errClass, @"getDetails", @"()Ljava/lang/Object;", ^jvalue(AJObj* s, const jvalue* a) { return NONE(); });
      if (gPending) unref(gPending);
      gPending = (jthrowable)ref(err);
      return NONE();
    }
    id value = (__bridge_transfer id)result;
    unichar ret = [sig characterAtIndex:[sig rangeOfString:@")"].location + 1];
    switch (ret) {
      case 'V': return NONE();
      case 'Z': return Z([value boolValue]);
      case 'J': return J([value longLongValue]);
      case 'I': return I([value intValue]);
      case 'D': return D([value doubleValue]);
      default:
        // A suspend function that returns Unit hands back kotlin.Unit.
        if (suspends && (!value || value == [NSNull null]) && [sig hasSuffix:@")Ljava/lang/Object;"])
          return L(findClass(@"kotlin/Unit").staticFields[@"INSTANCE"]);
        // Older pigeon takes collections back as an encoded byte[], like its buffers; newer
        // pigeon (API objects from getInstance, which carry a suffix) takes java.util ones.
        if (encodeFn && !self.fields[@"suffix"] &&([value isKindOfClass:[NSDictionary class]] || [value isKindOfClass:[NSArray class]])) {
          NSData* d = (__bridge_transfer NSData*)encodeFn((__bridge CFTypeRef)value);
          return L(newObj(@"[B", [d mutableCopy]));
        }
        return L(toJava(value));
    }
  };
}

/// FindClass hook: registrar classes get pigeon behavior the first time
/// they are looked up.
static AJClass* (*gBaseFind)(NSString*);
/// Pigeon data classes (e.g. SharedPreferencesPigeonOptions): the constructor's arguments
/// are kept as a list, which is what the message-channel codec hands the host for them.
static void definePigeonDataClass(AJClass* c) {
  c.fallback = ^jvalue(AJObj* self, NSString* methodName, NSString* sig, const jvalue* args) {
    if (![methodName isEqualToString:@"<init>"]) {
      throwNew(@"java/lang/NoSuchMethodError", [NSString stringWithFormat:@"%@.%@%@ is not available on Denizen", c.name, methodName, sig]);
      return NONE();
    }
    NSString* types = paramTypes(sig);
    NSMutableArray* list = [NSMutableArray array];
    for (NSUInteger i = 0; i < types.length; i++) {
      switch ([types characterAtIndex:i]) {
        case 'Z': [list addObject:@(args[i].z != 0)]; break;
        case 'J': [list addObject:@(args[i].j)]; break;
        case 'I': [list addObject:@(args[i].i)]; break;
        case 'D': [list addObject:@(args[i].d)]; break;
        default: [list addObject:fromJava(obj(args[i].l))]; break;
      }
    }
    if (!self.fields) self.fields = [NSMutableDictionary dictionary];
    self.fields[@"pigeonArgs"] = list;
    return NONE();
  };
}

static AJClass* findWithPigeon(NSString* n) {
  AJClass* c = findClass(n);
  if (c.fallback) return c;
  if ([c.name hasSuffix:@"ApiRegistrar"]) definePigeonRegistrar(c);
  else if (gPigeonPackages[[c.name stringByDeletingLastPathComponent]] && ![c.name hasSuffix:@"FlutterError"])
    definePigeonDataClass(c);
  return c;
}
static jclass FindClassPigeon(JNIEnv* e, const char* name) { return (jclass)ref(findWithPigeon(@(name))); }

#pragma mark - entry


// Provided by dartjni.c (compiled alongside).
typedef struct {
  JavaVM* jvm;
  jobject classLoader;
  jmethodID loadClassMethod;
} DZJniContextHead;
extern void init(void);
extern void* GetJniContextPtr(void);

__attribute__((constructor)) static void denizenjni_start(void) {
  @autoreleasepool {
    gClasses = [NSMutableDictionary dictionary];
    gKeepAlive = [NSMutableArray array];
    gRefs = [NSMapTable strongToStrongObjectsMapTable];
    gDataDir = @(getenv("DENIZEN_DATA_DIR") ?: "/tmp/denizen-data");
    gPackage = @(getenv("DENIZEN_PACKAGE") ?: "app");
    gPigeonPackages = @{
      @"io/flutter/plugins/sharedpreferences" : @"shared_preferences_android",
      @"io/flutter/plugins/pathprovider" : @"path_provider_android",
      @"io/flutter/plugins/urllauncher" : @"url_launcher_android",
      @"io/flutter/plugins/localauth" : @"local_auth_android",
    };
    buildTables();
    gEnvTable.FindClass = FindClassPigeon;
    (void)gBaseFind;
    defineJavaLang();
    defineJavaUtil();
    defineKotlin();
    defineAndroid();

    DZJniContextHead* ctx = (DZJniContextHead*)GetJniContextPtr();
    ctx->jvm = &gVM;
    ctx->classLoader = ref(newObj(@"java/lang/ClassLoader", nil));
    init();
    extern void denizenjni_patch_global_env(void);
    denizenjni_patch_global_env();
    NSLog(@"[denizenjni] fake JVM ready (data %@)", gDataDir);
  }
}

// Android-only exports of libdartjni that the Dart side looks up.
__attribute__((visibility("default"))) jobject GetApplicationContext(void) { return ref(gContext); }
__attribute__((visibility("default"))) jobject GetCurrentActivity(void) { return NULL; }

// Desktop builds of libdartjni can spawn a JVM; "spawning" gives this one.
__attribute__((visibility("default"))) jint JNI_CreateJavaVM(JavaVM** vm, JNIEnv** env, void* args) {
  *vm = &gVM;
  *env = &gEnv;
  return JNI_OK;
}

/// For denizenjni_abi.c: the JNI signature behind a method id.
const char* denizenjni_method_sig(jmethodID mid) {
  AJMember* m = (AJMember*)mid;
  return m ? m->sig.UTF8String : NULL;
}
