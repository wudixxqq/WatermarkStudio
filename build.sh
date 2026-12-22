#!/bin/bash
# 水印工坊 构建脚本（纯 aapt2 + javac + d8，不依赖 Gradle）
set -e
SDK=/usr/lib/android-sdk
BT=$SDK/build-tools/35.0.0
PLATFORM=$SDK/platforms/android-35/android.jar
cd "$(dirname "$0")"

rm -rf build
mkdir -p build/gen build/classes build/dex

echo "[1/6] 编译资源"
$BT/aapt2 compile --dir res -o build/res.zip

echo "[2/6] 链接资源"
$BT/aapt2 link -o build/base.apk \
  -I "$PLATFORM" \
  --manifest AndroidManifest.xml \
  -R build/res.zip \
  --java build/gen \
  --min-sdk-version 24 \
  --target-sdk-version 34 \
  --version-code 8 \
  --version-name 1.7 \
  --auto-add-overlay

echo "[3/6] 编译 Java"
javac -encoding UTF-8 -source 8 -target 8 -nowarn \
  -bootclasspath "$PLATFORM" \
  -classpath build/gen \
  -d build/classes \
  $(find java build/gen -name '*.java')

echo "[4/6] 转 dex"
cd build/classes && jar cf ../classes.jar . && cd ../..
$BT/d8 --release --min-api 24 --lib "$PLATFORM" --output build/dex build/classes.jar

echo "[5/6] 打包"
cp build/base.apk build/unaligned.apk
cd build && zip -q -j unaligned.apk dex/classes.dex && cd ..
# 资源文件用 zip 追加，保证 APK 内路径为 assets/... 正斜杠格式
if [ -d assets ]; then
  zip -q -r build/unaligned.apk assets
fi
$BT/zipalign -f -p 4 build/unaligned.apk build/aligned.apk

echo "[6/6] 签名"
if [ ! -f keystore.jks ]; then
  keytool -genkeypair -keystore keystore.jks -alias zaka -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass zakazaka -keypass zakazaka \
    -dname "CN=Zaka, O=Zaka, C=CN" >/dev/null 2>&1
fi
$BT/apksigner sign --ks keystore.jks --ks-pass pass:zakazaka --key-pass pass:zakazaka \
  --ks-key-alias zaka --v1-signing-enabled true --v2-signing-enabled true \
  --out build/水印工坊.apk build/aligned.apk
$BT/apksigner verify --print-certs build/水印工坊.apk | head -3

ls -lh build/水印工坊.apk
echo "BUILD_OK"
