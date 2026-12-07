#ifndef NOVA_NNAPI_H
#define NOVA_NNAPI_H

#include "graph.h"

typedef struct nova_nn nova_nn;

/* "runtime\t<feature level>" then one "name\ttype\tversion\tfeature level" per device. NULL with an exception. */
NOVA_HIDDEN jobjectArray nn_devices(JNIEnv *env);
/* Which operations of the graph the named driver says it takes. Takes ownership of the graph. */
NOVA_HIDDEN jbooleanArray nn_supported(JNIEnv *env, const char *device, nova_graph *g);
/*
 * Compiles the graph for the named device and for no other: the reference CPU of NNAPI is never added, so nothing can
 * fall back unnoticed. Takes ownership of the graph. NULL with an exception "stage: CODE".
 */
NOVA_HIDDEN nova_nn *nn_compile(JNIEnv *env, const char *device, nova_graph *g);
/* times: whole execution, compute call alone, time on hardware as the driver reports it (-1 when it does not). */
NOVA_HIDDEN int nn_run(JNIEnv *env, nova_nn *nn, const float *input, float *output, int64_t times[3]);
NOVA_HIDDEN size_t nn_input_size(const nova_nn *nn);
NOVA_HIDDEN size_t nn_output_size(const nova_nn *nn);
NOVA_HIDDEN void nn_destroy(nova_nn *nn);

#endif
