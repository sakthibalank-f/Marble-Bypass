#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK}"
bt="${BUILD_TOOLS:-$ANDROID_HOME/build-tools/36.0.0}"
api="${ANDROID_JAR:-$ANDROID_HOME/platforms/android-36/android.jar}"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work"/{classes,gen,dex} build
"$bt/aapt2" compile --dir res -o "$work/res.zip"
"$bt/aapt2" link -o "$work/app.apk" -I "$api" --manifest AndroidManifest.xml --java "$work/gen" "$work/res.zip"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -encoding UTF-8 -classpath "$api" -d "$work/classes" $(find src "$work/gen" -name '*.java')
"$bt/d8" --release --min-api 33 --lib "$api" --output "$work/dex" $(find "$work/classes" -name '*.class')
(cd "$work/dex"; zip -q -X "$work/app.apk" classes.dex)
"$bt/zipalign" -f -p 4 "$work/app.apk" build/unsigned.apk
if [[ -n "${KEYSTORE:-}" ]]; then
  flags=()
  if [[ -n "${KS_PASS:-}" ]]; then flags+=(--ks-pass env:KS_PASS); fi
  "$bt/apksigner" sign --ks "$KEYSTORE" "${flags[@]}" --v4-signing-enabled false --out build/MarbleBypass.apk build/unsigned.apk
  "$bt/apksigner" verify --verbose --print-certs build/MarbleBypass.apk
fi
