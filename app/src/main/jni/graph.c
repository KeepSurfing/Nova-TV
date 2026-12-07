#include "graph.h"

#include <stdlib.h>
#include <string.h>

int checked_mul(size_t a, size_t b, size_t *out) { return !__builtin_mul_overflow(a, b, out); }

void nova_throw(JNIEnv *env, const char *message) {
    if ((*env)->ExceptionCheck(env)) return;
    jclass type = (*env)->FindClass(env, "java/lang/IllegalStateException");
    if (type) (*env)->ThrowNew(env, type, message);
}

void graph_free(nova_graph *g) {
    if (!g) return;
    free(g->weights);
    free(g->bias);
    free(g->scales);
    free(g->weight_scales);
    free(g->zeros);
    free(g->qbias);
    free(g->qweights);
    free(g);
}

/* One array of the expected length copied into a buffer of its own. A length of zero gives a one byte buffer. */
static void *copy(JNIEnv *env, jarray array, size_t length, size_t width, int type) {
    size_t bytes;
    if (!array || (size_t)(*env)->GetArrayLength(env, array) != length || !checked_mul(length, width, &bytes)) {
        nova_throw(env, "graph: array length");
        return NULL;
    }
    void *out = malloc(bytes ? bytes : 1);
    if (!out) {
        nova_throw(env, "graph: memory");
        return NULL;
    }
    if (length) {
        if (type == 'F') (*env)->GetFloatArrayRegion(env, (jfloatArray)array, 0, (jsize)length, out);
        else if (type == 'I') (*env)->GetIntArrayRegion(env, (jintArray)array, 0, (jsize)length, out);
        else (*env)->GetByteArrayRegion(env, (jbyteArray)array, 0, (jsize)length, out);
    }
    return out;
}

static int same_shape(const nova_shape *a, const nova_shape *b) { return a->h == b->h && a->w == b->w && a->c == b->c; }

/* Checks one operation against the shapes it names and gives it the length of its weights and bias. */
static int check_op(const nova_graph *g, nova_op *op) {
    if (op->kind < 0 || op->kind >= OP_KINDS) return 0;
    if (op->input < 0 || op->input >= g->tensors || op->output <= 0 || op->output >= g->tensors) return 0;
    if (op->output == op->input) return 0;
    const nova_shape *in = &g->shape[op->input], *out = &g->shape[op->output];
    op->weight_count = op->bias_count = 0;
    switch (op->kind) {
        case OP_CONV:
        case OP_DEPTHWISE:
            if (op->kernel < 1 || op->kernel > 7 || op->stride < 1 || op->stride > 4) return 0;
            if (out->h != (in->h + op->stride - 1) / op->stride || out->w != (in->w + op->stride - 1) / op->stride) return 0;
            if (op->kind == OP_DEPTHWISE && out->c != in->c) return 0;
            op->weight_count = (size_t)op->kernel * op->kernel * out->c * (op->kind == OP_CONV ? in->c : 1);
            op->bias_count = out->c;
            return 1;
        case OP_AVG_POOL:
            return op->kernel == 2 && op->stride == 2 && out->h == in->h / 2 && out->w == in->w / 2 && out->c == in->c;
        case OP_ADD:
            return op->other >= 0 && op->other < g->tensors && op->other != op->output &&
                   same_shape(in, &g->shape[op->other]) && same_shape(in, out);
        case OP_RELU:
            return same_shape(in, out);
        case OP_RESIZE:
            return out->h == in->h * 2 && out->w == in->w * 2 && out->c == in->c;
        default:
            return 0;
    }
}

nova_graph *graph_read(JNIEnv *env, jintArray shapes, jintArray ops, jfloatArray weights, jfloatArray bias,
                       jint precision, jfloatArray scales, jintArray zeros, jfloatArray weight_scales,
                       jbyteArray qweights, jintArray qbias) {
    if (!shapes || !ops || precision < PRECISION_FP32 || precision > PRECISION_INT8) {
        nova_throw(env, "graph: arguments");
        return NULL;
    }
    jsize shape_ints = (*env)->GetArrayLength(env, shapes), op_ints = (*env)->GetArrayLength(env, ops);
    if (shape_ints < 6 || shape_ints % 3 || shape_ints / 3 > MAX_TENSORS || op_ints < OP_FIELDS ||
        op_ints % OP_FIELDS || op_ints / OP_FIELDS > MAX_OPS) {
        nova_throw(env, "graph: counts");
        return NULL;
    }
    nova_graph *g = calloc(1, sizeof *g);
    if (!g) {
        nova_throw(env, "graph: memory");
        return NULL;
    }
    g->tensors = shape_ints / 3;
    g->ops = op_ints / OP_FIELDS;
    g->precision = precision;
    jint raw[MAX_OPS * OP_FIELDS > MAX_TENSORS * 3 ? MAX_OPS * OP_FIELDS : MAX_TENSORS * 3];
    (*env)->GetIntArrayRegion(env, shapes, 0, shape_ints, raw);
    for (int i = 0; i < g->tensors; i++) {
        nova_shape *s = &g->shape[i];
        s->h = raw[i * 3];
        s->w = raw[i * 3 + 1];
        s->c = raw[i * 3 + 2];
        if (s->h < 1 || s->h > MAX_DIM || s->w < 1 || s->w > MAX_DIM || s->c < 1 || s->c > MAX_DIM ||
            !checked_mul((size_t)s->h * s->w, s->c, &s->size) || s->size > MAX_ELEMENTS) {
            nova_throw(env, "graph: shape");
            goto fail;
        }
    }
    (*env)->GetIntArrayRegion(env, ops, 0, op_ints, raw);
    for (int i = 0; i < g->ops; i++) {
        const jint *f = &raw[i * OP_FIELDS];
        nova_op *op = &g->op[i];
        op->kind = f[0];
        op->input = f[1];
        op->other = f[2];
        op->output = f[3];
        op->kernel = f[4];
        op->stride = f[5];
        op->relu = f[6] != 0;
        if (!check_op(g, op)) {
            nova_throw(env, "graph: operation");
            goto fail;
        }
        op->weights = g->weight_total;
        op->bias = g->bias_total;
        g->weight_total += op->weight_count;
        g->bias_total += op->bias_count;
        if (g->weight_total > MAX_ELEMENTS || g->bias_total > MAX_ELEMENTS) {
            nova_throw(env, "graph: weights");
            goto fail;
        }
    }
    g->weights = copy(env, weights, g->weight_total, sizeof(float), 'F');
    if (!g->weights) goto fail;
    g->bias = copy(env, bias, g->bias_total, sizeof(float), 'F');
    if (!g->bias) goto fail;
    if (precision == PRECISION_INT8) {
        g->scales = copy(env, scales, g->tensors, sizeof(float), 'F');
        g->zeros = g->scales ? copy(env, zeros, g->tensors, sizeof(int32_t), 'I') : NULL;
        g->weight_scales = g->zeros ? copy(env, weight_scales, g->ops, sizeof(float), 'F') : NULL;
        g->qweights = g->weight_scales ? copy(env, qweights, g->weight_total, 1, 'B') : NULL;
        g->qbias = g->qweights ? copy(env, qbias, g->bias_total, sizeof(int32_t), 'I') : NULL;
        if (!g->qbias) goto fail;
        for (int i = 0; i < g->tensors; i++)
            if (!(g->scales[i] > 0.0f) || g->zeros[i] < -128 || g->zeros[i] > 127) {
                nova_throw(env, "graph: quantization");
                goto fail;
            }
    }
    return g;
fail:
    graph_free(g);
    return NULL;
}
