#include <stddef.h>
typedef long ssize_t;
void *memset(void *, int, size_t);
void *memcpy(void *, const void *, size_t);
void abort(void);
int sched_yield(void);
