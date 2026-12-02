#!/data/user/0/com.agy/files/usr/bin/bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
export JAVA_HOME="/data/user/0/com.agy/files/usr/lib/jvm/java-21-openjdk"
export PATH="$JAVA_HOME/bin:/data/user/0/com.agy/files/usr/bin:$PATH"
ANDROID_JAR="/data/user/0/com.agy/files/usr/share/android-sdk/platforms/android-35/android.jar"

if [ ! -f "$ANDROID_JAR" ]; then
    echo "Missing android.jar at $ANDROID_JAR" >&2
    exit 1
fi

BUILD_DIR="$PROJECT_DIR/build"
GEN_DIR="$BUILD_DIR/gen"
OBJ_DIR="$BUILD_DIR/obj"
DEX_DIR="$BUILD_DIR/dex"
APK_DIR="$BUILD_DIR/apk"
KEYSTORE="$PROJECT_DIR/neon-stride-release.keystore"

rm -rf "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR" "$APK_DIR"
mkdir -p "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR" "$APK_DIR"

echo "[1/6] Generating R.java with aapt..."
aapt package -f -m \
    -J "$GEN_DIR" \
    -M "$PROJECT_DIR/AndroidManifest.xml" \
    -S "$PROJECT_DIR/res" \
    -I "$ANDROID_JAR"

echo "[2/6] Compiling Java sources with javac..."
find "$PROJECT_DIR/src" "$GEN_DIR" -name "*.java" > "$BUILD_DIR/sources.txt"
javac -encoding UTF-8 -source 1.8 -target 1.8 -Xlint:-options \
    -bootclasspath "$ANDROID_JAR" \
    -d "$OBJ_DIR" \
    @"$BUILD_DIR/sources.txt"

echo "[3/6] Compiling DEX bytecode with d8..."
find "$OBJ_DIR" -name "*.class" > "$BUILD_DIR/classes.txt"
d8 --release --min-api 24 \
    --lib "$ANDROID_JAR" \
    --output "$DEX_DIR" \
    $(cat "$BUILD_DIR/classes.txt")

echo "[4/6] Packaging base APK with aapt..."
UNSIGNED_APK="$APK_DIR/neon-stride-unsigned.apk"
ALIGNED_APK="$APK_DIR/neon-stride-aligned.apk"
FINAL_APK="$APK_DIR/neon-stride.apk"

aapt package -f \
    -M "$PROJECT_DIR/AndroidManifest.xml" \
    -S "$PROJECT_DIR/res" \
    -I "$ANDROID_JAR" \
    -F "$UNSIGNED_APK"

(
    cd "$DEX_DIR"
    aapt add "$UNSIGNED_APK" classes*.dex
)

echo "[5/6] Aligning APK with zipalign..."
zipalign -f -p 4 "$UNSIGNED_APK" "$ALIGNED_APK"

if [ ! -f "$KEYSTORE" ]; then
    echo "Generating signing keystore..."
    keytool -genkeypair -noprompt \
        -keystore "$KEYSTORE" \
        -alias neonstride \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass neonstride123 -keypass neonstride123 \
        -dname "CN=Neon Stride, OU=Games, O=Antigravity, C=US"
fi

echo "[6/6] Signing and verifying APK with apksigner..."
apksigner sign \
    --ks "$KEYSTORE" \
    --ks-key-alias neonstride \
    --ks-pass pass:neonstride123 \
    --key-pass pass:neonstride123 \
    --out "$FINAL_APK" \
    "$ALIGNED_APK"

apksigner verify --verbose "$FINAL_APK"
rm -f "$UNSIGNED_APK" "$ALIGNED_APK"
echo "APK built successfully: $FINAL_APK"
