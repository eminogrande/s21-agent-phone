#!/usr/bin/env bash
# Rebuild the offline S21 app with Android SDK tools; no Gradle or Play services.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:=$HOME/Library/Android/sdk}"
ndk="$ANDROID_HOME/ndk/27.1.12297006"
tools="$ANDROID_HOME/build-tools/36.0.0"
platform="$ANDROID_HOME/platforms/android-36/android.jar"
export PATH="$ANDROID_HOME/cmake/3.22.1/bin:$tools:$PATH"
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi

mkdir -p build
rev=72a780e6a6b5e64aee96379f67765760003d7948
if [[ ! -f build/llama.tar.gz ]]; then
    curl -fLsS --proto '=https' --proto-redir '=https' --retry 3 \
        "https://codeload.github.com/ggml-org/llama.cpp/tar.gz/$rev" -o build/llama.tar.gz.part
    mv build/llama.tar.gz.part build/llama.tar.gz
fi
echo 'ae4c18b66e8aaadd435fdb9984ebd2e44527c90031422cb5d5f28d86103c568a  build/llama.tar.gz' | shasum -a 256 -c -
if [[ ! -f "build/ll/.$rev" ]]; then
    mkdir -p build/ll
    tar -xzf build/llama.tar.gz --strip-components 1 -C build/ll
    touch "build/ll/.$rev"
fi

cmake -S app/native -B build/arm64 -G Ninja -DLLAMA_DIR="$PWD/build/ll" \
    -DCMAKE_BUILD_TYPE=Release -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-29 -DANDROID_STL=c++_static \
    -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON
cmake --build build/arm64 --target agentchat -j 4

tmp=$(mktemp -d "$PWD/build/apk.XXXXXXXX")
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/classes" "$tmp/lib/arm64-v8a" "$tmp/assets"
aapt2 compile --dir app/res -o "$tmp/resources.zip"
aapt2 link -I "$platform" --manifest app/AndroidManifest.xml --java "$tmp/gen" \
    -o "$tmp/base.apk" "$tmp/resources.zip"
javac --release 8 -encoding UTF-8 -cp "$platform" -d "$tmp/classes" \
    "$tmp/gen/de/emin/agentphone/R.java" app/src/de/emin/agentphone/*.java
jar cf "$tmp/app.jar" -C "$tmp/classes" .
d8 --min-api 29 --lib "$platform" --output "$tmp" "$tmp/app.jar"
cp build/ll/LICENSE "$tmp/assets/llama-license.txt"
"$ndk"/toolchains/llvm/prebuilt/*/bin/llvm-strip -o "$tmp/lib/arm64-v8a/libagentchat.so" build/arm64/libagentchat.so
(cd "$tmp" && zip -q -0 base.apk classes.dex lib/arm64-v8a/libagentchat.so assets/llama-license.txt)
zipalign -P 16 -f 4 "$tmp/base.apk" "$tmp/aligned.apk"

# Local development signing only. Never put a signing key in the checkout.
keystore="$HOME/.android/debug.keystore"
if [[ ! -f "$keystore" ]]; then
    mkdir -p "$HOME/.android"
    (umask 077; keytool -genkeypair -keystore "$keystore" -alias androiddebugkey -storepass android \
        -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Android Debug,O=Android,C=US')
fi
printf 'android\n' | apksigner sign --ks "$keystore" --ks-key-alias androiddebugkey --ks-pass stdin \
    --out "$tmp/agent.apk" "$tmp/aligned.apk"
apksigner verify "$tmp/agent.apk"
zipalign -c -P 16 4 "$tmp/agent.apk"
mv "$tmp/agent.apk" build/agent.apk
ls -lh build/agent.apk
