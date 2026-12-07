#ifndef NOVA_CPU_H
#define NOVA_CPU_H

#include "graph.h"

typedef struct nova_cpu nova_cpu;

/* Takes ownership of the graph, also when it fails. Threads: 1 to 4. */
NOVA_HIDDEN nova_cpu *cpu_create(nova_graph *g, int threads);
/* [input] and [output] are real values; for INT8 the quantization is part of the run. */
NOVA_HIDDEN void cpu_run(nova_cpu *cpu, const float *input, float *output);
NOVA_HIDDEN size_t cpu_input_size(const nova_cpu *cpu);
NOVA_HIDDEN size_t cpu_output_size(const nova_cpu *cpu);
NOVA_HIDDEN void cpu_destroy(nova_cpu *cpu);
/* "neon" when the kernels were built with NEON, "scalar" elsewhere. */
NOVA_HIDDEN const char *cpu_kernels(void);

#endif
