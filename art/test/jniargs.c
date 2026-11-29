// Native half of test/JniArgs.java.
#include <jni.h>

JNIEXPORT jlong JNICALL Java_JniArgs_sumInts(JNIEnv* env, jclass c, jint a, jint b, jint d,
                                             jint e, jint f, jint g, jint h, jint i, jint j,
                                             jint k) {
  return (jlong)a + b + d + e + f + g + h + i + j + k;
}

JNIEXPORT jdouble JNICALL Java_JniArgs_sumDoubles(JNIEnv* env, jclass c, jdouble a, jdouble b,
                                                  jdouble d, jdouble e, jdouble f, jdouble g,
                                                  jdouble h, jdouble i, jdouble j, jdouble k) {
  return a + b + d + e + f + g + h + i + j + k;
}

JNIEXPORT jlong JNICALL Java_JniArgs_sumBytes(JNIEnv* env, jclass c, jbyte a, jbyte b, jbyte d,
                                              jbyte e, jbyte f, jbyte g, jbyte h, jbyte i,
                                              jbyte j, jbyte k) {
  return (jlong)a + b + d + e + f + g + h + i + j + k;
}

JNIEXPORT jlong JNICALL Java_JniArgs_mixed(JNIEnv* env, jclass c, jint a, jint b, jint d, jint e,
                                           jint f, jint g, jbyte h, jshort i, jint j, jlong k,
                                           jchar l, jboolean m) {
  return (jlong)a + b + d + e + f + g + h + i + j + k + l + (m ? 1 : 0);
}

JNIEXPORT jdouble JNICALL Java_JniArgs_mixedFloats(JNIEnv* env, jclass c, jfloat a, jfloat b,
                                                   jfloat d, jfloat e, jfloat f, jfloat g,
                                                   jfloat h, jfloat i, jfloat j, jdouble k,
                                                   jfloat l) {
  return (jdouble)a + b + d + e + f + g + h + i + j + k + l;
}
