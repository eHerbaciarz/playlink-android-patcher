#!/bin/sh
# Builds assets/libmkal.so (arm64-v8a) with plain clang + lld, no Android NDK needed.
set -e
cd "$(dirname "$0")"
T="--target=aarch64-linux-android21 -ffreestanding -fPIC -nostdinc -isystem $(clang -print-resource-dir)/include"
# Link-time stubs only: the real libc/liblog/libstdc++ come from Android at runtime.
cat > stubs.c <<'S'
void *malloc(unsigned long n){return 0;} void free(void*p){} void *calloc(unsigned long a,unsigned long b){return 0;}
void *realloc(void*p,unsigned long n){return 0;} void *memalign(unsigned long a,unsigned long n){return 0;}
void *mmap(void*a,unsigned long b,int c,int d,int e,long f){return 0;} int munmap(void*a,unsigned long b){return 0;}
void *memset(void*a,int b,unsigned long c){return a;} void *memcpy(void*a,const void*b,unsigned long c){return a;}
void abort(void){} int sched_yield(void){return 0;}
S
echo 'int __android_log_print(int a,const char*b,const char*c,...){return 0;}' > logstub.c
echo 'void __mk_dummy_stdcxx(void){}' > cxxstub.c
mkdir -p stub
clang $T -shared -nostdlib -fuse-ld=lld -Wl,-soname,libc.so stubs.c -o stub/libc.so
clang $T -shared -nostdlib -fuse-ld=lld -Wl,-soname,liblog.so logstub.c -o stub/liblog.so
clang $T -shared -nostdlib -fuse-ld=lld -Wl,-soname,libstdc++.so cxxstub.c -o stub/libstdc++.so
clang $T -O2 -include prelude.h -include dlcfg.h -fvisibility=hidden -shared -nostdlib -fuse-ld=lld \
  -Wl,-soname,libmkal.so -Wl,--hash-style=both -Wl,-z,max-page-size=16384 -Wl,-z,now -Wl,--no-undefined \
  -Wl,--no-as-needed -Lstub -lc -llog -lstdc++ mkalloc.c -o ../../assets/libmkal.so
rm -rf stub stubs.c logstub.c cxxstub.c
echo "built ../../assets/libmkal.so"
