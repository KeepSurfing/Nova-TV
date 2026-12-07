/*
 * Stand-in for the NDK's jni.h, for the host check of graph.c and cpu.c only (tools/accel-host). It has the few types
 * and array calls those two files use. It is never part of an APK.
 */
#ifndef NOVA_HOST_JNI_H
#define NOVA_HOST_JNI_H

#include <stddef.h>
#include <stdint.h>
#include <intrin.h>

typedef int32_t jint;
typedef int32_t jsize;
typedef float jfloat;
typedef signed char jbyte;
typedef void *jclass;

typedef struct { jsize length; void *data; } host_array;
typedef host_array *jarray, *jintArray, *jfloatArray, *jbyteArray;

struct host_env;
typedef const struct host_env *JNIEnv;
struct host_env {
    int (*ExceptionCheck)(JNIEnv *);
    jclass (*FindClass)(JNIEnv *, const char *);
    int (*ThrowNew)(JNIEnv *, jclass, const char *);
    jsize (*GetArrayLength)(JNIEnv *, jarray);
    void (*GetFloatArrayRegion)(JNIEnv *, jfloatArray, jsize, jsize, jfloat *);
    void (*GetIntArrayRegion)(JNIEnv *, jintArray, jsize, jsize, jint *);
    void (*GetByteArrayRegion)(JNIEnv *, jbyteArray, jsize, jsize, jbyte *);
};

/* MSVC has neither the attribute nor the GCC overflow builtin. */
#define __attribute__(x)
static __inline int host_mul_overflow(size_t a, size_t b, size_t *out) {
    if (b && a > SIZE_MAX / b) return 1;
    *out = a * b;
    return 0;
}
#define __builtin_mul_overflow(a, b, out) host_mul_overflow(a, b, out)

#endif
