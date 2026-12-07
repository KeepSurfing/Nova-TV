/*
 * NNAPI through its public C interface, resolved at run time: NOVA keeps API 26, where the library does not exist,
 * and the device functions only appear with API 29. NNAPI is deprecated since Android 15; it is an experiment on this
 * Android 14 television, not a foundation.
 */
#include "nnapi.h"

#include <android/NeuralNetworks.h>
#include <dlfcn.h>
#include <stdbool.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

/* An execution that takes longer than this is given up by the driver (API 30 and later). */
#define TIMEOUT_NS 15000000000ull

typedef ANeuralNetworksDevice Device;
typedef ANeuralNetworksModel Model;
typedef ANeuralNetworksCompilation Compilation;
typedef ANeuralNetworksExecution Execution;
typedef ANeuralNetworksEvent Event;
typedef ANeuralNetworksOperandType OperandType;

static struct {
    int (*getDeviceCount)(uint32_t *);
    int (*getDevice)(uint32_t, Device **);
    int (*getName)(const Device *, const char **);
    int (*getType)(const Device *, int32_t *);
    int (*getVersion)(const Device *, const char **);
    int (*getFeatureLevel)(const Device *, int64_t *);
    int64_t (*getRuntimeFeatureLevel)(void);
    int (*modelCreate)(Model **);
    void (*modelFree)(Model *);
    int (*addOperand)(Model *, const OperandType *);
    int (*setOperandValue)(Model *, int32_t, const void *, size_t);
    int (*addOperation)(Model *, int32_t, uint32_t, const uint32_t *, uint32_t, const uint32_t *);
    int (*identify)(Model *, uint32_t, const uint32_t *, uint32_t, const uint32_t *);
    int (*modelFinish)(Model *);
    int (*supportedOperations)(const Model *, const Device *const *, uint32_t, bool *);
    int (*createForDevices)(Model *, const Device *const *, uint32_t, Compilation **);
    int (*setPreference)(Compilation *, int32_t);
    int (*compilationFinish)(Compilation *);
    void (*compilationFree)(Compilation *);
    int (*executionCreate)(Compilation *, Execution **);
    int (*setInput)(Execution *, int32_t, const OperandType *, const void *, size_t);
    int (*setOutput)(Execution *, int32_t, const OperandType *, void *, size_t);
    int (*setMeasureTiming)(Execution *, bool);
    int (*setTimeout)(Execution *, uint64_t);
    int (*compute)(Execution *);
    int (*startCompute)(Execution *, Event **);
    int (*eventWait)(Event *);
    void (*eventFree)(Event *);
    int (*getDuration)(const Execution *, int32_t, uint64_t *);
    void (*executionFree)(Execution *);
} nn;

struct nova_nn {
    nova_graph *g;
    const Device *device;
    Model *model;
    Compilation *compilation;
    /* Constant operands larger than 128 bytes must stay valid while the model lives. */
    uint16_t *half_weights, *half_bias;
    void *in, *out;
    size_t in_bytes, out_bytes;
};

/* 1 when the device functions of API 29 are there. */
static int load(void) {
    static int state = -1;
    if (state >= 0) return state;
    void *library = dlopen("libneuralnetworks.so", RTLD_NOW | RTLD_LOCAL);
    if (!library) return state = 0;
#define RESOLVE(field, name) *(void **)(&nn.field) = dlsym(library, name)
    RESOLVE(getDeviceCount, "ANeuralNetworks_getDeviceCount");
    RESOLVE(getDevice, "ANeuralNetworks_getDevice");
    RESOLVE(getName, "ANeuralNetworksDevice_getName");
    RESOLVE(getType, "ANeuralNetworksDevice_getType");
    RESOLVE(getVersion, "ANeuralNetworksDevice_getVersion");
    RESOLVE(getFeatureLevel, "ANeuralNetworksDevice_getFeatureLevel");
    RESOLVE(getRuntimeFeatureLevel, "ANeuralNetworks_getRuntimeFeatureLevel");
    RESOLVE(modelCreate, "ANeuralNetworksModel_create");
    RESOLVE(modelFree, "ANeuralNetworksModel_free");
    RESOLVE(addOperand, "ANeuralNetworksModel_addOperand");
    RESOLVE(setOperandValue, "ANeuralNetworksModel_setOperandValue");
    RESOLVE(addOperation, "ANeuralNetworksModel_addOperation");
    RESOLVE(identify, "ANeuralNetworksModel_identifyInputsAndOutputs");
    RESOLVE(modelFinish, "ANeuralNetworksModel_finish");
    RESOLVE(supportedOperations, "ANeuralNetworksModel_getSupportedOperationsForDevices");
    RESOLVE(createForDevices, "ANeuralNetworksCompilation_createForDevices");
    RESOLVE(setPreference, "ANeuralNetworksCompilation_setPreference");
    RESOLVE(compilationFinish, "ANeuralNetworksCompilation_finish");
    RESOLVE(compilationFree, "ANeuralNetworksCompilation_free");
    RESOLVE(executionCreate, "ANeuralNetworksExecution_create");
    RESOLVE(setInput, "ANeuralNetworksExecution_setInput");
    RESOLVE(setOutput, "ANeuralNetworksExecution_setOutput");
    RESOLVE(setMeasureTiming, "ANeuralNetworksExecution_setMeasureTiming");
    RESOLVE(setTimeout, "ANeuralNetworksExecution_setTimeout");
    RESOLVE(compute, "ANeuralNetworksExecution_compute");
    RESOLVE(startCompute, "ANeuralNetworksExecution_startCompute");
    RESOLVE(eventWait, "ANeuralNetworksEvent_wait");
    RESOLVE(eventFree, "ANeuralNetworksEvent_free");
    RESOLVE(getDuration, "ANeuralNetworksExecution_getDuration");
    RESOLVE(executionFree, "ANeuralNetworksExecution_free");
#undef RESOLVE
    return state = nn.getDeviceCount && nn.getDevice && nn.getName && nn.getType && nn.getVersion &&
                   nn.getFeatureLevel && nn.modelCreate && nn.modelFree && nn.addOperand && nn.setOperandValue &&
                   nn.addOperation && nn.identify && nn.modelFinish && nn.supportedOperations && nn.createForDevices &&
                   nn.compilationFinish && nn.compilationFree && nn.executionCreate && nn.setInput && nn.setOutput &&
                   nn.executionFree && (nn.compute || (nn.startCompute && nn.eventWait && nn.eventFree));
}

static const char *code_name(int code) {
    static const char *const names[] = {"NO_ERROR", "OUT_OF_MEMORY", "INCOMPLETE", "UNEXPECTED_NULL", "BAD_DATA",
                                        "OP_FAILED", "BAD_STATE", "UNMAPPABLE", "OUTPUT_INSUFFICIENT_SIZE",
                                        "UNAVAILABLE_DEVICE", "MISSED_DEADLINE_TRANSIENT",
                                        "MISSED_DEADLINE_PERSISTENT", "RESOURCE_EXHAUSTED_TRANSIENT",
                                        "RESOURCE_EXHAUSTED_PERSISTENT", "DEAD_OBJECT"};
    return code >= 0 && code < (int)(sizeof names / sizeof *names) ? names[code] : "UNKNOWN";
}

static void fail(JNIEnv *env, const char *stage, int code) {
    char message[96];
    snprintf(message, sizeof message, "%s: %s (%d)", stage, code_name(code), code);
    nova_throw(env, message);
}

static const Device *find_device(const char *name) {
    uint32_t count = 0;
    if (!load() || nn.getDeviceCount(&count) != ANEURALNETWORKS_NO_ERROR) return NULL;
    for (uint32_t i = 0; i < count; i++) {
        Device *device = NULL;
        const char *found = NULL;
        if (nn.getDevice(i, &device) == ANEURALNETWORKS_NO_ERROR &&
            nn.getName(device, &found) == ANEURALNETWORKS_NO_ERROR && found && !strcmp(found, name))
            return device;
    }
    return NULL;
}

jobjectArray nn_devices(JNIEnv *env) {
    if (!load()) {
        nova_throw(env, "discover: NNAPI absent");
        return NULL;
    }
    uint32_t count = 0;
    int code = nn.getDeviceCount(&count);
    if (code != ANEURALNETWORKS_NO_ERROR || count > 64) {
        fail(env, "discover", code);
        return NULL;
    }
    jclass type = (*env)->FindClass(env, "java/lang/String");
    jobjectArray out = type ? (*env)->NewObjectArray(env, (jsize)count + 1, type, NULL) : NULL;
    if (!out) return NULL;
    char line[256];
    snprintf(line, sizeof line, "runtime\t%lld", nn.getRuntimeFeatureLevel ? (long long)nn.getRuntimeFeatureLevel() : -1LL);
    for (uint32_t i = 0; i <= count; i++) {
        if (i > 0) {
            Device *device = NULL;
            const char *name = NULL, *version = NULL;
            int32_t kind = 0;
            int64_t level = 0;
            code = nn.getDevice(i - 1, &device);
            if (code == ANEURALNETWORKS_NO_ERROR) code = nn.getName(device, &name);
            if (code == ANEURALNETWORKS_NO_ERROR) code = nn.getType(device, &kind);
            if (code == ANEURALNETWORKS_NO_ERROR) code = nn.getVersion(device, &version);
            if (code == ANEURALNETWORKS_NO_ERROR) code = nn.getFeatureLevel(device, &level);
            if (code != ANEURALNETWORKS_NO_ERROR) {
                fail(env, "discover", code);
                return NULL;
            }
            snprintf(line, sizeof line, "%.100s\t%d\t%.80s\t%lld", name ? name : "?", (int)kind, version ? version : "?",
                     (long long)level);
        }
        /* Driver names are not guaranteed to be valid UTF-8: only plain characters cross to Java. */
        for (char *c = line; *c; c++)
            if ((unsigned char)*c >= 0x80) *c = '?';
        jstring text = (*env)->NewStringUTF(env, line);
        if (!text) return NULL;
        (*env)->SetObjectArrayElement(env, out, (jsize)i, text);
        (*env)->DeleteLocalRef(env, text);
    }
    return out;
}

/* ---- Half floats ---- */

static uint16_t to_half(float value) {
    uint32_t x;
    memcpy(&x, &value, 4);
    const uint16_t sign = (uint16_t)((x >> 16) & 0x8000u);
    const int exponent = (int)((x >> 23) & 0xffu) - 127 + 15;
    uint32_t mantissa = x & 0x7fffffu;
    if (((x >> 23) & 0xffu) == 0xffu) return (uint16_t)(sign | 0x7c00u | (mantissa ? 0x200u : 0u));
    if (exponent >= 31) return (uint16_t)(sign | 0x7c00u);
    if (exponent <= 0) {
        if (exponent < -10) return sign;
        mantissa |= 0x800000u;
        const int shift = 14 - exponent;
        uint32_t v = mantissa >> shift;
        const uint32_t rest = mantissa & ((1u << shift) - 1u), half = 1u << (shift - 1);
        if (rest > half || (rest == half && (v & 1u))) v++;
        return (uint16_t)(sign | v);
    }
    uint32_t v = ((uint32_t)exponent << 10) | (mantissa >> 13);
    const uint32_t rest = mantissa & 0x1fffu;
    if (rest > 0x1000u || (rest == 0x1000u && (v & 1u))) v++;
    return (uint16_t)(sign | v);
}

static float from_half(uint16_t h) {
    const uint32_t sign = (uint32_t)(h & 0x8000u) << 16;
    uint32_t exponent = (h >> 10) & 0x1fu, mantissa = h & 0x3ffu, x;
    if (exponent == 0) {
        if (!mantissa) x = sign;
        else {
            exponent = 113;
            while (!(mantissa & 0x400u)) {
                mantissa <<= 1;
                exponent--;
            }
            x = sign | (exponent << 23) | ((mantissa & 0x3ffu) << 13);
        }
    } else if (exponent == 31)
        x = sign | 0x7f800000u | (mantissa << 13);
    else
        x = sign | ((exponent + 112u) << 23) | (mantissa << 13);
    float value;
    memcpy(&value, &x, 4);
    return value;
}

/* ---- Model ---- */

typedef struct {
    Model *model;
    uint32_t next;
    int code;
} builder;

static uint32_t operand(builder *b, int32_t type, const uint32_t *dims, uint32_t rank, float scale, int32_t zero) {
    const OperandType t = {.type = type, .dimensionCount = rank, .dimensions = dims, .scale = scale, .zeroPoint = zero};
    if (b->code == ANEURALNETWORKS_NO_ERROR) b->code = nn.addOperand(b->model, &t);
    return b->next++;
}

static uint32_t constant(builder *b, uint32_t index, const void *data, size_t bytes) {
    if (b->code == ANEURALNETWORKS_NO_ERROR) b->code = nn.setOperandValue(b->model, (int32_t)index, data, bytes);
    return index;
}

static uint32_t scalar(builder *b, int32_t value) {
    /* Four bytes are copied by the call: the local is enough. */
    return constant(b, operand(b, ANEURALNETWORKS_INT32, NULL, 0, 0.0f, 0), &value, sizeof value);
}

static uint32_t flag(builder *b, bool value) {
    return constant(b, operand(b, ANEURALNETWORKS_BOOL, NULL, 0, 0.0f, 0), &value, sizeof value);
}

static uint32_t tensor_operand(builder *b, const nova_graph *g, int i) {
    const uint32_t dims[4] = {1, (uint32_t)g->shape[i].h, (uint32_t)g->shape[i].w, (uint32_t)g->shape[i].c};
    if (g->precision == PRECISION_INT8)
        return operand(b, ANEURALNETWORKS_TENSOR_QUANT8_ASYMM_SIGNED, dims, 4, g->scales[i], g->zeros[i]);
    return operand(b, g->precision == PRECISION_FP16 ? ANEURALNETWORKS_TENSOR_FLOAT16 : ANEURALNETWORKS_TENSOR_FLOAT32,
                   dims, 4, 0.0f, 0);
}

/* The weights and bias operands of one convolution. */
static void filters(builder *b, nova_nn *self, int index, uint32_t *weights, uint32_t *bias) {
    const nova_graph *g = self->g;
    const nova_op *op = &g->op[index];
    const uint32_t k = (uint32_t)op->kernel, oc = (uint32_t)g->shape[op->output].c;
    const uint32_t ic = (uint32_t)g->shape[op->input].c;
    const uint32_t conv_dims[4] = {oc, k, k, ic}, depth_dims[4] = {1, k, k, oc};
    const uint32_t *dims = op->kind == OP_CONV ? conv_dims : depth_dims;
    const uint32_t bias_dims[1] = {oc};
    if (g->precision == PRECISION_INT8) {
        *weights = constant(b, operand(b, ANEURALNETWORKS_TENSOR_QUANT8_ASYMM_SIGNED, dims, 4, g->weight_scales[index], 0),
                            g->qweights + op->weights, op->weight_count);
        *bias = constant(b, operand(b, ANEURALNETWORKS_TENSOR_INT32, bias_dims, 1,
                                    g->scales[op->input] * g->weight_scales[index], 0),
                         g->qbias + op->bias, op->bias_count * sizeof(int32_t));
    } else if (g->precision == PRECISION_FP16) {
        *weights = constant(b, operand(b, ANEURALNETWORKS_TENSOR_FLOAT16, dims, 4, 0.0f, 0),
                            self->half_weights + op->weights, op->weight_count * sizeof(uint16_t));
        *bias = constant(b, operand(b, ANEURALNETWORKS_TENSOR_FLOAT16, bias_dims, 1, 0.0f, 0),
                         self->half_bias + op->bias, op->bias_count * sizeof(uint16_t));
    } else {
        *weights = constant(b, operand(b, ANEURALNETWORKS_TENSOR_FLOAT32, dims, 4, 0.0f, 0), g->weights + op->weights,
                            op->weight_count * sizeof(float));
        *bias = constant(b, operand(b, ANEURALNETWORKS_TENSOR_FLOAT32, bias_dims, 1, 0.0f, 0), g->bias + op->bias,
                         op->bias_count * sizeof(float));
    }
}

static int build_model(nova_nn *self) {
    const nova_graph *g = self->g;
    builder b = {NULL, 0, ANEURALNETWORKS_NO_ERROR};
    int code = nn.modelCreate(&b.model);
    if (code != ANEURALNETWORKS_NO_ERROR) return code;
    self->model = b.model;
    uint32_t index[MAX_TENSORS];
    int made[MAX_TENSORS] = {0};
    index[0] = tensor_operand(&b, g, 0);
    made[0] = 1;
    for (int i = 0; i < g->ops; i++) {
        const nova_op *op = &g->op[i];
        if (!made[op->input] || (op->kind == OP_ADD && !made[op->other]) || made[op->output])
            return ANEURALNETWORKS_BAD_DATA;
        index[op->output] = tensor_operand(&b, g, op->output);
        made[op->output] = 1;
        const int32_t activation = op->relu ? ANEURALNETWORKS_FUSED_RELU : ANEURALNETWORKS_FUSED_NONE;
        uint32_t in[8], count = 0;
        int32_t type;
        in[count++] = index[op->input];
        switch (op->kind) {
            case OP_CONV:
            case OP_DEPTHWISE: {
                uint32_t weights, bias;
                filters(&b, self, i, &weights, &bias);
                in[count++] = weights;
                in[count++] = bias;
                in[count++] = scalar(&b, ANEURALNETWORKS_PADDING_SAME);
                in[count++] = scalar(&b, op->stride);
                in[count++] = scalar(&b, op->stride);
                if (op->kind == OP_DEPTHWISE) in[count++] = scalar(&b, 1);
                in[count++] = scalar(&b, activation);
                type = op->kind == OP_CONV ? ANEURALNETWORKS_CONV_2D : ANEURALNETWORKS_DEPTHWISE_CONV_2D;
                break;
            }
            case OP_AVG_POOL:
                in[count++] = scalar(&b, ANEURALNETWORKS_PADDING_VALID);
                in[count++] = scalar(&b, 2);
                in[count++] = scalar(&b, 2);
                in[count++] = scalar(&b, 2);
                in[count++] = scalar(&b, 2);
                in[count++] = scalar(&b, activation);
                type = ANEURALNETWORKS_AVERAGE_POOL_2D;
                break;
            case OP_ADD:
                in[count++] = index[op->other];
                in[count++] = scalar(&b, activation);
                type = ANEURALNETWORKS_ADD;
                break;
            case OP_RELU:
                type = ANEURALNETWORKS_RELU;
                break;
            default:
                in[count++] = scalar(&b, g->shape[op->output].w);
                in[count++] = scalar(&b, g->shape[op->output].h);
                /* The data layout is not optional, despite its default: without it the whole model is BAD_DATA. */
                in[count++] = flag(&b, false);
                type = ANEURALNETWORKS_RESIZE_NEAREST_NEIGHBOR;
                break;
        }
        if (b.code == ANEURALNETWORKS_NO_ERROR)
            b.code = nn.addOperation(b.model, type, count, in, 1, &index[op->output]);
        if (b.code != ANEURALNETWORKS_NO_ERROR) return b.code;
    }
    const uint32_t first = index[0], last = index[g->op[g->ops - 1].output];
    code = nn.identify(b.model, 1, &first, 1, &last);
    return code != ANEURALNETWORKS_NO_ERROR ? code : nn.modelFinish(b.model);
}

void nn_destroy(nova_nn *self) {
    if (!self) return;
    if (self->compilation) nn.compilationFree(self->compilation);
    if (self->model) nn.modelFree(self->model);
    free(self->half_weights);
    free(self->half_bias);
    free(self->in);
    free(self->out);
    graph_free(self->g);
    free(self);
}

/* The model of a graph for a named device, without compilation. NULL with an exception. */
static nova_nn *model_for(JNIEnv *env, const char *name, nova_graph *g) {
    if (!g) return NULL;
    nova_nn *self = calloc(1, sizeof *self);
    if (!self) {
        graph_free(g);
        nova_throw(env, "model: memory");
        return NULL;
    }
    self->g = g;
    self->device = find_device(name);
    if (!self->device) {
        nova_throw(env, "model: UNAVAILABLE_DEVICE (9)");
        goto failed;
    }
    if (g->precision == PRECISION_FP16) {
        self->half_weights = malloc(g->weight_total ? g->weight_total * 2 : 1);
        self->half_bias = malloc(g->bias_total ? g->bias_total * 2 : 1);
        if (!self->half_weights || !self->half_bias) {
            nova_throw(env, "model: memory");
            goto failed;
        }
        for (size_t i = 0; i < g->weight_total; i++) self->half_weights[i] = to_half(g->weights[i]);
        for (size_t i = 0; i < g->bias_total; i++) self->half_bias[i] = to_half(g->bias[i]);
    }
    const int code = build_model(self);
    if (code != ANEURALNETWORKS_NO_ERROR) {
        fail(env, "model", code);
        goto failed;
    }
    return self;
failed:
    nn_destroy(self);
    return NULL;
}

jbooleanArray nn_supported(JNIEnv *env, const char *device, nova_graph *g) {
    nova_nn *self = model_for(env, device, g);
    if (!self) return NULL;
    bool supported[MAX_OPS] = {false};
    jboolean flags[MAX_OPS];
    jbooleanArray out = NULL;
    const int code = nn.supportedOperations(self->model, &self->device, 1, supported);
    if (code != ANEURALNETWORKS_NO_ERROR)
        fail(env, "supported", code);
    else {
        const int ops = self->g->ops;
        for (int i = 0; i < ops; i++) flags[i] = supported[i] ? JNI_TRUE : JNI_FALSE;
        out = (*env)->NewBooleanArray(env, ops);
        if (out) (*env)->SetBooleanArrayRegion(env, out, 0, ops, flags);
    }
    nn_destroy(self);
    return out;
}

nova_nn *nn_compile(JNIEnv *env, const char *device, nova_graph *g) {
    nova_nn *self = model_for(env, device, g);
    if (!self) return NULL;
    int code = nn.createForDevices(self->model, &self->device, 1, &self->compilation);
    if (code == ANEURALNETWORKS_NO_ERROR && nn.setPreference)
        code = nn.setPreference(self->compilation, ANEURALNETWORKS_PREFER_FAST_SINGLE_ANSWER);
    if (code == ANEURALNETWORKS_NO_ERROR) code = nn.compilationFinish(self->compilation);
    if (code != ANEURALNETWORKS_NO_ERROR) {
        fail(env, "compile", code);
        goto failed;
    }
    const nova_graph *graph = self->g;
    const size_t width = graph->precision == PRECISION_INT8 ? 1 : graph->precision == PRECISION_FP16 ? 2 : 4;
    self->in_bytes = graph->shape[0].size * width;
    self->out_bytes = graph->shape[graph->op[graph->ops - 1].output].size * width;
    self->in = malloc(self->in_bytes);
    self->out = malloc(self->out_bytes);
    if (!self->in || !self->out) {
        nova_throw(env, "compile: memory");
        goto failed;
    }
    return self;
failed:
    nn_destroy(self);
    return NULL;
}

size_t nn_input_size(const nova_nn *self) { return self->g->shape[0].size; }

size_t nn_output_size(const nova_nn *self) { return self->g->shape[self->g->op[self->g->ops - 1].output].size; }

static int64_t now_ns(void) {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return (int64_t)t.tv_sec * 1000000000LL + t.tv_nsec;
}

int nn_run(JNIEnv *env, nova_nn *self, const float *input, float *output, int64_t times[3]) {
    const nova_graph *g = self->g;
    const int last = g->op[g->ops - 1].output;
    const size_t in_count = g->shape[0].size, out_count = g->shape[last].size;
    const int64_t begin = now_ns();
    if (g->precision == PRECISION_INT8) {
        int8_t *q = self->in;
        for (size_t i = 0; i < in_count; i++)
            q[i] = (int8_t)clamp_int(round_away(input[i] / g->scales[0]) + g->zeros[0], -128, 127);
    } else if (g->precision == PRECISION_FP16) {
        uint16_t *h = self->in;
        for (size_t i = 0; i < in_count; i++) h[i] = to_half(input[i]);
    } else
        memcpy(self->in, input, self->in_bytes);
    Execution *execution = NULL;
    int code = nn.executionCreate(self->compilation, &execution);
    if (code == ANEURALNETWORKS_NO_ERROR) code = nn.setInput(execution, 0, NULL, self->in, self->in_bytes);
    if (code == ANEURALNETWORKS_NO_ERROR) code = nn.setOutput(execution, 0, NULL, self->out, self->out_bytes);
    int timing = 0;
    if (code == ANEURALNETWORKS_NO_ERROR) {
        if (nn.setMeasureTiming) timing = nn.setMeasureTiming(execution, true) == ANEURALNETWORKS_NO_ERROR;
        if (nn.setTimeout) nn.setTimeout(execution, TIMEOUT_NS);
    }
    const int64_t start = now_ns();
    if (code == ANEURALNETWORKS_NO_ERROR) {
        if (nn.compute)
            code = nn.compute(execution);
        else {
            Event *event = NULL;
            code = nn.startCompute(execution, &event);
            if (code == ANEURALNETWORKS_NO_ERROR) code = nn.eventWait(event);
            if (event) nn.eventFree(event);
        }
    }
    const int64_t end = now_ns();
    uint64_t hardware = UINT64_MAX;
    if (code == ANEURALNETWORKS_NO_ERROR && timing && nn.getDuration &&
        nn.getDuration(execution, ANEURALNETWORKS_DURATION_ON_HARDWARE, &hardware) != ANEURALNETWORKS_NO_ERROR)
        hardware = UINT64_MAX;
    if (execution) nn.executionFree(execution);
    if (code != ANEURALNETWORKS_NO_ERROR) {
        fail(env, "execute", code);
        return 0;
    }
    if (g->precision == PRECISION_INT8) {
        const int8_t *q = self->out;
        for (size_t i = 0; i < out_count; i++) output[i] = (float)(q[i] - g->zeros[last]) * g->scales[last];
    } else if (g->precision == PRECISION_FP16) {
        const uint16_t *h = self->out;
        for (size_t i = 0; i < out_count; i++) output[i] = from_half(h[i]);
    } else
        memcpy(output, self->out, self->out_bytes);
    times[0] = now_ns() - begin;
    times[1] = end - start;
    times[2] = hardware == UINT64_MAX ? -1 : (int64_t)hardware;
    return 1;
}
