/* mkalloc: arena allocator for Unity 2017 libunity.so on new Android.
   Keeps all UnityDefaultAllocator memory inside one contiguous range so the
   5-slot (4 GB each) address lookup table never overflows. */
#include "dlmalloc.c"

void *malloc(size_t);
void free(void *);
void *calloc(size_t, size_t);
void *realloc(void *, size_t);
void *memalign(size_t, size_t);
void *mmap(void *, size_t, int, int, int, long);
int munmap(void *, size_t);
int __android_log_print(int, const char *, const char *, ...);

#define GB4 (1UL << 32)
static mspace g_ms;
static char *g_lo, *g_hi;
static volatile int g_state; /* 0 = not init, 1 = initializing, 2 = done */

static void arena_init(void) {
    static const unsigned long sizes[] = { 12UL << 30, 8UL << 30, 4UL << 30, 2UL << 30, 1UL << 30, 512UL << 20 };
    for (unsigned i = 0; i < sizeof(sizes) / sizeof(sizes[0]); i++) {
        unsigned long sz = sizes[i];
        unsigned long al = sz >= GB4 ? GB4 : sz;      /* alignment: keep window inside few 4GB slots */
        unsigned long req = sz + al;
        char *p = (char *)mmap(0, req, 3 /*RW*/, 0x22 | 0x4000 /*PRIVATE|ANON|NORESERVE*/, -1, 0);
        if (p == (char *)-1L || p == 0) continue;
        char *a = (char *)(((unsigned long)p + al - 1) & ~(al - 1));
        if (a > p) munmap(p, (size_t)(a - p));
        char *end = p + req, *aend = a + sz;
        if (end > aend) munmap(aend, (size_t)(end - aend));
        mspace ms = create_mspace_with_base(a, sz, 1);
        if (!ms) { munmap(a, sz); continue; }
        g_lo = a; g_hi = aend; g_ms = ms;
        __android_log_print(5, "MKALLOC", "arena %p-%p (%lu MB)", a, aend, sz >> 20);
        return;
    }
    __android_log_print(6, "MKALLOC", "arena reservation failed, falling back to libc malloc");
}

static inline int ready(void) {
    if (__atomic_load_n(&g_state, __ATOMIC_ACQUIRE) == 2) return g_ms != 0;
    int expected = 0;
    if (__atomic_compare_exchange_n(&g_state, &expected, 1, 0, __ATOMIC_ACQ_REL, __ATOMIC_ACQUIRE)) {
        arena_init();
        __atomic_store_n(&g_state, 2, __ATOMIC_RELEASE);
    } else {
        while (__atomic_load_n(&g_state, __ATOMIC_ACQUIRE) != 2) sched_yield();
    }
    return g_ms != 0;
}

static inline int mine(void *p) { return (char *)p >= g_lo && (char *)p < g_hi; }

__attribute__((visibility("default"))) void *mk_mal(size_t n) {
    if (ready()) { void *p = mspace_malloc(g_ms, n); if (p) return p; }
    return malloc(n);
}

__attribute__((visibility("default"))) void mkfr(void *p) {
    if (!p) return;
    if (g_ms && mine(p)) mspace_free(g_ms, p); else free(p);
}

__attribute__((visibility("default"))) void *mk_cal(size_t a, size_t b) {
    if (ready()) { void *p = mspace_calloc(g_ms, a, b); if (p) return p; }
    return calloc(a, b);
}

__attribute__((visibility("default"))) void *mk_memal(size_t al, size_t n) {
    if (ready()) { void *p = mspace_memalign(g_ms, al, n); if (p) return p; }
    return memalign(al, n);
}

__attribute__((visibility("default"))) void *mk_real(void *p, size_t n) {
    if (!p) return mk_mal(n);
    if (g_ms && mine(p)) {
        if (n == 0) { mspace_free(g_ms, p); return 0; }
        void *q = mspace_realloc(g_ms, p, n);
        if (q) return q;
        q = malloc(n);
        if (q) {
            size_t old = mspace_usable_size(p);
            memcpy(q, p, old < n ? old : n);
            mspace_free(g_ms, p);
        }
        return q;
    }
    return realloc(p, n);
}
