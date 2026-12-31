#!/usr/bin/env bash
set -euo pipefail
dir="$(mktemp -d)"
root="$PWD/.github/qa/bank-fixture"
tools="$ANDROID_HOME/build-tools/37.0.0"
jar="$ANDROID_HOME/platforms/android-36/android.jar"
mkdir "$dir/classes" "$dir/dex"
manifest="$root/AndroidManifest.xml"
if [[ "${2:-vtb}" == "tbank" ]]; then
  sed 's/package="ru.vtb24.mobilebanking.android"/package="com.idamob.tinkoff.android"/;s/android:name=".PostActivity"/android:name="ru.vtb24.mobilebanking.android.PostActivity"/' "$manifest" > "$dir/tbank-manifest.xml"
  manifest="$dir/tbank-manifest.xml"
fi
"$tools/aapt2" link -I "$jar" --manifest "$manifest" --min-sdk-version 26 --target-sdk-version 35 -o "$dir/fixture-unsigned.apk"
javac --release 8 -classpath "$jar" -d "$dir/classes" "$root/PostActivity.java"
"$tools/d8" --min-api 26 --lib "$jar" --output "$dir/dex" "$dir/classes/ru/vtb24/mobilebanking/android/PostActivity.class"
(cd "$dir/dex"; zip -q "$dir/fixture-unsigned.apk" classes.dex)
"$tools/zipalign" -f 4 "$dir/fixture-unsigned.apk" "$dir/fixture-aligned.apk"
keytool -genkeypair -noprompt -keystore "$dir/fixture.keystore" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Synthetic QA Fixture" >/dev/null 2>&1
"$tools/apksigner" sign --ks "$dir/fixture.keystore" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --out "$1" "$dir/fixture-aligned.apk"
