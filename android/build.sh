#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p src/main/{assets,jniLibs/arm64-v8a} build/core
cp ../assets/libmkal.so src/main/assets/
cp ../LICENSE src/main/assets/PlayLinkPatcher-LICENSE.txt
cp ../{elfpatch,translate,axml}.go ../translations/wordhunters_pl.json core/* build/core/
(
 cd build/core
 mv mobile.go.in mobile.go
 mv manifest_test.go.in manifest_test.go
 echo '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="test.playlink"><uses-sdk android:minSdkVersion="16" android:targetSdkVersion="21"/><application android:extractNativeLibs="false"/></manifest>' > AndroidManifest.xml
 "$ANDROID_HOME/build-tools/35.0.0/aapt2" link -I "$ANDROID_HOME/platforms/android-35/android.jar" --manifest AndroidManifest.xml -o sample.apk
 go test -v .
 export CC="$ANDROID_HOME/ndk/27.2.12479018/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android28-clang"
 CGO_ENABLED=1 GOOS=android GOARCH=arm64 go build -buildmode=c-shared -o ../../src/main/jniLibs/arm64-v8a/libcore.so .
 "$ANDROID_HOME/ndk/27.2.12479018/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-nm" -D ../../src/main/jniLibs/arm64-v8a/libcore.so | grep Java_pl_playlink_patcher_Engine_transform
)
keytool -genkeypair -alias fixture -keyalg RSA -keysize 2048 -validity 365 -dname "CN=Local Fixture" -storepass testing -keystore build/core/fixture.p12 -storetype PKCS12 2>/dev/null || test -f build/core/fixture.p12
gradle --no-daemon assembleDebug testDebugUnitTest
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose build/outputs/apk/debug/*.apk
