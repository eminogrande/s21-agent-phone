# S21 Agent Phone

**[2026-12-14 · S21 snapshot 2](https://github.com/eminogrande/s21-agent-phone/releases/tag/s21-2026.12.14.2)** · [Change history](CHANGELOG.md) · [Download inventory and SHA-256](SOURCES.md) · [Full recovery timeline](docs/bring-up.md) · [App instructions](app/README.md)

A Samsung Galaxy S21 5G now boots RestlessOS and runs a local chat assistant. **Keep the working installation.** This is not a flashable ROM or an official GrapheneOS or RestlessOS release. Installing Pocket Agent requires no reset, root, firmware changes or bootloader operations.

**[Final handover: what works, what to test next, and how to reproduce it](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.14.2/docs/handover.md)**

**[Pi developer and agent handoff](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.14.2/docs/pi-vision-handoff.md)** · [Download Pocket Agent 0.13](https://github.com/eminogrande/s21-agent-phone/releases/tag/s21-2026.12.14.2). The same offline model now gets a more detailed request when you send a picture without a caption.

**Model choice:** keep LFM3 1.7B for text. It passed 8/8 simulated action checks; Qwen3.5 4B passed 7/8 and guessed an hour for “later”. Nanbeige and LFM3-VL each passed 6/8. On one synthetic receipt, both vision models read the total, small code and circle color correctly. LFM3-VL took 12.7 seconds versus Qwen’s 32.0 after loading. [See test results and limitations](docs/phone-benchmark.md). Nothing was executed from a model response.

## Current phone

| Component | Observed on the S21 |
|---|---|
| Device | SM-G991B / o1s, Exynos 2100, Samsung base G991BXXSJHZC2. Android reports file-based encryption, USB access and charging. |
| OS | RestlessOS ARM64 AB 17.0.0-202611021750 standard image. Android 17 (API 37), build `2026110200`, reported Android patch level 2026-10-05. |
| Boot | `sys.boot_completed=1`; reason `reboot,factory_reset`; running kernel `5.4.242-Hari-v5.2-AOSP-GSI`. OrangeFox was used earlier. The last recovery write was the October 6 Lineage 23.2 o1s recovery, **not** the LineageOS system. |
| Home | Launcher3 is still the default. Tap the model name → **Home app settings** to choose Pocket Agent or switch back. No always-running AI service or boot receiver. |
| Browser | Brave 1.101.63 ARM64 launched to its welcome screen. Android now routes HTTPS links to Brave. Vanadium WebView was present but no browser handled links before installation. |
| Store | App Store 37 is installed again; its earlier startup crash has not been retested. See below. F-Droid 2.0.3 is also installed. |
| Messaging | Signal 8.38.5 and WhatsApp 2.26.49.75 installed from their publishers. Launcher entries work; sign in or link accounts on the handset. The existing system Messaging update (19 over 16) was left untouched. |
| Pocket Agent | **0.13** updated in place. 🤔 launcher, automatic offline image reading, longer offline dictation, private notes, reminders and reviewed Pi chat rules. Optional microphone and notification permissions; no network permission. Locally debug-signed development APK, not a production signing channel. |
| Offline model | LFM3 1.7B Uncensored AD-Q4_K_M verified and imported into Pocket Agent private storage. Loaded on demand, released after the answer. No Pi, Google account or cloud needed. |
| Dictation | LiquidAI LFM3 Audio 2B Q4_K_M and matching projector, verified from the Pi over the local link. No model download over the internet. |
| Alternative | Original Tarkh 1.3.1 kept separate. LFM3 1.7B, Nanbeige 4.3 3B and its DFlash2 pack verified in Tarkh’s model folder. Qwen3.5 4B and its image projector added beside them. Tarkh and its files remain independent of Pocket Agent. |

## Try it

**Chat:** “Thinking…” and other temporary notices sit in the center with a half-transparent background. The first words replace the notice with an ordinary opaque bubble. Speech previews no longer start with “Transcribing:”.

**Browser:** a printed tool request is model output, not a browser action. Pocket Agent hides those blocks in previews, completed replies and restored assistant messages. A browser request explains that nothing ran. Type **Open Brave** or **Open browser** to launch Brave yourself. The chat does not search the web.

**Attachments:** tap **+** inside the field, at the bottom right even as you type more lines. The mic stays on the left and Send on the right. Choose one local file. Tap its card to check the content, **×** to remove it or the triangle to send it with an optional question. Picking a new file replaces the card, not your typed draft.

The model can read text, selectable PDF text and offline audio transcripts. Long files show a labeled excerpt. Images are analyzed locally on Send, not when picked. Other formats may only show file information. Nothing is uploaded. [Formats, limits and privacy](app/README.md#attachments).

**Voice:** tap the mic to start. If asked, choose **Continue**, grant access in Android and tap the mic again. The text field becomes a live waveform and timer. The mic pulses with your voice.

- **Red mic again:** finish and send the transcription to local chat. The old 60-second timer is gone. Keep Pocket Agent in front. Temporary audio uses about 115 MB per hour of free storage; power, storage and Android still limit a session. A transcript that won’t fit one chat turn stays editable instead. Existing typed text is preserved.
- **■ while recording:** stop and put the transcription into the editor **without sending**. **×** discards a recording.
- **While transcribing:** words appear progressively after recording ends. Press **■** now to cancel. Leaving the screen also cancels. No partial result is sent, and voice cannot trigger commands.

Try typing **Remember this: I prefer tea**, **Recall: tea**, **/remind 10 Check the oven** or **/new**. Notifications are optional; Android may delay reminders and reboot cancels them. [Instructions and privacy](app/README.md#voice-notes-and-reminders).

**Offline vision:** tap **+**, pick a picture and send it **without a caption** for a detailed description of the subject, other objects, colors, positions, surroundings and readable text. For a shorter answer, add a question like “What is this? One sentence.” No manual switch. LFM3-VL 2B answers direct questions like “What’s the total?” itself. For requests such as “Translate this receipt” or “Calculate the tip”, it extracts observations, unloads and passes only text to LFM3 1.7B. A small English/German keyword list chooses the second step; it won’t catch every phrasing. The header and status show the switch. [Setup and limits](app/README.md#offline-vision).

**Photo follow-ups:** ask “What was the code?” and then “What color was the circle?” The next three turns can use the original caption and the answer you saw. LFM3 reads that text, not the pixels or a hidden transcription. Reattach for details the answer missed. A new attachment or `/new` ends the previous photo context.

**Other models:** open **Tarkh → Models → Installed → Rescan**. Pocket Agent’s private files are invisible to Tarkh; Downloads is not its scan folder either. Separate verified copies are now in the [documented drop folder](https://github.com/RubenTorney/tarkh/tree/v1.3.1). Try the LFM3 and Nanbeige entries with **Web** off. The pack is a companion, not a third chat model. Listing, model startup and performance inside Tarkh still need a handset check. [Pi comparison and next model test](docs/comparison.md).

**Chat:** tap the triangle to send; keyboard Enter adds a line. During a reply the centered square stops generation and keeps the partial answer. The circle matches the one-line field height. Drag vertically through the conversation to dismiss the keyboard.

**Tap LFM3 1.7B** to see saved chat tokens, the prompt and reply counts, model details and **Home app settings**. The header shows the active or last measured context (8,192 text or 4,096 vision) and generation speed. Measurements start with the next model reply on upgrade. Text chat can use the latest exchange plus the recent photo answer, so saved chat tokens can exceed the context size. You do not need to clear older messages to free space. Clear removes history and resets the counters.

**Long messages:** Long pastes no longer stop at 2,000 characters. Replies appear progressively, then display headings, bullets, emphasis and code. The text reply limit is 1,024 tokens; image reading has a separate 512-token ceiling. Type **continue** if the limit notice appears. Backgrounding chat still stops inference. [Exact limits](app/README.md).

Open Pocket Agent and ask **Show my battery**. Try **Open Brave**, **Open App Store**, **Open Signal**, **Open WhatsApp**, **Open F-Droid** or **Open Tarkh**. These are exact typed commands. Model output and chat history cannot launch apps. “Install F-Droid” opens its official website. No messages are sent by the assistant.

For a new install, follow the [app instructions](app/README.md) and use the [model source](SOURCES.md#models). The APK does not contain weights. Keep Android’s existing launcher until the phone is tested. Turn off USB debugging after setup.

### What was verified

- **0.13 on the S21:** on the same uncaptioned receipt, the new description included the two colored shapes and code that 0.12 omitted. It took about 31 seconds instead of 16 and misread the background shade. Three follow-ups recovered the code, circle color and total. [Results and limitations](docs/phone-benchmark.md#pocket-agent-013).
- **0.12 on the S21:** reproduced two failed photo follow-ups on 0.11. With the fix, the same composer returned the code, color and total correctly across three questions in English and German, then stopped including the photo turn. Each follow-up took about 9–11 seconds. The final translation also preserved the amount, code and both English item names. [Before/after transcript and timings](docs/phone-benchmark.md#pocket-agent-012). One synthetic receipt is not a guarantee for other photos.
- **Snapshot 11:** the owner confirmed image reading worked. In a separate host check, the app’s message and prompt code passed the visible receipt answer to the real text model. It repeated `K7M-4082` without image input. This was not a phone UI follow-up or a Pi vision test.
- **Pocket Agent 0.11 on this S21:** the [synthetic receipt](app/test/market.png) returned the exact amount, code and circle color in **14.94 seconds**. A translation request finished in **42.70 seconds** including both stages. Vision released at 21.04 s, with the first visible text-model token at 33.88 s. These are individual runs after attachment decoding, **not** an estimate of switching overhead alone. [Method and caveats](docs/phone-benchmark.md#pocket-agent-011).
- Both vision files were imported privately with size and SHA-256 checks. The model screen and image-send setup offer manual import on fresh installs. Cancellation tests stopped a direct answer and stopped at the handoff without a text reply. The composer test checked both model labels and context capacities. The unlocked picker and real photos still need an owner check.

- The original downloads were kept. The private vision pair needs another 1.25 GB on disk; Android reported about 87 GB free afterward. No model is kept running for future images. On a repeat translation the process used about 68 MiB between models and 63 MiB after the reply. The test package was removed.
- **0.11 regression checks:** the host tests and S21 attachment, composer, personal and voice checks passed, including a 75.58 s long-speech/silence test. All 21 synthetic answers were collected in two blocks with a cooling break. The phone still invented train details. The Pi returned 21 answers but failed a separate voice topic switch. [What the replays show](docs/comparison.md).

- **Snapshot 9:** temperature checks interrupted the Pocket Agent replay. All 21 synthetic answers were collected across three blocks; the mixed train query still produced unverified details. The newer Pi replay stopped at case 10. See [replay limitations](docs/comparison.md). Temporary instrumentation and benchmark executables were removed. That snapshot did not change the [0.10 APK](https://github.com/eminogrande/s21-agent-phone/releases/tag/s21-2026.12.13.8).

- **0.10 on the S21:** tested centered temporary notices at 128/255 background opacity, full-contrast text, normal opaque streamed replies, raw speech previews and counters. A synthetic browser call stayed hidden at every character boundary. Android resolved the typed browser command to Brave without opening a page. A host check also confirmed old assistant turns are filtered before reuse, not literal user messages. Cold launch: 209 ms; PSS after two seconds: 33,819 KiB. No unlocked visual check.
- The Pi and first 0.10 candidate each answered 21 fictional cases. The candidate incorrectly claimed access to a service. The release passed focused rechecks of the two changed capability cases and the composer. See [comparison and remaining errors](docs/comparison.md). That run predates the separate model experiments.

- **0.9 on the S21:** the **+** stayed inside the field at the lower right for one and three lines. Attachment removal preserved the draft. The system picker resolved; a private test provider supplied UTF-8, an unknown binary, a PNG, a selectable PDF and stereo WAV and M4A speech. Thumbnail, text, metadata fallback, audio key phrases and snapshot round trips passed. No personal files were opened.
- An over-72-second synthetic take passed multi-window transcription and cumulative preview checks. The long-take and silence test took 73.181 s. Short English and German samples produced 10 and 13 previews in 3.750 s and 4.368 s. All 18 fictional cases returned answers, not necessarily correct. A separate host test with a stand-in recognizer checked sample continuity for 57,616,017 samples (over one hour), cancellation and failure, **not** hour-long speech quality. Cold start: 236 ms; sampled PSS: 35,793 KiB. The phone was locked. Try the real picker, a live recording beyond a minute and keyboard gestures after unlocking.

- **0.8 on the S21:** synthetic microphone levels changed the bars and mic. Simulated controls exercised send-to-test-recipient, draft, discard and typed-text preservation. Real model transcription of synthesized English and German speech streamed 10 and 13 UTF-8 previews respectively, matching the final text (3.754 s and 4.124 s). All 18 fictional chat scenarios returned answers; that is not a correctness score. Adaptive, themed and launch icon references passed. One cold start took 250 ms; PSS was 38,025 KiB after two seconds. Permission was already granted, but no ambient audio was captured. Live recording, appearance in the launcher and launch animation need an unlocked visual check.

- **0.7 on the S21:** reproduced the disabled but undimmed 0.6 mic during a simulated reply. In 0.7, down/up events dispatched through the composer opened the expected dialogs at idle and during a simulated reply. Both were cancelled. Synthetic audio inference passed; actual microphone capture still needs permission and a live test. No settings changed.

- **0.6 on the S21:** the installed app transcribed two synthetic clips with the expected English and German key phrases. Both devices returned answers for 18/18 fictional cases this run, with mistakes; see the [comparison](docs/comparison.md). Isolated notes, reminder parsing with a fake scheduler, voice draft review and centered mic/send/stop controls passed. Both optional permissions stayed off. Cold launch 224 ms, sampled PSS 40,497 KiB after two seconds. The locked display prevented a real microphone, notification or keyboard gesture check.

- **0.5 on the S21:** the first icon drawing test failed on an invisible send shape. After setting explicit drawable dimensions, the button and one-line input matched in height and vertical center. Both icons had visible, centered pixel bounds within 1 px. Android reported a multiline editor with no send action. A separate test verified tokenizer counts and measured 56 input tokens, 16 generated tokens and **10.2 tokens/s** decoding. This excludes loading and prefill. The locked display prevented checking dismissal of a visible keyboard; verify with a vertical swipe after unlocking.

- **0.4 on the S21:** rechecked the model’s SHA-256 and size, rendered styled text and code, accepted 3,500 characters in the composer, and checked the return symbol, 48 dp touch area and absence of the battery shortcut. A controlled 128-token test delivered 65 previews, first after 3.058 s, with a final preview matching the reply and an explicit limit notice. This test used a lower cap than normal chat to force the cutoff.
- **Limitation:** a separate stress prompt with 450 repeated words produced 1,938 characters and 521 previews but failed the full counting assertion on the phone. The first text took 25.257 s and the turn took 126.052 s. The host passed the counting check. Streaming improves visibility, not speed or model accuracy. These were synthetic prompts; no chat content is in this release. Both temporary test builds were removed.

- Compared Android’s installed package versions and base APK hashes with the local files. See [the inventory](SOURCES.md) for links, build inputs, unused downloads and fingerprints.
- **0.3 baseline:** A temporary same-signer instrumentation test in Pocket Agent on the S21 verified the 1,132,208,000-byte model, resolved all six launch intents, read the battery and got “Paris” for “What is the capital of France? One word only.” One measured local model call took **2.989 s**. This was not a UI timing or sustained benchmark. The test package was removed.
- **0.3 baseline:** One cold launch took **147 ms** per Android. Proportional memory was **24,557 KiB** about two seconds later without inference. These are single samples, not a battery-life claim. The host test also covers invalid models, exact commands and a multi-batch follow-up.
- Not yet verified: reboot into chat, sustained heat and battery use, calls, cameras, microphone, audio, Wi-Fi reliability, notifications, F-Droid refresh and message delivery. No account setup or private messages were part of the test.

### Store crash and repair

The updated store failed before showing its main screen. Reproduced a null-value exception in `PackageState` at startup. Versions 36 and 37 both matched the publisher’s APK hashes and signing certificate. Removed **only** the version 37 system-app update, requesting data retention. Preferences may still have reset. Bundled 36 cold-started and remained alive. At the 0.9 check, version 37 was installed again with the same publisher digest. We did not establish how it returned, launch it again or change the store during this iteration. Do not assume the earlier crash is fixed. The precise null field is not proven. No global updates were disabled. This incident was separate from F-Droid and the missing browser.

## Release practice

Each iteration gets a new **s21-YYYY.MM.DD.N** section in [CHANGELOG.md](CHANGELOG.md), an updated README and a reviewed [source inventory](SOURCES.md). On a main-branch push, GitHub publishes those snapshots and hashes at that exact commit. When the app changes, attach the verified APK separately. Third-party packages stay at their publishers. No private partition images, raw logs, account data or keys belong in a release.

## RestlessOS on the Galaxy S21 — first boot, 2026-12-13

**Keep the working system.** We confirmed RestlessOS running on a Galaxy S21 5G (SM-G991B, Exynos 2100, `o1s`, bootloader build G991BXXSJHZC2). This is one observation, not a reproducible installation guide. RestlessOS is an unofficial GSI, not an official GrapheneOS port.

- **Already installed:** [RestlessOS ARM64 AB 17.0.0-202611021750](https://github.com/cawilliamson/treble_restlessos/releases/tag/17.0.0-202611021750), standard image, not the EROFS variant. The retained archive matched the release digest. Earlier attempts mounted the system but returned to OrangeFox R12.0. OrangeFox reported failures mounting both `/data` and `/metadata`.
- **What changed:** after backing up the existing images, we replaced only the recovery partition with the [o1s Lineage recovery dated October 6](https://github.com/Macktherealonereally/Exynos-LineageOS-Mack-ROM/releases/tag/lineage-23.2-20261006) and verified its readback. The owner performed a factory reset there. **No LineageOS system package was installed.** We did not replace the kernel, vendor image, or system in this attempt.
- **Likely explanation, not a proven cause:** the reset may have recreated usable storage and encryption metadata. Both recovery configurations map `/data` to F2FS and use an encryption key directory under `/metadata`. The Lineage recovery configuration also marks `/data` as formattable; the earlier OrangeFox configuration did not. This alone does not establish what the reset did. Changing recovery, resetting and rebooting were not isolated experiments. The verified boot without a new boot image weakens the earlier boot-header rejection theory.
- **Next evidence:** check a normal reboot and the remaining hardware. Never repeat a destructive reset to test this theory.

### Contributing upstream

Offer the [RestlessOS maintainers](https://github.com/cawilliamson/treble_restlessos) a short device compatibility report with the exact build, recovery, known failures and a tested/not-tested list. Start in their [support group](https://t.me/restlessos); file a bug only for an observed, reproducible problem. Do not post device identifiers, raw logs or backup images. No report has been submitted on the owner's behalf.

## Original product proposal (not shipped features)

<details>
<summary>Design goals, examples and remaining work from issue #11</summary>

Turn a Samsung Galaxy S21 into a personal agent phone.

The phone has one main interface: **a chat**.

The goal is to leave it at home as an always-on agent or carry it as an everyday phone. When you pick it up, you talk to the same agent on the screen. Future tools could install apps, work with files, receive messages, browse, automate tasks, and connect to other services.

No Samsung interface. No Google requirement. No app drawer as the primary experience. No complicated agent framework. No artificial refusal or policy layer added by this project.

The owner asks. The agent tries to do it. If Android itself requires a tap, permission, password, or confirmation, the phone shows it.

## The idea

```text
┌──────────────────────────────────┐
│                                  │
│          Agent chat              │
│                                  │
│  You: Install Signal             │
│                                  │
│  Agent: Done. Open it?           │
│                                  │
│  You: Research this company      │
│                                  │
│  Agent: Working...               │
│                                  │
│  ┌────────────────────────────┐  │
│  │ Ask anything...            │  │
│  └────────────────────────────┘  │
└──────────────────────────────────┘
```

The chat is the launcher, assistant, command line, and control surface.

The user should not need to think about apps, settings, files, terminals, models, MCP, or Android internals. Those are tools behind the conversation.

## Two ways to use it

### Carry it

Use it like a normal phone, but the home screen is the agent.

Ask it to:

- install or remove an app;
- open and operate an app;
- write or reply to a message;
- find a file;
- take a note;
- research something;
- change a phone setting;
- create an automation;
- run a local script;
- connect to an MCP server;
- show any temporary app screen when needed.

Pressing Home always returns to the chat.

### Leave it at home

Keep it plugged in and online as an always-on personal agent.

Reach it through the same local chat, SSH, Telegram, WhatsApp, or another small remote transport. It can run scheduled tasks, react to messages, use phone apps, and expose selected tools.

Local and remote conversations should reach the same agent state.

## What to build

Keep the first version small:

1. A bootable, minimal Android base for the S21 `SM-G991B / o1s`.
2. One native Android chat app that is also the HOME launcher.
3. One small local model running through llama.cpp.
4. A tiny agent loop that can answer or call a tool.
5. A handful of useful phone tools.
6. Optional remote access.

That is enough.

Do not start by building a new Android operating system from zero. First make the experience work as an app on a proven device-specific Android build. Only package it as a custom ROM after the product works.

## Suggested minimal stack

These are suggestions, not permanent architecture decisions.

| Part | First suggestion |
|---|---|
| Android base | Existing RestlessOS installation on `o1s` |
| Main interface | Native Android views in Java |
| Local model | Small 1B–3B GGUF model |
| Inference | llama.cpp, arm64 |
| Agent | Small loop: message → model → optional tool → result |
| Phone control | Android APIs first, accessibility when needed |
| Storage | Simple local conversation and settings database |
| Remote access | Optional Telegram, WhatsApp, SSH, or small HTTP bridge |
| Extra tools | Optional MCP client and Termux |

Use something else if it is simpler and works better.

## How open the agent should be

This is an owner-operated personal device.

The project should not add a second moral, policy, or refusal system between the owner and the model. Do not build a bureaucracy of risk classes, approval engines, policy documents, or speculative safeguards.

Keep behavior direct:

- ordinary requests run;
- Android-required confirmations remain visible;
- destructive requests can ask one clear confirmation;
- passwords and device unlock stay in Android's normal secure UI;
- everything else should remain simple and owner-controlled.

The local model can be replaced. The tools can be replaced. Remote providers are optional. The user owns the phone, data, configuration, and agent.

## First tools

Start with only the tools needed to prove the idea:

- list, launch, install, and uninstall apps;
- read and reply to notifications;
- open Android settings;
- read and write user-selected files;
- fetch a webpage;
- show battery, storage, and network state;
- control an app through accessibility;
- run a small named script or Termux command;
- connect to one MCP server.

Add tools only when a real use requires them.

## Local model

Do not choose a model on paper.

Test two or three small models on the real S21. Pick the one that feels best for:

- response quality;
- tool use;
- speed;
- memory;
- heat;
- battery.

The phone should still support an optional remote model when the local model is not good enough. Local remains the default idea, not a dogma.

## Minimal interface

The normal interface should contain only:

- conversation history;
- text input;
- optional voice button;
- compact tool progress/results;
- a small connection/model indicator;
- a simple settings screen.

No dashboard. No complex workflow builder. No developer console in the main UI. Advanced tools can stay behind chat commands or a small settings page.

## Existing work to reuse

Two existing projects already prove useful parts:

- [`eminogrande/nuri-phone-hermes`](https://github.com/eminogrande/nuri-phone-hermes) — always-on phone agent, messaging bridges, Termux boot, watchdogs.
- [`eminogrande/phoneuse-agent`](https://github.com/eminogrande/phoneuse-agent) — Android accessibility control, ADB bootstrap, Termux SSH, phone farm.

Reuse working code and lessons. Do not bring their full architecture into this project unless it is actually needed.

## Build order

### 1. Preserve the existing base

Test Pocket Agent as a normal app first. Changing the default Home app is optional and reversible. No recovery changes are needed.

### 2. Build the chat launcher

Create a native chat app. Set it as HOME. Make Home always return to chat.

### 3. Run a small local model

Integrate llama.cpp, download one model, and stream a response offline.

### 4. Add a tiny tool loop

Let the model return either text or one tool call. Execute it and return the result.

### 5. Add useful tools

Install apps, operate Android, read notifications, work with files, and connect one MCP.

### 6. Make it always on

Start after boot, survive model crashes, avoid duplicate processes, and support optional remote chat.

### 7. Package it

Publish a repeatable app installation that leaves RestlessOS intact.

## First proof

The first meaningful demo is:

1. S21 boots into the chat.
2. Wi-Fi is connected.
3. The phone is in airplane mode except Wi-Fi.
4. User asks: “What can you do?”
5. Local model answers.
6. User asks: “Show my battery.”
7. Agent calls the battery tool and answers.
8. User asks: “Install F-Droid.”
9. Android shows its normal install confirmation.
10. Home returns to chat.
11. Phone reboots and returns to the same chat.

If this works, the product exists. Everything else can follow from actual use.

</details>

Offline dictation is available. Remote messaging, autonomous tools and a system installer are not implemented.

## License

MIT. Models, Android source, vendor blobs, and third-party tools keep their own licenses.
