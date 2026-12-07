/*
 * Host check of the lab's C code: each fixture goes through graph_read (the validation the JNI side uses) and the CPU
 * kernels with 1, 2 and 4 threads, and the answer is compared with the Kotlin reference. On x86 this checks the scalar
 * kernels and the thread split, not the NEON ones, and says nothing about speed on a television.
 */
#include "cpu.h"

#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static const char *thrown;
static int exception_check(JNIEnv *e) { (void)e; return thrown != NULL; }
static jclass find_class(JNIEnv *e, const char *n) { (void)e; (void)n; return (jclass)1; }
static int throw_new(JNIEnv *e, jclass c, const char *m) { (void)e; (void)c; thrown = m; return 0; }
static jsize length_of(JNIEnv *e, jarray a) { (void)e; return a->length; }
static void floats_of(JNIEnv *e, jfloatArray a, jsize from, jsize n, jfloat *out) { (void)e; memcpy(out, (jfloat *)a->data + from, n * sizeof *out); }
static void ints_of(JNIEnv *e, jintArray a, jsize from, jsize n, jint *out) { (void)e; memcpy(out, (jint *)a->data + from, n * sizeof *out); }
static void bytes_of(JNIEnv *e, jbyteArray a, jsize from, jsize n, jbyte *out) { (void)e; memcpy(out, (jbyte *)a->data + from, n); }
static const struct host_env table = {exception_check, find_class, throw_new, length_of, floats_of, ints_of, bytes_of};

static int read_array(FILE *f, host_array *a, size_t width) {
    int32_t n;
    if (fread(&n, 4, 1, f) != 1 || n < 0) return 0;
    a->length = n;
    a->data = malloc(n ? n * width : 1);
    return a->data && (n == 0 || fread(a->data, width, n, f) == (size_t)n);
}

static int check(const char *path) {
    FILE *f = fopen(path, "rb");
    if (!f) { printf("%s: cannot open\n", path); return 1; }
    int32_t precision;
    host_array shapes, ops, weights, bias, scales = {0}, zeros = {0}, weight_scales = {0}, qweights = {0}, qbias = {0}, input, expected;
    int ok = fread(&precision, 4, 1, f) == 1 && read_array(f, &shapes, 4) && read_array(f, &ops, 4) &&
             read_array(f, &weights, 4) && read_array(f, &bias, 4);
    if (ok && precision == PRECISION_INT8)
        ok = read_array(f, &scales, 4) && read_array(f, &zeros, 4) && read_array(f, &weight_scales, 4) &&
             read_array(f, &qweights, 1) && read_array(f, &qbias, 4);
    ok = ok && read_array(f, &input, 4) && read_array(f, &expected, 4);
    fclose(f);
    if (!ok) { printf("%s: truncated\n", path); return 1; }

    JNIEnv env = &table;
    int failures = 0;
    for (int threads = 1; threads <= 4; threads *= 2) {
        thrown = NULL;
        nova_graph *g = graph_read(&env, &shapes, &ops, &weights, &bias, precision, scales.data ? &scales : NULL,
                                   zeros.data ? &zeros : NULL, weight_scales.data ? &weight_scales : NULL,
                                   qweights.data ? &qweights : NULL, qbias.data ? &qbias : NULL);
        nova_cpu *cpu = g ? cpu_create(g, threads) : NULL;
        if (!cpu || cpu_input_size(cpu) != (size_t)input.length || cpu_output_size(cpu) != (size_t)expected.length) {
            printf("%s, %d threads: not created (%s)\n", path, threads, thrown ? thrown : "sizes");
            return 1;
        }
        float *out = malloc(expected.length * sizeof *out);
        float low = 0, high = 0, worst = 0;
        /* Twice: the second run must not depend on what the first one left behind. */
        for (int run = 0; run < 2; run++) cpu_run(cpu, input.data, out);
        for (int i = 0; i < expected.length; i++) {
            const float want = ((float *)expected.data)[i], gap = fabsf(out[i] - want);
            if (want < low) low = want;
            if (want > high) high = want;
            if (!(gap <= worst)) worst = gap;
        }
        const float relative = worst / (high - low > 1e-6f ? high - low : 1e-6f);
        const float limit = precision == PRECISION_INT8 ? 1e-6f : 1e-3f;
        const int passed = relative <= limit;
        printf("%-34s %d thread(s), %s: max relative gap %.2g %s\n", path, threads, cpu_kernels(), relative, passed ? "OK" : "FAIL");
        failures += !passed;
        free(out);
        cpu_destroy(cpu);
    }
    return failures;
}

/* The validation must refuse arrays that do not match the graph they describe. */
static int refuses_bad_graphs(void) {
    jint shape_values[6] = {4, 4, 1, 4, 4, 1};
    jint op_values[7] = {OP_RELU, 0, -1, 1, 1, 1, 1};
    jint bad_values[7] = {OP_CONV, 0, -1, 9, 3, 1, 0};
    float none = 0;
    host_array shapes = {6, shape_values}, ops = {7, op_values}, bad = {7, bad_values}, empty = {0, &none}, one = {1, &none};
    JNIEnv env = &table;
    int failures = 0;
    thrown = NULL;
    nova_graph *g = graph_read(&env, &shapes, &ops, &empty, &empty, PRECISION_FP32, 0, 0, 0, 0, 0);
    failures += !g;
    graph_free(g);
    thrown = NULL;
    failures += graph_read(&env, &shapes, &bad, &empty, &empty, PRECISION_FP32, 0, 0, 0, 0, 0) != NULL || !thrown;
    thrown = NULL;
    failures += graph_read(&env, &shapes, &ops, &one, &empty, PRECISION_FP32, 0, 0, 0, 0, 0) != NULL || !thrown;
    thrown = NULL;
    failures += graph_read(&env, &shapes, &ops, &empty, &empty, PRECISION_INT8, 0, 0, 0, 0, 0) != NULL || !thrown;
    thrown = NULL;
    shape_values[0] = 100000;
    failures += graph_read(&env, &shapes, &ops, &empty, &empty, PRECISION_FP32, 0, 0, 0, 0, 0) != NULL || !thrown;
    printf("graph validation: %s\n", failures ? "FAIL" : "OK");
    return failures;
}

int main(int argc, char **argv) {
    int failures = refuses_bad_graphs();
    for (int i = 1; i < argc; i++) failures += check(argv[i]);
    printf("%d failure(s)\n", failures);
    return failures != 0;
}
