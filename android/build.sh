#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p src/main/{assets,jniLibs/arm64-v8a} build/core
cp ../assets/libmkal.so src/main/assets/
cp ../{elfpatch,translate,axml}.go ../translations/wordhunters_pl.json core/* build/core/
(
 cd build/core
 mv mobile.go.in mobile.go
 go test .
 export CC="$ANDROID_HOME/ndk/27.2.12479018/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android28-clang"
 CGO_ENABLED=1 GOOS=android GOARCH=arm64 go build -buildmode=c-shared -o ../../src/main/jniLibs/arm64-v8a/libcore.so .
 "$ANDROID_HOME/ndk/27.2.12479018/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-nm" -D ../../src/main/jniLibs/arm64-v8a/libcore.so | grep Java_pl_playlink_patcher_Engine_transform
)
gradle --no-daemon assembleDebug testDebugUnitTest
