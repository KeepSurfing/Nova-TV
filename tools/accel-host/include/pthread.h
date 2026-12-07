/* The part of pthread that cpu.c uses, over Win32, for the host check only (tools/accel-host). */
#ifndef NOVA_HOST_PTHREAD_H
#define NOVA_HOST_PTHREAD_H

#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <stdlib.h>

typedef HANDLE pthread_t;
typedef SRWLOCK pthread_mutex_t;
typedef CONDITION_VARIABLE pthread_cond_t;

static __inline int pthread_mutex_init(pthread_mutex_t *m, void *a) { (void)a; InitializeSRWLock(m); return 0; }
static __inline int pthread_mutex_destroy(pthread_mutex_t *m) { (void)m; return 0; }
static __inline int pthread_mutex_lock(pthread_mutex_t *m) { AcquireSRWLockExclusive(m); return 0; }
static __inline int pthread_mutex_unlock(pthread_mutex_t *m) { ReleaseSRWLockExclusive(m); return 0; }
static __inline int pthread_cond_init(pthread_cond_t *c, void *a) { (void)a; InitializeConditionVariable(c); return 0; }
static __inline int pthread_cond_destroy(pthread_cond_t *c) { (void)c; return 0; }
static __inline int pthread_cond_wait(pthread_cond_t *c, pthread_mutex_t *m) { SleepConditionVariableSRW(c, m, INFINITE, 0); return 0; }
static __inline int pthread_cond_signal(pthread_cond_t *c) { WakeConditionVariable(c); return 0; }
static __inline int pthread_cond_broadcast(pthread_cond_t *c) { WakeAllConditionVariable(c); return 0; }

typedef struct { void *(*start)(void *); void *arg; } host_start;
static DWORD WINAPI host_thread(LPVOID raw) {
    host_start s = *(host_start *)raw;
    free(raw);
    s.start(s.arg);
    return 0;
}
static __inline int pthread_create(pthread_t *t, void *a, void *(*start)(void *), void *arg) {
    host_start *s = malloc(sizeof *s);
    (void)a;
    if (!s) return 1;
    s->start = start;
    s->arg = arg;
    *t = CreateThread(NULL, 0, host_thread, s, 0, NULL);
    return *t ? 0 : 1;
}
static __inline int pthread_join(pthread_t t, void **r) { (void)r; WaitForSingleObject(t, INFINITE); CloseHandle(t); return 0; }

#endif
