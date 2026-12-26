#!/usr/bin/env bash
# Usage: scripts/check.sh [out-dir]   (default: build/check in the repository)
# Builds an unsigned APK (aapt2, javac, d8, zip, zipalign), then compiles and runs every
# JVM test in tests/ against the Android-free sources. Stops at the first failure.
# Needs ANDROID_HOME or ANDROID_SDK_ROOT with platforms;android-35 and build-tools;35.0.0,
# plus a JDK and zip on PATH. No signing key is used.
set -euo pipefail

ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[[ -n "$SDK" ]] || { echo "check.sh: set ANDROID_HOME or ANDROID_SDK_ROOT to the Android SDK" >&2; exit 2; }
BT="$SDK/build-tools/35.0.0"
PL="$SDK/platforms/android-35/android.jar"
[[ -x "$BT/aapt2" && -x "$BT/d8" && -x "$BT/zipalign" ]] || { echo "check.sh: build-tools;35.0.0 not found in $SDK" >&2; exit 2; }
[[ -f "$PL" ]] || { echo "check.sh: platforms;android-35 not found in $SDK" >&2; exit 2; }
for tool in java javac zip; do
    command -v "$tool" > /dev/null || { echo "check.sh: $tool not found on PATH" >&2; exit 2; }
done

# The output dir is wiped on every run, so only reuse an empty dir or one this script created.
OUT="${1:-$ROOT/build/check}"
MARKER=.check-output
if [[ -e "$OUT" && ! -e "$OUT/$MARKER" ]] && ! rmdir -- "$OUT" 2> /dev/null; then
    echo "check.sh: refusing to wipe $OUT: it is not empty and was not created by check.sh" >&2
    exit 2
fi
rm -rf -- "$OUT"
mkdir -p "$OUT"/{classes,dex,gen,tests}
: > "$OUT/$MARKER"
OUT=$(cd "$OUT" && pwd -P)
cd "$ROOT"
echo "SDK $SDK, $(javac -version 2>&1)"

sed 's/<manifest /<manifest package="id.dot.launcher" android:versionCode="99" android:versionName="dev" /' app/src/main/AndroidManifest.xml > "$OUT/AndroidManifest.xml"
"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$PL" --manifest "$OUT/AndroidManifest.xml" -o "$OUT/base.apk" --java "$OUT/gen" "$OUT/res.zip"
mapfile -t SOURCES < <(find app/src/main/java "$OUT/gen" -name '*.java')
javac -nowarn -source 8 -target 8 -bootclasspath "$PL:$BT/core-lambda-stubs.jar" -d "$OUT/classes" "${SOURCES[@]}" > "$OUT/javac.log" 2>&1 || { cat "$OUT/javac.log"; exit 1; }
mapfile -t CLASSES < <(find "$OUT/classes" -name '*.class')
"$BT/d8" --release --lib "$PL" --min-api 26 --output "$OUT/dex" "${CLASSES[@]}"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
echo "BUILD OK"

J=app/src/main/java/id/dot/launcher
mapfile -t PURE < <(LC_ALL=C grep -LE '^import android\.|(^|[^.A-Za-z_])android\.[a-z]+\.' "$J"/*.java)
javac -nowarn -d "$OUT/tests" "${PURE[@]}" tests/*.java > "$OUT/t.log" 2>&1 || { cat "$OUT/t.log"; exit 1; }
for t in tests/*.java; do
    name=$(basename "$t" .java)
    java -cp "$OUT/tests" "id.dot.launcher.$name" > "$OUT/t.log" 2>&1 || { echo "FAIL $name"; cat "$OUT/t.log"; exit 1; }
    tail -n 1 "$OUT/t.log"
done
echo "TESTS OK"
