#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-$HOME/.android-sdk}
export PATH="$sdk/build-tools/35.0.0:$PATH"
jar="$sdk/platforms/android-35/android.jar"
mkdir -p out
work=$(mktemp -d out/build.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
mkdir "$work/classes" "$work/dex"
aapt2 compile --dir res -o out/resources.zip
aapt2 link -I "$jar" --manifest AndroidManifest.xml -o out/base.apk out/resources.zip
javac --release 11 -cp "$jar" -d "$work"/classes src/*.java
d8 --lib "$jar" --min-api 26 --output "$work"/dex "$work"/classes/org/firstlight/sunrise/*.class
(cd "$work"/dex && jar uf ../../base.apk classes.dex)
zipalign -f 4 out/base.apk out/aligned.apk
umask 077
if [[ ! -f signing.p12 ]]; then
  openssl rand -hex 24 > signing.pass
  keytool -genkeypair -keystore signing.p12 -storepass:file signing.pass -alias sunrise -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=First Light"
fi
apksigner sign --ks signing.p12 --ks-pass file:signing.pass --out FirstLight.apk out/aligned.apk
apksigner verify --verbose FirstLight.apk
