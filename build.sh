#!/bin/sh
# Builds dist/PlayLinkPatcher-win64.zip and dist/PlayLinkPatcher-linux-x64.tar.gz:
# binary + portable JRE + apktool + uber-apk-signer.
set -e
cd "$(dirname "$0")"
JRE_URL="https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.5%2B11/OpenJDK21U-jre_x64_windows_hotspot_21.0.5_11.zip"
JRE_LINUX_URL="https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.5%2B11/OpenJDK21U-jre_x64_linux_hotspot_21.0.5_11.tar.gz"
APKTOOL_URL="https://github.com/iBotPeaches/Apktool/releases/download/v2.10.0/apktool_2.10.0.jar"
SIGNER_URL="https://github.com/patrickfav/uber-apk-signer/releases/download/v1.3.0/uber-apk-signer-1.3.0.jar"

mkdir -p cache dist
[ -f cache/jre.zip ] || curl -fL -o cache/jre.zip "$JRE_URL"
[ -f cache/jre-linux.tar.gz ] || curl -fL -o cache/jre-linux.tar.gz "$JRE_LINUX_URL"
[ -f cache/apktool.jar ] || curl -fL -o cache/apktool.jar "$APKTOOL_URL"
[ -f cache/uber-apk-signer.jar ] || curl -fL -o cache/uber-apk-signer.jar "$SIGNER_URL"

mkdir -p dist/classes
javac -encoding UTF-8 -d dist/classes desktop/Wizard.java
jar cf dist/wizard.jar -C dist/classes .
OUT=dist/PlayLinkPatcher
rm -rf "$OUT" && mkdir -p "$OUT/tools" "$OUT/licenses"
GOOS=windows GOARCH=amd64 go build -trimpath -ldflags "-s -w -H=windowsgui" -o "$OUT/PlayLinkPatcher.exe" .
cp dist/wizard.jar cache/apktool.jar cache/uber-apk-signer.jar "$OUT/tools/"
(cd "$OUT" && unzip -q ../../cache/jre.zip && mv jdk-*-jre runtime)
cp LICENSE "$OUT/licenses/PlayLinkPatcher-LICENSE.txt"
cp licenses/* "$OUT/licenses/" 2>/dev/null || true
cp desktop/README.md "$OUT/README.md"
(cd dist && rm -f PlayLinkPatcher-win64.zip && zip -qr PlayLinkPatcher-win64.zip PlayLinkPatcher)
echo "dist/PlayLinkPatcher-win64.zip"

OUT=dist/playlink-patcher-linux
rm -rf "$OUT" && mkdir -p "$OUT/tools" "$OUT/licenses"
GOOS=linux GOARCH=amd64 CGO_ENABLED=0 go build -trimpath -ldflags "-s -w" -o "$OUT/playlink-patcher" .
cp dist/wizard.jar cache/apktool.jar cache/uber-apk-signer.jar "$OUT/tools/"
(cd "$OUT" && tar xzf ../../cache/jre-linux.tar.gz && mv jdk-*-jre runtime)
cp LICENSE "$OUT/licenses/PlayLinkPatcher-LICENSE.txt"
cp licenses/* "$OUT/licenses/" 2>/dev/null || true
cp desktop/README.md "$OUT/README.md"
(cd dist && rm -f PlayLinkPatcher-linux-x64.tar.gz && tar czf PlayLinkPatcher-linux-x64.tar.gz playlink-patcher-linux)
echo "dist/PlayLinkPatcher-linux-x64.tar.gz"
