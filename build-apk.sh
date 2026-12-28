#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
: "${SDK:?Set ANDROID_HOME or ANDROID_SDK_ROOT first}"
BT="${BUILD_TOOLS_DIR:-$SDK/build-tools/35.0.0}"
PL="$SDK/platforms/android-35/android.jar"
OUT=build/manual
mkdir -p "$OUT"/{classes,dex,res}
sed 's/<manifest /<manifest package="id.dot.launcher" android:versionCode="26" android:versionName="4.1.1" /' app/src/main/AndroidManifest.xml > "$OUT/AndroidManifest.xml"
"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/resources.zip"
"$BT/aapt2" link -I "$PL" --manifest "$OUT/AndroidManifest.xml" -o "$OUT/base.apk" --java "$OUT/res" "$OUT/resources.zip"
mapfile -t SOURCES < <(find app/src/main/java "$OUT/res" -name '*.java')
javac -source 8 -target 8 -bootclasspath "$PL:$BT/core-lambda-stubs.jar" -d "$OUT/classes" "${SOURCES[@]}"
mapfile -t CLASSES < <(find "$OUT/classes" -name '*.class')
"$BT/d8" --release --lib "$PL" --min-api 26 --output "$OUT/dex" "${CLASSES[@]}"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
# DOT_UNSIGNED_ONLY=1 stops here: CI and the release build job never see a signing key.
if [[ "${DOT_UNSIGNED_ONLY:-}" == 1 ]]; then echo "Unsigned APK: $OUT/aligned.apk"; exit 0; fi
: "${DOT_KEYSTORE:?Set DOT_KEYSTORE to your own keystore path}"
: "${DOT_KEY_ALIAS:?Set DOT_KEY_ALIAS to the alias}"
# apksigner prompts for passwords unless DOT_KEYSTORE_PASSWORD / DOT_KEY_PASSWORD are set.
# env:NAME hands apksigner the variable name only, so no password reaches the command line or the log.
PASS_ARGS=()
if [[ -n "${DOT_KEYSTORE_PASSWORD:-}" ]]; then PASS_ARGS+=(--ks-pass env:DOT_KEYSTORE_PASSWORD); fi
if [[ -n "${DOT_KEY_PASSWORD:-}" ]]; then PASS_ARGS+=(--key-pass env:DOT_KEY_PASSWORD); fi
"$BT/apksigner" sign --ks "$DOT_KEYSTORE" --ks-key-alias "$DOT_KEY_ALIAS" ${PASS_ARGS[@]+"${PASS_ARGS[@]}"} --out "$OUT/DotLauncher.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose "$OUT/DotLauncher.apk"
