#!/usr/bin/env bash
set -euo pipefail

SDK=/opt/android-sdk
BUILD_TOOLS="$SDK/build-tools/35.0.0"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"

DIR="$(cd "$(dirname "$0")" && pwd)"
OUT="$DIR/build"
rm -rf "$OUT"
mkdir -p "$OUT/compiled_res" "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "1) Compiling resources with aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir "$DIR/res" -o "$OUT/compiled_res.zip"

echo "2) Linking resources and generating R.java..."
"$BUILD_TOOLS/aapt2" link \
  -o "$OUT/app-unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$DIR/AndroidManifest.xml" \
  --java "$OUT/gen" \
  --auto-add-overlay \
  "$OUT/compiled_res.zip"

echo "3) Compiling Java sources..."
javac --release 11 -encoding UTF-8 \
  -cp "$ANDROID_JAR" \
  -d "$OUT/classes" \
  $(find "$DIR/src" "$OUT/gen" -name '*.java')

echo "4) Converting bytecode to DEX with d8..."
"$BUILD_TOOLS/d8" \
  --min-api 26 \
  --lib "$ANDROID_JAR" \
  --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

echo "5) Adding classes.dex to APK..."
(cd "$OUT/dex" && zip -q "$OUT/app-unsigned.apk" classes.dex)

echo "6) Aligning APK with zipalign..."
"$BUILD_TOOLS/zipalign" -f -p 4 "$OUT/app-unsigned.apk" "$OUT/app-aligned.apk"

KEYSTORE="$OUT/debug.jks"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storepass android \
    -keypass android \
    -alias androiddebugkey \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Uong Nuoc,O=WaterTracker,C=VN" >/dev/null 2>&1
fi

echo "7) Signing APK with apksigner..."
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --ks-key-alias androiddebugkey \
  --key-pass pass:android \
  --out "$OUT/UongNuoc.apk" \
  "$OUT/app-aligned.apk"

echo "8) Verifying APK signature..."
"$BUILD_TOOLS/apksigner" verify --verbose "$OUT/UongNuoc.apk" | head -n 6
ls -lh "$OUT/UongNuoc.apk"
