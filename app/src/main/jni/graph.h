/* NOVA Hardware Acceleration Lab: the synthetic graph as the Java side packs it. GPLv3, like NOVA. */
#ifndef NOVA_GRAPH_H
#define NOVA_GRAPH_H

#include <jni.h>
#include <stddef.h>
#include <stdint.h>

#define NOVA_HIDDEN __attribute__((visibility("hidden")))

#define MAX_TENSORS 64
#define MAX_OPS 64
#define MAX_DIM 1024
/* Elements of one tensor: 4 MiB of floats at most. */
#define MAX_ELEMENTS (1u << 20)

enum { OP_CONV, OP_DEPTHWISE, OP_AVG_POOL, OP_ADD, OP_RELU, OP_RESIZE, OP_KINDS };
enum { PRECISION_FP32, PRECISION_FP16, PRECISION_INT8 };
#define OP_FIELDS 7

typedef struct { int h, w, c; size_t size; } nova_shape;

typedef struct {
    int kind, input, other, output, kernel, stride, relu;
    /* Offsets into the weights and bias, and their lengths. */
    size_t weights, weight_count, bias, bias_count;
} nova_op;

typedef struct {
    int tensors, ops, precision;
    nova_shape shape[MAX_TENSORS];
    nova_op op[MAX_OPS];
    float *weights, *bias;
    size_t weight_total, bias_total;
    /* INT8 only. */
    float *scales, *weight_scales;
    int32_t *zeros, *qbias;
    int8_t *qweights;
} nova_graph;

NOVA_HIDDEN int checked_mul(size_t a, size_t b, size_t *out);
NOVA_HIDDEN void nova_throw(JNIEnv *env, const char *message);

/* Copies and validates the arrays. Returns NULL with a pending Java exception when anything does not add up. */
NOVA_HIDDEN nova_graph *graph_read(JNIEnv *env, jintArray shapes, jintArray ops, jfloatArray weights,
                                   jfloatArray bias, jint precision, jfloatArray scales, jintArray zeros,
                                   jfloatArray weight_scales, jbyteArray qweights, jintArray qbias);
NOVA_HIDDEN void graph_free(nova_graph *g);

/* Padding before one axis, in the "same" convention of NNAPI. */
static inline int same_padding(int in, int kernel, int stride) {
    int out = (in + stride - 1) / stride;
    int total = (out - 1) * stride + kernel - in;
    return total > 0 ? total / 2 : 0;
}

/* Rounded half away from zero, as the Java reference does. */
static inline int round_away(float v) { return v >= 0.0f ? (int)(v + 0.5f) : (int)(v - 0.5f); }

static inline int clamp_int(int v, int low, int high) { return v < low ? low : v > high ? high : v; }

#endif
