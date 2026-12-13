#!/usr/bin/env bash
# Build the separate synthetic test APK. Does not contact the phone or network.
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${ANDROID_HOME:=$HOME/Library/Android/sdk}"
: "${JAVA_HOME:?Set JAVA_HOME to JDK 17}"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/build-tools/36.0.0:$PATH"
platform="$ANDROID_HOME/platforms/android-36/android.jar"
mkdir -p build
tmp=$(mktemp -d "$PWD/build/tests.XXXXXXXX")
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp"/{assets,target,classes,dex}
python3 app/shared.py "$@" --cases "$tmp/assets/cases.json"
cp app/test/market.png "$tmp/assets/"
say -v Samantha -o "$tmp/en.aiff" 'The quick brown fox jumps over the lazy dog.'
say -v Anna -o "$tmp/de.aiff" 'Mein Fahrrad ist blau. Wie spät ist es?'
for lang in en de; do
    ffmpeg -hide_banner -loglevel error -i "$tmp/$lang.aiff" -ar 16000 -ac 1 -f s16le "$tmp/assets/$lang.raw"
done
ffmpeg -hide_banner -loglevel error -i "$tmp/en.aiff" -ar 44100 -ac 2 "$tmp/assets/test.wav"
ffmpeg -hide_banner -loglevel error -i "$tmp/en.aiff" -ar 48000 -ac 2 -c:a aac "$tmp/assets/test.m4a"
aapt2 compile --dir app/res -o "$tmp/resources.zip"
aapt2 link -I "$platform" --manifest app/AndroidManifest.xml --java "$tmp/gen" \
    -o "$tmp/base.apk" "$tmp/resources.zip"
javac --release 8 -encoding UTF-8 -cp "$platform" -d "$tmp/target" \
    "$tmp/gen/de/emin/agentphone/R.java" app/src/de/emin/agentphone/*.java
javac --release 8 -encoding UTF-8 -cp "$platform:$tmp/target" -d "$tmp/classes" app/test/{ComposerTest,PersonalTest,ParityTest,AttachmentTest,LongVoiceTest,VisionTest,PhotoChatTest}.java
jar cf "$tmp/tests.jar" -C "$tmp/classes" .
d8 --min-api 29 --lib "$platform" --classpath "$tmp/target" --output "$tmp/dex" "$tmp/tests.jar"
aapt2 link -I "$platform" --manifest app/test/AndroidManifest.xml -A "$tmp/assets" -o "$tmp/unsigned.apk"
zip -jq "$tmp/unsigned.apk" "$tmp/dex/classes.dex"
zipalign -f 4 "$tmp/unsigned.apk" "$tmp/aligned.apk"
printf 'android\n' | apksigner sign --ks "$HOME/.android/debug.keystore" --ks-key-alias androiddebugkey \
    --ks-pass stdin --out "$tmp/tests.apk" "$tmp/aligned.apk"
apksigner verify "$tmp/tests.apk"
mv "$tmp/tests.apk" build/tests.apk
