# Pocket Agent on RestlessOS

This is an ordinary, removable arm64 Android app. It does not require root, a Google account, or a change of operating system. Try it from the existing launcher first.

- **Idle:** no foreground service, boot receiver, network permission or polling. Battery and help requests use Android directly. The app opens the model only for a chat turn, releases it after the response, and requests cancellation when the activity stops. Android may retain the process and cached file pages. Actual idle drain and temperature need phone measurements.
- **Chat:** 30 messages stored in private app preferences, with backup disabled. The latest exchange is included when it fits. The triangle sends; Enter inserts a newline. A vertical drag in the conversation requests keyboard dismissal without a jump to the bottom. The button matches the single-line field and stays at its lower edge for multiline drafts; during generation **■** stops and keeps the partial answer. Switching away from the app also interrupts generation. No service keeps the phone busy in the background. Tap **Clear** twice to remove the local conversation. Restoring chat never resubmits a message.
- **Long messages:** input no longer silently stops at 2,000 characters. The formatted UTF-8 prompt must fit 32,768 bytes and 7,168 input tokens, including instructions. Oversized requests get an explicit error. With up to 1,024 more tokens for the answer (formerly 96), the total context stays within 8,192 tokens. A visible limit notice suggests typing “continue”. Continuation uses the previous response as context, not a saved inference session.
- **Formatting:** new text appears progressively. Completed assistant replies, including older ones, render simple headings, emphasis, bullets and code with native Android text styling. User text is literal. No HTML, remote images or clickable generated actions.
- **Tools:** try “Show my battery” or “What can you do?”. Typing “Install F-Droid” opens the official website in a browser, not an automatic install. Only direct input can open it. Model output is text and cannot trigger actions.
- **Open apps:** type “Open Brave”, “Open App Store”, “Open Signal”, “Open WhatsApp”, “Open F-Droid” or “Open Tarkh”. Android opens the installed app. Pocket Agent cannot see conversations, sign in, or send messages. Account setup happens inside each messenger.
- **Model and counters:** tap the model name. Pocket Agent supports only LFM3 1.7B Uncensored; Tarkh’s model is separate. Saved chat totals count each stored message body with the model’s vocabulary, without template separators, on demand. The 8,192-token meter instead tracks the current or most recent formatted prompt (including instructions) plus generated tokens. Rate is the average between the first and latest generated tokens, excluding load and prompt processing. A dash means no measurement yet. Clear resets these statistics.
- **Home:** tap the model name → **Home app settings** to open Android’s launcher selector. Selecting Pocket Agent is optional. Keep the existing launcher installed and switch back in those same settings. This prototype does not include an app drawer.

## Build

Use JDK 17, Android SDK Platform 36, Build Tools 36.0.0, NDK 27.1.12297006 and SDK CMake 3.22.1. The build uses Bash, curl, shasum, tar and zip. On a Mac, run from the repository root:

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export ANDROID_HOME="$HOME/Library/Android/sdk"
./app/build.sh
```

The script verifies the pinned [llama.cpp snapshot](https://github.com/ggml-org/llama.cpp/tree/72a780e6a6b5e64aee96379f67765760003d7948), builds the Android library, and checks the signature and 16 KiB alignment of `build/agent.apk`. This is a locally debug-signed development build, not a production signing channel. No model is included.

## Try it

Obtain [AtomicChat LFM3-1.7B Uncensored AD-Q4_K_M](https://huggingface.co/AtomicChat/LFM3-1.7B-Uncensored-GGUF/tree/3ad712542eb9de349dbd28f2739b69c925cdec7d) under its own license. Put the file in `models/` for the host test. The app checks the exact byte count and SHA-256 before accepting a private copy. It only supports this model and its text-only prompt format.

Transfer the APK and model to the phone and use Android's installer. Alternatively, with USB debugging authorized, explicitly select the **S21**, never an arbitrary attached device:

```sh
adb devices -l
# Set S21 to the serial of the intended device, without committing it.
adb -s "${S21:?select your S21}" install build/agent.apk
adb -s "$S21" push models/LFM3-1.7B-Uncensored-AD-Q4_K_M.gguf /sdcard/Download/
```

Open Pocket Agent and tap **Add model**. Select the downloaded GGUF and keep the app visible while it verifies and copies the file. Keep at least 1.2 GB free after transfer. The original download is no longer needed once import succeeds. Disconnect the cable and test in airplane mode. Confirm a fresh offline answer, compare Battery with Settings, and check that closing and reopening the app preserves chat without repeating an action. Turn off USB debugging after testing.

For one-time USB provisioning, the installer can instead stage a copy as `/sdcard/Android/data/de.emin.agentphone/files/lfm3-import.part` after installation and **before first launch**, if Android allows it. When chat becomes visible with no model installed, the app verifies this one file with the same size and digest checks, copies it into private storage and discards the staging copy on success. No shared folders are scanned. Returning to chat retries an interrupted transfer from that staging file. If Android blocks staging, use **Add model** as above.

## Composer regression check

The separate [Android instrumentation check](test/ComposerTest.java) and [test manifest](test/AndroidManifest.xml) target a development install signed with the same key. The check measures the actual composer, inspects the editor’s return-key settings and compares send/stop bitmap bounds without sending messages. Build it separately from the app and run its `de.emin.agentphone.test/de.emin.agentphone.ComposerTest` component on the verified S21. With the phone unlocked, also check a multiline draft and drag through the chat: the keyboard should hide while the reading position and draft remain intact.

## Local test without a phone

After the Android build, this test uses the same JNI source with the host JDK. With the model argument it checks real replies, a long paste, streamed prefixes and a forced cutoff notice. Without weights it tests command matching, missing/corrupt model handling and prompt framing.

```sh
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmake/3.22.1/bin:$PATH"
cmake -S app/native -B build/host -G Ninja -DLLAMA_DIR="$PWD/build/ll" -DCMAKE_BUILD_TYPE=Release
cmake --build build/host --target agentchat -j 4
mkdir -p build/javatest
sdk="$ANDROID_HOME/platforms/android-36/android.jar"
javac --release 8 -cp "$sdk" -d build/javatest app/src/de/emin/agentphone/{Agent,LocalModel}.java app/test/ModelTest.java
java -Djava.library.path="$PWD/build/host" -cp "build/javatest:$sdk" de.emin.agentphone.ModelTest models/LFM3-1.7B-Uncensored-AD-Q4_K_M.gguf
```
