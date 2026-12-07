/*
 * The optimized CPU path: NHWC kernels with NEON where the build has it, split by output rows between one to four
 * threads. FP32 and signed INT8. No fast-math: the results must stay comparable with the Java reference.
 * Cortex-A73 has no half-float arithmetic, so there is no FP16 path.
 */
#include "cpu.h"

#include <pthread.h>
#include <stdlib.h>
#include <string.h>

#if defined(__ARM_NEON)
#include <arm_neon.h>
#define NOVA_NEON 1
#else
#define NOVA_NEON 0
#endif

#define MAX_THREADS 4
/* Bytes of all the working tensors of one graph. */
#define MAX_ARENA (64u << 20)

typedef void (*row_job)(void *ctx, int from, int to);

typedef struct {
    pthread_t thread[MAX_THREADS - 1];
    pthread_mutex_t lock;
    pthread_cond_t start, done;
    row_job job;
    void *ctx;
    int rows, workers, pending, stop;
    unsigned generation;
} pool_t;

typedef struct {
    pool_t *pool;
    int index;
} worker_arg;

struct nova_cpu {
    nova_graph *g;
    void *tensor[MAX_TENSORS];
    /* Convolution weights laid out [ky][kx][in][out], so that the output channels are contiguous. */
    void *packed[MAX_OPS];
    pool_t pool;
    worker_arg arg[MAX_THREADS - 1];
    int threads;
};

const char *cpu_kernels(void) { return NOVA_NEON ? "neon" : "scalar"; }

static void *work(void *raw) {
    worker_arg *a = raw;
    pool_t *p = a->pool;
    unsigned seen = 0;
    pthread_mutex_lock(&p->lock);
    for (;;) {
        while (p->generation == seen && !p->stop) pthread_cond_wait(&p->start, &p->lock);
        if (p->stop) break;
        seen = p->generation;
        row_job job = p->job;
        void *ctx = p->ctx;
        int parts = p->workers + 1, rows = p->rows;
        pthread_mutex_unlock(&p->lock);
        job(ctx, rows * a->index / parts, rows * (a->index + 1) / parts);
        pthread_mutex_lock(&p->lock);
        if (--p->pending == 0) pthread_cond_signal(&p->done);
    }
    pthread_mutex_unlock(&p->lock);
    return NULL;
}

static void run_rows(pool_t *p, int rows, row_job job, void *ctx) {
    if (!p->workers) {
        job(ctx, 0, rows);
        return;
    }
    pthread_mutex_lock(&p->lock);
    p->job = job;
    p->ctx = ctx;
    p->rows = rows;
    p->pending = p->workers;
    p->generation++;
    pthread_cond_broadcast(&p->start);
    pthread_mutex_unlock(&p->lock);
    job(ctx, 0, rows / (p->workers + 1));
    pthread_mutex_lock(&p->lock);
    while (p->pending) pthread_cond_wait(&p->done, &p->lock);
    pthread_mutex_unlock(&p->lock);
}

typedef struct {
    const nova_cpu *cpu;
    const nova_op *op;
    int index;
} op_ctx;

/* ---- FP32 ---- */

static void conv_pixel_f(const float *in, const nova_shape *s, const float *w, const float *bias, float *out,
                         int oc, int k, int y0, int x0, int ky0, int ky1, int kx0, int kx1, int relu) {
    const int ic = s->c;
    int o = 0;
#if NOVA_NEON
    if (oc == 1) {
        float sum = bias[0];
        float32x4_t acc = vdupq_n_f32(0.0f);
        for (int ky = ky0; ky < ky1; ky++)
            for (int kx = kx0; kx < kx1; kx++) {
                const float *x = in + ((size_t)(y0 + ky) * s->w + (x0 + kx)) * ic;
                const float *wp = w + (size_t)(ky * k + kx) * ic;
                int c = 0;
                for (; c + 4 <= ic; c += 4) acc = vmlaq_f32(acc, vld1q_f32(x + c), vld1q_f32(wp + c));
                for (; c < ic; c++) sum += x[c] * wp[c];
            }
        float32x2_t half = vadd_f32(vget_low_f32(acc), vget_high_f32(acc));
        sum += vget_lane_f32(vpadd_f32(half, half), 0);
        out[0] = relu && sum < 0.0f ? 0.0f : sum;
        return;
    }
    for (; o + 8 <= oc; o += 8) {
        float32x4_t a = vld1q_f32(bias + o), b = vld1q_f32(bias + o + 4);
        for (int ky = ky0; ky < ky1; ky++)
            for (int kx = kx0; kx < kx1; kx++) {
                const float *x = in + ((size_t)(y0 + ky) * s->w + (x0 + kx)) * ic;
                const float *wp = w + (size_t)(ky * k + kx) * ic * oc + o;
                for (int c = 0; c < ic; c++, wp += oc) {
                    a = vmlaq_n_f32(a, vld1q_f32(wp), x[c]);
                    b = vmlaq_n_f32(b, vld1q_f32(wp + 4), x[c]);
                }
            }
        if (relu) {
            a = vmaxq_f32(a, vdupq_n_f32(0.0f));
            b = vmaxq_f32(b, vdupq_n_f32(0.0f));
        }
        vst1q_f32(out + o, a);
        vst1q_f32(out + o + 4, b);
    }
    for (; o + 4 <= oc; o += 4) {
        float32x4_t a = vld1q_f32(bias + o);
        for (int ky = ky0; ky < ky1; ky++)
            for (int kx = kx0; kx < kx1; kx++) {
                const float *x = in + ((size_t)(y0 + ky) * s->w + (x0 + kx)) * ic;
                const float *wp = w + (size_t)(ky * k + kx) * ic * oc + o;
                for (int c = 0; c < ic; c++, wp += oc) a = vmlaq_n_f32(a, vld1q_f32(wp), x[c]);
            }
        if (relu) a = vmaxq_f32(a, vdupq_n_f32(0.0f));
        vst1q_f32(out + o, a);
    }
#endif
    for (; o < oc; o++) {
        float sum = bias[o];
        for (int ky = ky0; ky < ky1; ky++)
            for (int kx = kx0; kx < kx1; kx++) {
                const float *x = in + ((size_t)(y0 + ky) * s->w + (x0 + kx)) * ic;
                const float *wp = w + (size_t)(ky * k + kx) * ic * oc + o;
                for (int c = 0; c < ic; c++, wp += oc) sum += x[c] * *wp;
            }
        out[o] = relu && sum < 0.0f ? 0.0f : sum;
    }
}

static void depthwise_pixel_f(const float *in, const nova_shape *s, const float *w, const float *bias, float *out,
                              int k, int y0, int x0, int ky0, int ky1, int kx0, int kx1, int relu) {
    const int channels = s->c;
    int c = 0;
#if NOVA_NEON
    for (; c + 4 <= channels; c += 4) {
        float32x4_t a = vld1q_f32(bias + c);
        for (int ky = ky0; ky < ky1; ky++)
            for (int kx = kx0; kx < kx1; kx++)
                a = vmlaq_f32(a, vld1q_f32(in + ((size_t)(y0 + ky) * s->w + (x0 + kx)) * channels + c),
                              vld1q_f32(w + (size_t)(ky * k + kx) * channels + c));
        if (relu) a = vmaxq_f32(a, vdupq_n_f32(0.0f));
        vst1q_f32(out + c, a);
    }
#endif
    for (; c < channels; c++) {
        float sum = bias[c];
        for (int ky = ky0; ky < ky1; ky++)
            for (int kx = kx0; kx < kx1; kx++)
                sum += in[((size_t)(y0 + ky) * s->w + (x0 + kx)) * channels + c] * w[(size_t)(ky * k + kx) * channels + c];
        out[c] = relu && sum < 0.0f ? 0.0f : sum;
    }
}

/* ---- INT8 ---- */

typedef struct {
    float multiplier;
    int zero, floor;
} requant;

static inline int8_t requantize(int32_t sum, requant r) {
    return (int8_t)clamp_int(round_away((float)sum * r.multiplier) + r.zero, r.floor, 127);
}

#if NOVA_NEON
static inline int32x4_t requantize4(int32x4_t sum, requant r) {
    float32x4_t v = vmulq_n_f32(vcvtq_f32_s32(sum), r.multiplier);
    /* Half away from zero: add 0.5 with the sign of the value, then truncate. */
    float32x4_t half = vbslq_f32(vdupq_n_u32(0x80000000u), v, vdupq_n_f32(0.5f));
    int32x4_t out = vaddq_s32(vcvtq_s32_f32(vaddq_f32(v, half)), vdupq_n_s32(r.zero));
    return vminq_s32(vmaxq_s32(out, vdupq_n_s32(r.floor)), vdupq_n_s32(127));
}
#endif

static void conv_pixel_q(const int8_t *in, const nova_shape *s, const int8_t *w, const int32_t *bias, int8_t *out,
                         int oc, int k, int y0, int x0, int ky0, int ky1, int kx0, int kx1, int in_zero, requant r) {
    const int ic = s->c;
    int o = 0;
#if NOVA_NEON
    for (; o + 8 <= oc; o += 8) {
        int32x4_t a = vld1q_s32(bias + o), b = vld1q_s32(bias + o + 4);
        for (int ky = ky0; ky < ky1; ky++)
            for (int kx = kx0; kx < kx1; kx++) {
                const int8_t *x = in + ((size_t)(y0 + ky) * s->w + (x0 + kx)) * ic;
                const int8_t *wp = w + (size_t)(ky * k + kx) * ic * oc + o;
                for (int c = 0; c < ic; c++, wp += oc) {
                    const int16_t v = (int16_t)(x[c] - in_zero);
                    const int16x8_t wide = vmovl_s8(vld1_s8(wp));
                    a = vmlal_n_s16(a, vget_low_s16(wide), v);
                    b = vmlal_n_s16(b, vget_high_s16(wide), v);
                }
            }
        const int16x8_t narrow = vcombine_s16(vmovn_s32(requantize4(a, r)), vmovn_s32(requantize4(b, r)));
        vst1_s8(out + o, vmovn_s16(narrow));
    }
#endif
    for (; o < oc; o++) {
        int32_t sum = bias[o];
        for (int ky = ky0; ky < ky1; ky++)
            for (int kx = kx0; kx < kx1; kx++) {
                const int8_t *x = in + ((size_t)(y0 + ky) * s->w + (x0 + kx)) * ic;
                const int8_t *wp = w + (size_t)(ky * k + kx) * ic * oc + o;
                for (int c = 0; c < ic; c++, wp += oc) sum += (x[c] - in_zero) * *wp;
            }
        out[o] = requantize(sum, r);
    }
}

static void depthwise_pixel_q(const int8_t *in, const nova_shape *s, const int8_t *w, const int32_t *bias, int8_t *out,
                              int k, int y0, int x0, int ky0, int ky1, int kx0, int kx1, int in_zero, requant r) {
    const int channels = s->c;
    int c = 0;
#if NOVA_NEON
    const int16x8_t zero = vdupq_n_s16((int16_t)in_zero);
    for (; c + 8 <= channels; c += 8) {
        int32x4_t a = vld1q_s32(bias + c), b = vld1q_s32(bias + c + 4);
        for (int ky = ky0; ky < ky1; ky++)
            for (int kx = kx0; kx < kx1; kx++) {
                const int16x8_t x = vsubq_s16(vmovl_s8(vld1_s8(in + ((size_t)(y0 + ky) * s->w + (x0 + kx)) * channels + c)), zero);
                const int16x8_t wide = vmovl_s8(vld1_s8(w + (size_t)(ky * k + kx) * channels + c));
                a = vmlal_s16(a, vget_low_s16(x), vget_low_s16(wide));
                b = vmlal_s16(b, vget_high_s16(x), vget_high_s16(wide));
            }
        const int16x8_t narrow = vcombine_s16(vmovn_s32(requantize4(a, r)), vmovn_s32(requantize4(b, r)));
        vst1_s8(out + c, vmovn_s16(narrow));
    }
#endif
    for (; c < channels; c++) {
        int32_t sum = bias[c];
        for (int ky = ky0; ky < ky1; ky++)
            for (int kx = kx0; kx < kx1; kx++)
                sum += (in[((size_t)(y0 + ky) * s->w + (x0 + kx)) * channels + c] - in_zero) * w[(size_t)(ky * k + kx) * channels + c];
        out[c] = requantize(sum, r);
    }
}

/* ---- Operations, by output rows ---- */

static void conv_rows(void *raw, int from, int to) {
    const op_ctx *ctx = raw;
    const nova_cpu *cpu = ctx->cpu;
    const nova_graph *g = cpu->g;
    const nova_op *op = ctx->op;
    const nova_shape *s = &g->shape[op->input], *d = &g->shape[op->output];
    const int k = op->kernel, depthwise = op->kind == OP_DEPTHWISE;
    const int pad_y = same_padding(s->h, k, op->stride), pad_x = same_padding(s->w, k, op->stride);
    const int quantized = g->precision == PRECISION_INT8;
    requant r = {0};
    int in_zero = 0;
    if (quantized) {
        r.multiplier = g->scales[op->input] * g->weight_scales[ctx->index] / g->scales[op->output];
        r.zero = g->zeros[op->output];
        r.floor = op->relu ? r.zero : -128;
        in_zero = g->zeros[op->input];
    }
    for (int y = from; y < to; y++) {
        const int y0 = y * op->stride - pad_y;
        const int ky0 = y0 < 0 ? -y0 : 0, ky1 = y0 + k > s->h ? s->h - y0 : k;
        for (int x = 0; x < d->w; x++) {
            const int x0 = x * op->stride - pad_x;
            const int kx0 = x0 < 0 ? -x0 : 0, kx1 = x0 + k > s->w ? s->w - x0 : k;
            const size_t at = ((size_t)y * d->w + x) * d->c;
            if (!quantized) {
                const float *in = cpu->tensor[op->input];
                float *out = (float *)cpu->tensor[op->output] + at;
                if (depthwise)
                    depthwise_pixel_f(in, s, g->weights + op->weights, g->bias + op->bias, out, k, y0, x0, ky0, ky1, kx0, kx1, op->relu);
                else
                    conv_pixel_f(in, s, cpu->packed[ctx->index], g->bias + op->bias, out, d->c, k, y0, x0, ky0, ky1, kx0, kx1, op->relu);
            } else {
                const int8_t *in = cpu->tensor[op->input];
                int8_t *out = (int8_t *)cpu->tensor[op->output] + at;
                if (depthwise)
                    depthwise_pixel_q(in, s, g->qweights + op->weights, g->qbias + op->bias, out, k, y0, x0, ky0, ky1, kx0, kx1, in_zero, r);
                else
                    conv_pixel_q(in, s, cpu->packed[ctx->index], g->qbias + op->bias, out, d->c, k, y0, x0, ky0, ky1, kx0, kx1, in_zero, r);
            }
        }
    }
}

static void pool_rows(void *raw, int from, int to) {
    const op_ctx *ctx = raw;
    const nova_graph *g = ctx->cpu->g;
    const nova_shape *s = &g->shape[ctx->op->input], *d = &g->shape[ctx->op->output];
    const size_t row = (size_t)s->w * s->c;
    for (int y = from; y < to; y++)
        for (int x = 0; x < d->w; x++)
            for (int c = 0; c < d->c; c++) {
                const size_t a = ((size_t)(y * 2) * s->w + x * 2) * s->c + c, at = ((size_t)y * d->w + x) * d->c + c;
                if (g->precision == PRECISION_INT8) {
                    const int8_t *in = ctx->cpu->tensor[ctx->op->input];
                    const int sum = in[a] + in[a + s->c] + in[a + row] + in[a + row + s->c];
                    ((int8_t *)ctx->cpu->tensor[ctx->op->output])[at] = (int8_t)(sum >= 0 ? (sum + 2) / 4 : (sum - 2) / 4);
                } else {
                    const float *in = ctx->cpu->tensor[ctx->op->input];
                    ((float *)ctx->cpu->tensor[ctx->op->output])[at] = (in[a] + in[a + s->c] + in[a + row] + in[a + row + s->c]) * 0.25f;
                }
            }
}

static void element_rows(void *raw, int from, int to) {
    const op_ctx *ctx = raw;
    const nova_graph *g = ctx->cpu->g;
    const nova_op *op = ctx->op;
    const nova_shape *d = &g->shape[op->output];
    const size_t row = (size_t)d->w * d->c, end = row * to;
    size_t i = row * from;
    const int add = op->kind == OP_ADD;
    if (g->precision == PRECISION_INT8) {
        const int8_t *a = ctx->cpu->tensor[op->input], *b = add ? ctx->cpu->tensor[op->other] : NULL;
        int8_t *out = ctx->cpu->tensor[op->output];
        const float left = g->scales[op->input] / g->scales[op->output];
        const float right = add ? g->scales[op->other] / g->scales[op->output] : 0.0f;
        const int za = g->zeros[op->input], zb = add ? g->zeros[op->other] : 0, zo = g->zeros[op->output];
        const int floor = op->relu ? zo : -128;
        for (; i < end; i++) {
            float v = (float)(a[i] - za) * left;
            if (add) v += (float)(b[i] - zb) * right;
            out[i] = (int8_t)clamp_int(round_away(v) + zo, floor, 127);
        }
        return;
    }
    const float *a = ctx->cpu->tensor[op->input], *b = add ? ctx->cpu->tensor[op->other] : NULL;
    float *out = ctx->cpu->tensor[op->output];
#if NOVA_NEON
    for (; i + 4 <= end; i += 4) {
        float32x4_t v = vld1q_f32(a + i);
        if (add) v = vaddq_f32(v, vld1q_f32(b + i));
        if (op->relu) v = vmaxq_f32(v, vdupq_n_f32(0.0f));
        vst1q_f32(out + i, v);
    }
#endif
    for (; i < end; i++) {
        float v = add ? a[i] + b[i] : a[i];
        out[i] = op->relu && v < 0.0f ? 0.0f : v;
    }
}

static void resize_rows(void *raw, int from, int to) {
    const op_ctx *ctx = raw;
    const nova_graph *g = ctx->cpu->g;
    const nova_shape *s = &g->shape[ctx->op->input], *d = &g->shape[ctx->op->output];
    const size_t width = g->precision == PRECISION_INT8 ? 1 : sizeof(float), pixel = (size_t)s->c * width;
    const char *in = ctx->cpu->tensor[ctx->op->input];
    char *out = ctx->cpu->tensor[ctx->op->output];
    for (int y = from; y < to; y++)
        for (int x = 0; x < d->w; x++)
            memcpy(out + ((size_t)y * d->w + x) * pixel, in + ((size_t)(y / 2) * s->w + x / 2) * pixel, pixel);
}

/* ---- Life of a compiled graph ---- */

void cpu_destroy(nova_cpu *cpu) {
    if (!cpu) return;
    if (cpu->pool.workers) {
        pthread_mutex_lock(&cpu->pool.lock);
        cpu->pool.stop = 1;
        pthread_cond_broadcast(&cpu->pool.start);
        pthread_mutex_unlock(&cpu->pool.lock);
        for (int i = 0; i < cpu->pool.workers; i++) pthread_join(cpu->pool.thread[i], NULL);
    }
    pthread_mutex_destroy(&cpu->pool.lock);
    pthread_cond_destroy(&cpu->pool.start);
    pthread_cond_destroy(&cpu->pool.done);
    for (int i = 0; i < MAX_TENSORS; i++) free(cpu->tensor[i]);
    for (int i = 0; i < MAX_OPS; i++) free(cpu->packed[i]);
    graph_free(cpu->g);
    free(cpu);
}

nova_cpu *cpu_create(nova_graph *g, int threads) {
    nova_cpu *cpu = g ? calloc(1, sizeof *cpu) : NULL;
    if (!cpu || threads < 1 || threads > MAX_THREADS || g->precision == PRECISION_FP16) {
        free(cpu);
        graph_free(g);
        return NULL;
    }
    cpu->g = g;
    cpu->threads = threads;
    pthread_mutex_init(&cpu->pool.lock, NULL);
    pthread_cond_init(&cpu->pool.start, NULL);
    pthread_cond_init(&cpu->pool.done, NULL);
    const size_t width = g->precision == PRECISION_INT8 ? 1 : sizeof(float);
    size_t arena = 0;
    for (int i = 0; i < g->tensors; i++) {
        size_t bytes;
        if (!checked_mul(g->shape[i].size, width, &bytes) || (arena += bytes) > MAX_ARENA ||
            !(cpu->tensor[i] = calloc(1, bytes)))
            goto fail;
    }
    for (int i = 0; i < g->ops; i++) {
        const nova_op *op = &g->op[i];
        if (op->kind != OP_CONV) continue;
        const int ic = g->shape[op->input].c, oc = g->shape[op->output].c, taps = op->kernel * op->kernel;
        if (!(cpu->packed[i] = malloc(op->weight_count * width))) goto fail;
        for (int o = 0; o < oc; o++)
            for (int t = 0; t < taps; t++)
                for (int c = 0; c < ic; c++) {
                    const size_t from = op->weights + ((size_t)o * taps + t) * ic + c, to = ((size_t)t * ic + c) * oc + o;
                    if (g->precision == PRECISION_INT8) ((int8_t *)cpu->packed[i])[to] = g->qweights[from];
                    else ((float *)cpu->packed[i])[to] = g->weights[from];
                }
    }
    for (int i = 0; i < threads - 1; i++) {
        cpu->arg[i].pool = &cpu->pool;
        cpu->arg[i].index = i + 1;
        if (pthread_create(&cpu->pool.thread[i], NULL, work, &cpu->arg[i])) goto fail;
        cpu->pool.workers++;
    }
    return cpu;
fail:
    cpu_destroy(cpu);
    return NULL;
}

size_t cpu_input_size(const nova_cpu *cpu) { return cpu->g->shape[0].size; }

size_t cpu_output_size(const nova_cpu *cpu) { return cpu->g->shape[cpu->g->op[cpu->g->ops - 1].output].size; }

void cpu_run(nova_cpu *cpu, const float *input, float *output) {
    const nova_graph *g = cpu->g;
    const int quantized = g->precision == PRECISION_INT8;
    if (quantized) {
        int8_t *first = cpu->tensor[0];
        for (size_t i = 0; i < g->shape[0].size; i++)
            first[i] = (int8_t)clamp_int(round_away(input[i] / g->scales[0]) + g->zeros[0], -128, 127);
    } else
        memcpy(cpu->tensor[0], input, g->shape[0].size * sizeof(float));
    for (int i = 0; i < g->ops; i++) {
        const nova_op *op = &g->op[i];
        op_ctx ctx = {cpu, op, i};
        const row_job job = op->kind == OP_CONV || op->kind == OP_DEPTHWISE ? conv_rows
                            : op->kind == OP_AVG_POOL                      ? pool_rows
                            : op->kind == OP_RESIZE                        ? resize_rows
                                                                           : element_rows;
        run_rows(&cpu->pool, g->shape[op->output].h, job, &ctx);
    }
    const int last = g->op[g->ops - 1].output;
    if (quantized) {
        const int8_t *values = cpu->tensor[last];
        for (size_t i = 0; i < g->shape[last].size; i++) output[i] = (float)(values[i] - g->zeros[last]) * g->scales[last];
    } else
        memcpy(output, cpu->tensor[last], g->shape[last].size * sizeof(float));
}
