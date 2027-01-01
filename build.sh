#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
source tools/env.sh
work="$(mktemp -d build/app.XXXXXX)"
mkdir -p "$work"/{classes,gen,dex} dist
mkdir -p "$work/assets"
cp assets/*.txt LICENSE "$work/assets/"
"$bt/aapt2" compile --dir res -o "$work/res.zip"
"$bt/aapt2" link -I "$sdk" --manifest AndroidManifest.xml --java "$work/gen" \
    -A "$work/assets" -o "$work/base.apk" "$work/res.zip"
find src "$work/gen" -name '*.java' | LC_ALL=C sort > "$work/sources"
javac -source 8 -target 8 -Xlint:-options -encoding UTF-8 -bootclasspath "$sdk:$bt/core-lambda-stubs.jar" \
    -d "$work/classes" @"$work/sources"
jar cf "$work/code.jar" -C "$work/classes" .
"$bt/d8" --release --min-api 22 --lib "$sdk" --output "$work/dex" "$work/code.jar"
zip -qj "$work/base.apk" "$work/dex/classes.dex"
"$bt/zipalign" -f 4 "$work/base.apk" "$work/aligned.apk"

# Default is a per-checkout testing key. Never distribute it.
if [[ -z "${SIGNING_STORE:-}" ]]; then
    mkdir -p signing
    SIGNING_STORE=signing/local.p12
    SIGNING_ALIAS=local
    if [[ ! -s "$SIGNING_STORE" ]]; then
        (umask 077
         openssl rand -hex 24 > signing/local.pass
         keytool -genkeypair -keystore "$SIGNING_STORE" -alias "$SIGNING_ALIAS" \
             -storepass:file signing/local.pass -storetype PKCS12 -dname "CN=Local Test" \
             -keyalg RSA -keysize 3072 -validity 10000)
    fi
    password=file:signing/local.pass
    name=tsukijiyokohamakana-local
else
    : "${SIGNING_ALIAS:?Set SIGNING_ALIAS}" "${SIGNING_PASSWORD:?Set SIGNING_PASSWORD}"
    name=tsukijiyokohamakana
    password=env:SIGNING_PASSWORD
fi
apk="dist/$name.apk"
"$bt/apksigner" sign --ks "$SIGNING_STORE" --ks-key-alias "$SIGNING_ALIAS" --ks-pass "$password" \
    --v1-signing-enabled true --v2-signing-enabled true --v4-signing-enabled false \
    --out "$apk" "$work/aligned.apk"
"$bt/apksigner" verify --verbose --min-sdk-version 22 "$apk"
"$bt/zipalign" -c 4 "$apk"
"$bt/aapt" dump permissions "$apk" > "$work/permissions"
if grep -q 'uses-permission' "$work/permissions"; then echo "Unexpected permission" >&2; exit 1; fi
"$bt/aapt" dump badging "$apk" > "$work/badging"
grep -Fq "package: name='$pkg'" "$work/badging"
grep -q "sdkVersion:'22'" "$work/badging"
echo "$apk"
