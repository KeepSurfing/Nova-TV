/* The JNI boundary of the Hardware Acceleration Lab. Loaded only in the lab's own process, on request. */
#include <stdlib.h>
#include <time.h>

#include "cpu.h"
#include "nnapi.h"

#define GRAPH_PARAMS                                                                                              \
    jintArray shapes, jintArray ops, jfloatArray weights, jfloatArray bias, jint precision, jfloatArray scales,   \
        jintArray zeros, jfloatArray weightScales, jbyteArray qweights, jintArray qbias
#define GRAPH_READ graph_read(env, shapes, ops, weights, bias, precision, scales, zeros, weightScales, qweights, qbias)
#define JNI(type, name) JNIEXPORT type JNICALL Java_dev_plume_accel_NovaNative_##name

/* A compiled graph with its staging buffers. */
typedef struct {
    nova_cpu *cpu;
    nova_nn *nn;
    float *in, *out;
    size_t in_count, out_count;
} handle_t;

static void release(handle_t *h) {
    if (!h) return;
    cpu_destroy(h->cpu);
    nn_destroy(h->nn);
    free(h->in);
    free(h->out);
    free(h);
}

static jlong wrap(JNIEnv *env, nova_cpu *cpu, nova_nn *nn) {
    handle_t *h = calloc(1, sizeof *h);
    if (!h) {
        cpu_destroy(cpu);
        nn_destroy(nn);
        nova_throw(env, "compile: memory");
        return 0;
    }
    h->cpu = cpu;
    h->nn = nn;
    h->in_count = cpu ? cpu_input_size(cpu) : nn_input_size(nn);
    h->out_count = cpu ? cpu_output_size(cpu) : nn_output_size(nn);
    h->in = malloc(h->in_count * sizeof(float));
    h->out = malloc(h->out_count * sizeof(float));
    if (!h->in || !h->out) {
        release(h);
        nova_throw(env, "compile: memory");
        return 0;
    }
    return (jlong)(intptr_t)h;
}

JNI(jstring, cpuKernels)(JNIEnv *env, jclass type) {
    (void)type;
    return (*env)->NewStringUTF(env, cpu_kernels());
}

JNI(jlong, cpuCompile)(JNIEnv *env, jclass type, GRAPH_PARAMS, jint threads) {
    (void)type;
    nova_graph *g = GRAPH_READ;
    if (!g) return 0;
    nova_cpu *cpu = cpu_create(g, threads);
    if (!cpu) {
        nova_throw(env, "compile: CPU");
        return 0;
    }
    return wrap(env, cpu, NULL);
}

JNI(jobjectArray, nnapiDevices)(JNIEnv *env, jclass type) {
    (void)type;
    return nn_devices(env);
}

JNI(jbooleanArray, nnapiSupported)(JNIEnv *env, jclass type, jstring device, GRAPH_PARAMS) {
    (void)type;
    const char *name = device ? (*env)->GetStringUTFChars(env, device, NULL) : NULL;
    if (!name) return NULL;
    nova_graph *g = GRAPH_READ;
    jbooleanArray out = g ? nn_supported(env, name, g) : NULL;
    (*env)->ReleaseStringUTFChars(env, device, name);
    return out;
}

JNI(jlong, nnapiCompile)(JNIEnv *env, jclass type, jstring device, GRAPH_PARAMS) {
    (void)type;
    const char *name = device ? (*env)->GetStringUTFChars(env, device, NULL) : NULL;
    if (!name) return 0;
    nova_graph *g = GRAPH_READ;
    nova_nn *nn = g ? nn_compile(env, name, g) : NULL;
    (*env)->ReleaseStringUTFChars(env, device, name);
    return nn ? wrap(env, NULL, nn) : 0;
}

/* times receives the whole run, the computation alone and the hardware time, in nanoseconds; -1 when unknown. */
JNI(void, run)(JNIEnv *env, jclass type, jlong handle, jfloatArray input, jfloatArray output, jlongArray times) {
    (void)type;
    handle_t *h = (handle_t *)(intptr_t)handle;
    if (!h || !input || !output || !times || (size_t)(*env)->GetArrayLength(env, input) != h->in_count ||
        (size_t)(*env)->GetArrayLength(env, output) != h->out_count || (*env)->GetArrayLength(env, times) != 3) {
        nova_throw(env, "execute: arguments");
        return;
    }
    struct timespec a, b;
    int64_t ns[3] = {0, -1, -1};
    clock_gettime(CLOCK_MONOTONIC, &a);
    (*env)->GetFloatArrayRegion(env, input, 0, (jsize)h->in_count, h->in);
    if (h->cpu)
        cpu_run(h->cpu, h->in, h->out);
    else if (!nn_run(env, h->nn, h->in, h->out, ns))
        return;
    (*env)->SetFloatArrayRegion(env, output, 0, (jsize)h->out_count, h->out);
    clock_gettime(CLOCK_MONOTONIC, &b);
    /* The whole run includes the copies across the JNI boundary, for every native backend alike. */
    ns[0] = (int64_t)(b.tv_sec - a.tv_sec) * 1000000000LL + (b.tv_nsec - a.tv_nsec);
    const jlong out[3] = {ns[0], ns[1], ns[2]};
    (*env)->SetLongArrayRegion(env, times, 0, 3, out);
}

JNI(void, destroy)(JNIEnv *env, jclass type, jlong handle) {
    (void)env;
    (void)type;
    release((handle_t *)(intptr_t)handle);
}
