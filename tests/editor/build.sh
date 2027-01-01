#!/usr/bin/env bash
# Requires the local testing key created by ./build.sh. No device access.
set -eu
cd "$(dirname "$0")/../.."
source tools/env.sh
work="$(mktemp -d build/editor.XXXXXX)"
mkdir -p "$work/classes" "$work/dex"
"$bt/aapt2" link -I "$sdk" --manifest tests/editor/AndroidManifest.xml -o "$work/base.apk"
javac -source 8 -target 8 -Xlint:-options -encoding UTF-8 -bootclasspath "$sdk" \
    -d "$work/classes" tests/editor/Field.java
jar cf "$work/code.jar" -C "$work/classes" .
"$bt/d8" --release --min-api 22 --lib "$sdk" --output "$work/dex" "$work/code.jar"
zip -qj "$work/base.apk" "$work/dex/classes.dex"
"$bt/zipalign" -f 4 "$work/base.apk" "$work/aligned.apk"
"$bt/apksigner" sign --ks signing/local.p12 --ks-key-alias local --ks-pass file:signing/local.pass \
    --out build/editor.apk "$work/aligned.apk"
