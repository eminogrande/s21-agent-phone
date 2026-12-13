# Pocket Agent on RestlessOS

This is an ordinary, removable arm64 Android app. It does not require root, a Google account, or a change of operating system. Try it from the existing launcher first.

- **Idle:** no foreground service, boot receiver, network permission or polling. Battery and help requests use Android directly. The app opens text, voice or vision weights only for a request, releases them afterward, and requests cancellation when the activity stops. Android may retain the process and cached file pages. Actual idle drain and temperature need phone measurements.
- **Chat:** 30 messages stored in private app preferences, with backup disabled. Ordinary chat uses the latest exchange when it fits, plus a recent photo answer for up to three turns. New image requests start without earlier turns. The triangle sends; Enter inserts a newline. A vertical drag in the conversation requests keyboard dismissal without a jump to the bottom. The button matches the single-line field and stays at its lower edge for multiline drafts; during generation **■** stops and keeps the partial answer. Switching away from the app also interrupts generation. No service keeps the phone busy in the background. Tap **Clear** twice to remove the local conversation. Restoring chat never resubmits a message.
- **Long text messages:** input no longer silently stops at 2,000 characters. The formatted UTF-8 prompt must fit 32,768 bytes and 7,168 input tokens, including instructions. Oversized requests get an explicit error. With up to 1,024 more tokens for the answer (formerly 96), the total context stays within 8,192 tokens. A visible limit notice suggests typing “continue”. Continuation uses the previous response as context, not a saved inference session.
- **Temporary messages:** thinking, recording instructions, transcription and import progress are centered. Only the background is half opaque. The first nonblank preview restores a normal assistant row. Speech previews show just the recognized words, with no prefix.
- **Generated tool requests:** the text model can imitate its own tool syntax even without tools. The app suppresses the recognized LFM3 blocks (including nested arguments and unfinished calls) before displaying a preview or keeping stopped text. It also filters new and restored assistant messages before reuse. A blocked browser call gives a plain explanation and points to the typed **Open Brave** command. This is not a web search or permission to execute generated commands. The action boundary is independent of the display filter. Literal user messages are unaffected.
- **Formatting:** new text appears progressively. Completed assistant replies, including older ones, render simple headings, emphasis, bullets and code with native Android text styling. User text is literal. No HTML, remote images or clickable generated actions.
- **Tools:** try “Show my battery” or “What can you do?”. Typing “Install F-Droid” opens the official website in a browser, not an automatic install. Only direct input can open it. Model output is text and cannot trigger actions.
- **Open apps:** type “Open Brave”, “Open App Store”, “Open Signal”, “Open WhatsApp”, “Open F-Droid” or “Open Tarkh”. Android opens the installed app. Pocket Agent cannot see conversations, sign in, or send messages. Account setup happens inside each messenger.
- **Model and counters:** tap the model name. Pocket Agent uses LFM3 1.7B Uncensored for text and optionally LFM3 Audio 2B for dictation and LFM3-VL 2B for pictures. Tarkh has its own library. Saved chat totals count each stored message body with the model’s vocabulary, without template separators, on demand. The meter (8,192 for text, 4,096 for vision) instead tracks the current or most recent formatted prompt (including instructions) plus generated tokens. Rate is the average between the first and latest generated tokens, excluding load and prompt processing. A dash means no measurement yet. Clear resets these statistics.
- **Home:** tap the model name → **Home app settings** to open Android’s launcher selector. Selecting Pocket Agent is optional. Keep the existing launcher installed and switch back in those same settings. This prototype does not include an app drawer.

## Build

Use JDK 17, Android SDK Platform 36, Build Tools 36.0.0, NDK 27.1.12297006 and SDK CMake 3.22.1. The build uses Bash, curl, shasum, tar and zip. On a Mac, run from the repository root:

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export ANDROID_HOME="$HOME/Library/Android/sdk"
./app/build.sh
```

The build compiles the original thinking-face [Android resources](res/) with AAPT2, including an adaptive icon, monochrome layer, legacy launch background and Android 12+ splash theme. The script verifies the pinned [llama.cpp snapshot](https://github.com/ggml-org/llama.cpp/tree/72a780e6a6b5e64aee96379f67765760003d7948), builds the Android library, and checks the signature and 16 KiB alignment of `build/agent.apk`. This is a locally debug-signed development build, not a production signing channel. No model is included.

## Try it

Obtain [AtomicChat LFM3-1.7B Uncensored AD-Q4_K_M](https://huggingface.co/AtomicChat/LFM3-1.7B-Uncensored-GGUF/tree/3ad712542eb9de349dbd28f2739b69c925cdec7d) under its own license. Put the file in `models/` for the host test. The app checks the exact byte count and SHA-256 before accepting a private copy. This is the only supported text model.

Transfer the APK and model to the phone and use Android's installer. Alternatively, with USB debugging authorized, explicitly select the **S21**, never an arbitrary attached device:

```sh
adb devices -l
# Set S21 to the serial of the intended device, without committing it.
adb -s "${S21:?select your S21}" install build/agent.apk
adb -s "$S21" push models/LFM3-1.7B-Uncensored-AD-Q4_K_M.gguf /sdcard/Download/
```

Open Pocket Agent and tap **Add model**. Select the downloaded GGUF and keep the app visible while it verifies and copies the file. Keep at least 1.2 GB free after transfer. The original download is no longer needed once import succeeds. Disconnect the cable and test in airplane mode. Confirm a fresh offline answer, compare Battery with Settings, and check that closing and reopening the app preserves chat without repeating an action. Turn off USB debugging after testing.

For one-time USB provisioning, the installer can instead stage a copy as `/sdcard/Android/data/de.emin.agentphone/files/lfm3-import.part` after installation and **before first launch**, if Android allows it. When chat becomes visible with no model installed, the app verifies this one file with the same size and digest checks, copies it into private storage and discards the staging copy on success. No shared folders are scanned. Returning to chat retries an interrupted transfer from that staging file. If Android blocks staging, use **Add model** as above.

## Shared behavior

The public [Pi agent](https://github.com/eminogrande/agent-emin-de/tree/359b682baa95861bcb09e1120ec7e8262fdff3c0) is the rule source. [shared.py](shared.py) reads the reviewed Git objects, not a running assistant, owner overrides, prior chats, private feedback or the network. It copies the language, context, mixed-task priority and capability rules and replaces the WhatsApp one-sentence instruction with “Be concise by default. Give details when asked.” The Android build uses the checked-in [snapshot](src/de/emin/agentphone/SharedRules.java); the phone and Pi can run independently. Android still has its own action handlers, prompt history, sampler and reply budget. Neither model trains on chat.

For the next release, fetch the sibling public repository on the build machine and run `python3 app/shared.py`. A different revision, even a code-only change, requires review. Promote approved, anonymized corrections in the **upstream general rules** first, never publish private feedback or copy live settings. After review run `python3 app/shared.py --update --revision <reviewed-commit>` and inspect the generated diff. Review new capabilities separately: importing a sentence cannot add a tool. The Android app never pulls changes or contacts the Pi.

To repeat the [comparison](../docs/comparison.md), run `bash app/test/build.sh --revision 359b682baa95861bcb09e1120ec7e8262fdff3c0` with JDK 17 and a local agent-emin-de checkout (override with `--repo`). The Mac test builder uses installed Samantha and Anna voices and FFmpeg to make synthetic 16 kHz little-endian PCM samples and stereo WAV and M4A files. The test APK uses an unregistered in-process provider for sample documents. It also checks a synthetic take longer than a minute and silence across multiple windows. No fixture or test code ships in Pocket Agent. Install the separate `build/tests.apk` with the matching signer only on a verified test handset. Run `de.emin.agentphone.test/de.emin.agentphone.ParityTest` with `-e cases yes` to include all synthetic cases. This route checks note handling in isolated storage, mocked reminder scheduling, audio inference and chat; the replay uses transcribed text or a pasted caption, not a messenger. Passing means the checks completed, not that every answer was right. Remove the test package after use.

## Attachments

Tap **+** at the lower right inside the field. Android’s document picker requests a local, openable file. Pick one file, then inspect its card, replace it with **+**, or remove it with **×**. Type a question and press Send. With no question, images get a scene description and text documents get a summary. The mic sends dictation separately; use **■** during recording to draft a caption instead. A selection by itself never sends anything. File contents, filenames and attached captions never run tools.

- UTF-8 text and common source/data files: inspect up to 96,000 bytes. PDF: Android 15+, at most 32 MiB and the first 32 pages of selectable text. No OCR or password entry.
- Photos: up to 12 MiB, 80 megapixels and 20,000 pixels per edge. A newly selected photo keeps temporary analysis pixels at up to 1,024 pixels on the long edge. Only the small JPEG preview (up to 256 pixels), metadata, caption and visible answer go into chat history. A text model never receives the pixels.
- Audio: a local seekable file supported by Android’s extractor and decoder, plus both voice models. The app downmixes and resamples to mono 16 kHz and transcribes after decoding. Press **■** during import to cancel. It does not ask for microphone access to read files.
- The card labels excerpts. Imported text or speech is bounded to 24,000 UTF-16 units, 26,000 UTF-8 bytes and approximately 6,000 model tokens with the text model installed. Shorten a long caption if the combined prompt exceeds context. This is not full-document search.
- Sent cards store the name, description and displayed text or thumbnail in the same private 30-message history. Tap a card to inspect it. **Clear** twice removes those snapshots, not the original files. No broad storage permission or persistent URI grant is requested. Unsent cards are in memory only.

## Offline vision

[Pi developer and agent handoff](../docs/pi-vision-handoff.md) · [S21 evidence](../docs/phone-benchmark.md#pocket-agent-011)

**Already set up on the test S21.** On a fresh phone, import the text model first. Then tap the model name → **Add vision** or press Send on a staged image. Choose the following files in order from [the pinned sources](../SOURCES.md#models):

1. `LFM3-VL-2B-QAD-Q4_0.gguf`
2. `mmproj-LFM3-VL-2B-Q8_0.gguf`

Allow 1.25 GB for the private copies in addition to the originals. Both files are checked by length and SHA-256. The picker never deletes the originals. Setup does not submit the picture; press Send yourself. For USB provisioning the app-specific staging names are `vision-import.part` and `vision-projector-import.part` in the same folder as the text staging file. They must be readable by the app. Only the verified staging files are removed.

- **+ → picture → Send**, with the caption blank, asks for a detailed description, including other objects, colors, positions, surroundings, background and readable text or numbers. A typed question takes precedence. Try “Just name the main object” for a short answer. The model can miss or misread details. During analysis the header reads **LFM3-VL 2B**. Vision has a 4,096-position context with 512 positions reserved for output. If reading fails or runs out of room, crop the picture or shorten the request.
- **“Translate this receipt”**, **“Calculate a 10% tip”** and **“Fasse den Text zusammen”** use two steps. A [caption rule](src/de/emin/agentphone/Agent.java) recognizes common English/German requests for translation, summarizing, analysis, comparisons, drafting and arithmetic. Otherwise the vision model answers directly. Routing never depends on text inside the image. It is not a general intent classifier.
- During a two-step request, the initial extraction is hidden. Native vision resources are released before the regular model reads the observations as quoted text. **Thinking with LFM3…** marks this change. The caption and extraction cannot launch commands. Both image routes start without earlier chat turns.
- **Photo follow-ups:** the next three turns can use the caption and **visible** image answer alongside the latest exchange. LFM3 receives separate earlier chat turns, not pixels, a thumbnail or the hidden transcription. If the photo had no caption, the earlier turn uses a description request. On these follow-ups the text prompt replaces the shared caption-only guidance. The separate, initial translation step still receives the extraction as quoted data.
- A new attachment, `/new`, clearing chat or an incomplete exchange stops the look-back. Other exchanges count toward the three, even a local command. When space is short the phone can omit the intervening exchange; if the image turn and the new question still do not fit, shorten the request. Reattach to inspect details missing from the original answer.
- Press **■** or leave chat to interrupt. An already visible partial reply may be kept as stopped, never an unfinished extraction. An in-progress image encode may take time to return. Android can retain cached file pages after model release.
- The separate `de.emin.agentphone.test/de.emin.agentphone.VisionTest` instrumentation accepts `-e mode direct`, `handoff`, `stop` or `cancel`. It uses a synthetic receipt and checks model mappings in its own process without logging paths. [S21 timing and test scope](../docs/phone-benchmark.md#pocket-agent-011).

## Voice, notes and reminders

1. For a fresh install, obtain **both** LiquidAI **audio** files in [Models](../SOURCES.md#models). Tap the mic, pick the audio GGUF, then tap again and pick its projector. Both are verified by size and SHA-256. Allow an extra 1.27 GB after transfer. For controlled USB staging the corresponding names are `voice-import.part` and `projector-import.part` beside the text staging file. Only verified staging copies are removed, never documents picked by the owner.
2. Tap the mic left of the input. If prompted, choose **Continue**, allow microphone access and tap the mic again. If needed use **Settings → Permissions → Microphone**. The app never starts recording on a permission result. During a reply, choose **Dictate** to keep the partial answer and switch.
   - The message field gives way to a timer and rolling bars. The mic and bars react to real 50 ms audio levels, not a looping animation. No meter runs while idle.
   - Tap the red mic again to **finish and send**. There is no recording timer cutoff. Only the complete new transcript goes to local chat; unsent typed text is preserved. A take too long for a single turn becomes a chat-only draft for sending in parts.
   - Tap **■** during capture to **edit first**. It appends text to your draft without sending. Edited voice drafts are chat only until cleared. **×** discards a recording.
   - The microphone is released before loading the speech model. A temporary bubble previews decoded words as they arrive. This is streaming after capture, not simultaneous recognition while talking. During transcription, **■** cancels. Leaving the screen cancels recording or transcription. Incomplete previews never submit. Capture uses an unlinked, private temporary file: 16 kHz mono PCM16, 32,000 bytes/second (115.2 MB/hour). The handle closes on completion, failure or cancellation. Keep free space for the take, plus a 64 MiB reserve, and stay in the foreground. Storage exhaustion, interruption or a failed model call can lose the take. The app is not an archival recorder. Speech runs in approximately 25–30 second windows, preferring quiet boundaries, with a final window of up to 40 seconds. Silence is skipped; words near splits can be misheard. Long previews show recent text instead of repeatedly redrawing the whole transcript. Sent text follows normal private chat history. Noise can introduce mistakes. No voice message can run a tool or contact a messenger.
3. Type `Remember this: I prefer tea`, `Recall: tea`, `/recall` or `/forget tea`. German forms include `Merk dir:`, `Erinnere dich:` and `/vergiss`. Up to 50 one-line notes of 240 UTF-8 bytes each; up to five results. Ambiguous deletions are refused. `/forget all` shows the separate confirmation command. Clear chat does not erase saved notes, and forgetting a note does not remove earlier chat copies. `/new` starts fresh context without deleting displayed history.
4. Type `/remind 10 Check the oven` (minutes) or `/remind 1h 3 Stretch` (three times, hourly). If prompted, allow notifications, then tap Send again. Use `/remind cancel 1` with the returned number. Up to 30 occurrences; intervals from one minute to 99 days. The private receiver posts a local notification and only reschedules remaining occurrences. No exact-alarm permission or running service. Android may delay reminders. Reboot, force stop or disabled notifications can prevent delivery. Not for time-critical alarms.

## Composer regression check

Run `de.emin.agentphone.test/de.emin.agentphone.PhotoChatTest` with the installed models. It substitutes a disposable chat store before the activity loads, stages the synthetic receipt, clicks Send, asks two English questions and one German question, then checks the fourth request gets the ordinary attachment guidance. Use `-e mode description` to run the same conversation without an initial caption. The first answer must include the blue square or rectangle, red circle, total and printed code. It does not open the document picker. [Description comparison](../docs/phone-benchmark.md#pocket-agent-013) · [Follow-up regression](../docs/phone-benchmark.md#pocket-agent-012).

The separate [Android instrumentation check](test/ComposerTest.java) and [test manifest](test/AndroidManifest.xml) target a development install signed with the same key. The check feeds synthetic call and speech snapshots through the UI callbacks and measures status centering, background opacity, preview alignment, plain transcript text and retained counters. The host test checks split and unfinished tool blocks. The check also verifies the **+** anchor for one and three lines, removal with draft preservation, oversized dictation routing and the local-only picker intent. It measures the actual composer, inspects the editor’s return-key settings and compares icon bounds. It checks the adaptive and monochrome icons and Android 12+ splash reference. Synthetic levels exercise the wave and mic; a test recipient verifies automatic send, edit, discard and draft preservation without writing a message. It dispatches microphone touches during a simulated reply and, when the audio model is present and permission is off, at idle. It cancels both dialogs without requesting permission, recording or sending messages. Build it separately from the app and run its `de.emin.agentphone.test/de.emin.agentphone.ComposerTest` component on the verified S21. With the phone unlocked, also check a multiline draft and drag through the chat: the keyboard should hide while the reading position and draft remain intact.

## Local test without a phone

After the Android build, this test uses the same JNI source with the host JDK. With the model argument it checks real replies, a long paste, streamed prefixes and a forced cutoff notice. Without weights it tests command matching, missing/corrupt model handling and prompt framing.

```sh
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmake/3.22.1/bin:$PATH"
cmake -S app/native -B build/host -G Ninja -DLLAMA_DIR="$PWD/build/ll" -DCMAKE_BUILD_TYPE=Release
cmake --build build/host --target agentchat -j 4
mkdir -p build/javatest
sdk="$ANDROID_HOME/platforms/android-36/android.jar"
javac --release 8 -cp "$sdk" -d build/javatest app/src/de/emin/agentphone/{Agent,LocalModel,SharedRules}.java app/test/ModelTest.java
java -Djava.library.path="$PWD/build/host" -cp "build/javatest:$sdk" de.emin.agentphone.ModelTest models/LFM3-1.7B-Uncensored-AD-Q4_K_M.gguf
```
