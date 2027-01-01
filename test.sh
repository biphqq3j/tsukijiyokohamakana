#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
source tools/env.sh
tmp="$(mktemp -d build/tests.XXXXXX)"
javac --release 8 -Xlint:-options -encoding UTF-8 -classpath "$sdk" -d "$tmp" \
    "$src"/{Engine,Lexicon,Targets,Handset}.java tests/Checks.java
java -cp "$tmp:$sdk" "$pkg.Checks"
python3 tests/policy.py
if [[ -n "${API22_JAR:-}" ]]; then
    "$bt/aapt2" compile --dir res -o "$tmp/res.zip"
    "$bt/aapt2" link -I "$sdk" --manifest AndroidManifest.xml --java "$tmp/gen" \
        -A assets -o "$tmp/stub.apk" "$tmp/res.zip"
    find src "$tmp/gen" -name '*.java' > "$tmp/sources"
    javac -source 8 -target 8 -Xlint:-options -encoding UTF-8 \
        -bootclasspath "$API22_JAR:$bt/core-lambda-stubs.jar" -d "$tmp/api22" @"$tmp/sources"
    echo "API 22 compilation passed"
fi
