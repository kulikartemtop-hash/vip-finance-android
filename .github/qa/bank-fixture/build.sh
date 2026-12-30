#!/usr/bin/env bash
set -euo pipefail
dir="$(mktemp -d)"
root="$PWD/.github/qa/bank-fixture"
tools="$ANDROID_HOME/build-tools/37.0.0"
jar="$ANDROID_HOME/platforms/android-36/android.jar"
mkdir "$dir/classes" "$dir/dex"
"$tools/aapt2" link -I "$jar" --manifest "$root/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 35 -o "$dir/fixture-unsigned.apk"
javac --release 8 -classpath "$jar" -d "$dir/classes" "$root/PostActivity.java"
"$tools/d8" --min-api 26 --lib "$jar" --output "$dir/dex" "$dir/classes/ru/vtb24/mobilebanking/android/PostActivity.class"
(cd "$dir/dex"; zip -q "$dir/fixture-unsigned.apk" classes.dex)
"$tools/zipalign" -f 4 "$dir/fixture-unsigned.apk" "$dir/fixture-aligned.apk"
"$tools/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --out "$1" "$dir/fixture-aligned.apk"
