# S21 change history

The release number identifies the whole phone snapshot. Pocket Agent has its own version. Dates are local project dates; older work below was documented retrospectively.

## s21-2026.12.14.2 — Pocket Agent 0.13: detailed descriptions for pictures sent alone

- [Pocket Agent 0.13 for ARM64](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.14.2/Pocket-Agent-0.13-arm64.apk) asks LFM3-VL to describe the full scene and transcribe readable text when no caption is supplied. A typed question still takes precedence. The same default request accompanies the visible answer on later turns. No new model, permission, retention or background processing.
- On one synthetic receipt, 0.12 omitted the shapes and small code. With 0.13 the description included both shapes, their colors, positions and the code. It took 30.808 s instead of 15.819 s. Three follow-ups recovered the code, color and total without another image. The model misidentified the white background as light gray. [Test and caveats](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.14.2/docs/phone-benchmark.md#pocket-agent-013).
- The first test harness skipped reporting on the new success path. Stopped the test, fixed the harness and reran it. The app did not need rebuilding for that fix. The reviewed public and deployed Pi revisions matched; shared behavior and fixtures did not change. [Pi handoff](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.14.2/docs/pi-vision-handoff.md).
- [Final handover for the next developer or agent](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.14.2/docs/handover.md) covers the installed build, reproducible tests, limitations and remaining work on [issue #11](https://github.com/eminogrande/s21-agent-phone/issues/11).
- Ask for a short answer to override the default. For a full rollback rebuild 0.12 with the same signer and a higher version code, without wiping data. Real photos, dense text and the unlocked picker still need checking.

## s21-2026.12.14.1 — Pocket Agent 0.12: remember the photo answer

- [Pocket Agent 0.12 for ARM64](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.14.1/Pocket-Agent-0.12-arm64.apk) can use a photo's caption and visible answer for the next three exchanges. It keeps the current question separate. A new attachment, `/new` or clearing chat stops the look-back. No new image copy, permission, model or background work. Reattach to check anything the original answer left out.
- Reproduced the report on the installed 0.11 build. A question about the code hit attachment guidance instead of the model. The next question had already lost the picture answer. The earlier host check bypassed the first failure. See [the S21 replay](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.14.1/docs/phone-benchmark.md#pocket-agent-012) and [updated Pi handoff](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.14.1/docs/pi-vision-handoff.md).
- The first candidate recovered facts but repeated the old output format. The second answered three follow-ups but left German item names in the English translation. Restored the original translation path and required both English names, not just the code and amount. The final S21 build passed all three follow-ups, the expiry check and the translation test. The Pi’s separate topic-switch replay still failed. No Pi runtime changes.
- To revert, build the 0.11 sources with the same signer and a higher version code. No data reset or model reimport required. The synthetic test does not verify every photo, missing details or the unlocked document picker.

## s21-2026.12.13.11 — Offline vision handoff for the Pi developer and agent

- [Start with the handoff](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.11/docs/pi-vision-handoff.md). It links the working S21 code, verified model pair, synthetic receipt, timings and pass criteria for an isolated Pi experiment. No Pi deployment or messaging change.
- The owner confirmed image reading on the S21. A separate host check fed the visible receipt answer into the next text turn. LFM3 returned the correct code without receiving image data. The latest exchange can fall out of context; reattach for details the answer did not include.
- Checked the deployed and public Pi revisions and the shared rules. The earlier caption-only replay still does not test pixels. Real-world OCR accuracy, a full phone follow-up test and Pi performance remain open.
- Documentation only. The installed [Pocket Agent 0.11](https://github.com/eminogrande/s21-agent-phone/releases/tag/s21-2026.12.13.10) and all 60 checksums are unchanged. No new APK or device rollback is needed.

## s21-2026.12.13.10 — Pocket Agent 0.11: automatic offline image reading

- [Pocket Agent 0.11 for ARM64](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.13.10/Pocket-Agent-0.11-arm64.apk) keeps LFM3 1.7B Uncensored for text. Sending an image starts LFM3-VL 2B. A direct request gets a vision answer; English/German caption cues such as “translate” pass extracted observations to the text model after vision releases. A status and context meter show the switch. Picking, importing or restoring a picture never sends it.
- Imported the already verified 1.25 GB vision pair privately. The first USB import failed because the staging copies were unreadable by the app. Corrected read access on those copies only. Size and SHA-256 checks passed; the verified staging files were removed. Kept the originals and all other models. No network, new permission, system change or Tarkh update.
- A synthetic receipt returned the exact total, code and color in 14.938 s. Translation took 42.700 s, including vision release and the text response. Confirmed separate model mappings, no intermediate extraction in chat, stopping at the first preview and cancellation at the handoff. Analysis uses up to 1,024 pixels per edge; history keeps only a small preview plus metadata and visible chat. See [timings and memory](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.10/docs/phone-benchmark.md#pocket-agent-011).
- Host and S21 checks covered routing, import rejection, streaming, the composer, attachments, notes, mocked reminders and synthetic speech beyond one minute. Stopped the S21 replay for heat after case 17; finished 18–21 separately. The phone invented train details. The Pi returned 21 answers but failed a separate voice topic change. No tools or messengers ran from model output. Reviewed upstream changes without changing the shared instructions or fixtures.
- For text-only operation just omit the image. To revert the app behavior, rebuild the 0.10 sources with the same signer and a higher version code; do not wipe the phone or uninstall to downgrade. Real photos, the unlocked picker, sustained heat and general OCR accuracy remain unverified. This is a development APK without weights.

## s21-2026.12.13.9 — Four offline models tested on the S21

- Kept RestlessOS, both apps and the active Pocket Agent 0.10 text model unchanged. Verified and added the LFM3-VL 2B pair to Downloads/Pocket-Bench and the Qwen3.5 4B Soup80 pair to Tarkh’s model directory. Interrupted downloads were resumed and fully hashed. Neither app was switched, upgraded or given new permissions.
- Tested simulated tool proposals, not real actions. LFM3 1.7B passed 8/8, Qwen 7/8, Nanbeige and LFM3-VL 6/8 each. Qwen guessed a duration; two models proposed a timer from a quotation. The shorter LFM3 prompt fell to 2/8. No real notes, messages, accounts, or photos were used.
- Both vision pairs read one synthetic receipt correctly. LFM3-VL took 12.7 seconds and Qwen 32.0 seconds after loading. The standalone runner is not a new Pocket Agent feature. See the [method, caveats and timings](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.9/docs/phone-benchmark.md).
- Broke up long runs after heating. Added a test-only way to resume shared cases after cooling. The phone returned all 21 answers across three blocks, not 21 verified correct responses. The latest Pi replay stopped on case 10; the diagnostic counted a job outside the expected completed-chat set, no tool attempts and no charges. Updated the public input reference, not the phone’s chat rules.
- Rollback requires removing only the four new model files identified in the inventory. The original text, audio and DFlash2 files remain intact. Tarkh UI loading, sustained performance and real-world OCR still need verification. No new APK: [existing 0.10 build](https://github.com/eminogrande/s21-agent-phone/releases/tag/s21-2026.12.13.8).

## s21-2026.12.13.8 — Pocket Agent 0.10: cleaner chat and honest browser feedback

- Centered the temporary thinking, recording and import notices. Their background is half opaque; the text stays legible. The first words restore the usual opaque chat bubble. Speech streams without a “Transcribing:” prefix.
- Hide recognized LFM3 tool markup, arguments and internal thinking in assistant previews, interrupted text, finished turns and restored history. The browser markup was generated text, never an instruction the app executed. A blocked browser call now says nothing ran and points to **Open Brave**. No automatic launches, search, new permissions or network access.
- Reviewed matching Pi and public revisions. Kept the new general mixed-task guidance and the phone’s own reply length. The Pi’s link directory, voice phrasing and WhatsApp routing remain separate. Expanded the shared replay from 18 to 21 cases.
- Both the Pi and the initial S21 candidate answered all 21 fictional cases. This was not an accuracy score. The candidate falsely claimed access to a service. The release now answers direct service-access and tool-installation questions locally. Rechecked the changed web and service cases, including the follow-up, on the final S21 build, not a second full replay.
- Host stream and model tests, phone composer checks, split browser markup and Brave intent resolution passed. The separate test package was removed. No owner chat or live microphone was used as test input. An unlocked visual check and loading both models in Tarkh remain open.
- Pocket Agent alone was updated. No model download, launcher, OS or store change. The previous snapshot remains available; use the existing launcher to step away without uninstalling or deleting private data.

## s21-2026.12.13.7 — Pocket Agent 0.9: attachments and longer dictation

- Kept the mic on the left and Send on the right. The new **+** sits inside the lower-right corner of the field. Pick, preview, replace or remove one local file before sending. Captions and file text go only to chat.
- Added UTF-8 text, selectable PDF text on Android 15+, image thumbnails and offline audio import through Android’s decoders. No vision or OCR. Large extracts are labeled; unsupported formats carry information only. No new permissions, network, model downloads or lasting file grants.
- Removed the one-minute recording cutoff. Foreground capture uses private unlinked scratch storage. Release the mic first, then stream text from bounded speech windows. Tap the red mic to finish and send, ■ to edit, × to discard. A complete take too large for one prompt stays editable. Power, storage, interruption and recognition errors are still real limits.
- Reviewed matching public and deployed Pi revisions. WhatsApp voice topics, recaps, paging and paused check-ins are not Android behavior. The 18 fictional cases and shared instructions did not change.
- Fixed a missing message renderer during integration and a test fixture that treated Android’s PDF writer as AutoCloseable. Host chat and continuity checks passed. S21 tests covered the composer, synthetic document and audio import, a take over 72 seconds, silence, short bilingual speech and isolated personal commands. All 18 cases returned answers; known food and caption mistakes remain. No owner recording or file was used. The test package was removed.
- Updated only Pocket Agent in place. No OS, launcher, messenger or store changes. App Store 37 was detected again, not retested. To back out, leave Pocket Agent for the existing launcher; do not uninstall if you need private data. The previous snapshot remains available. Check sustained live capture, the actual picker and keyboard on an unlocked phone.

## s21-2026.12.13.6 — Pocket Agent 0.8: reactive dictation and a thinking face

- The composer now shows a rolling waveform, recording time and a pulsing microphone based on measured audio. Tap the red mic again to finish and send to local chat; reaching 60 seconds also sends. Tap ■ while recording to edit instead, or × to discard. Automatic send preserves any typed draft and cannot start tools.
- Transcription appears progressively **after capture**, not while speaking. Only a complete result can be submitted. Cancelling, switching away or failing to transcribe does not submit a preview. No extra service or permission.
- Added an original 🤔 vector for the adaptive, round and themed icons, Android launch screen, chat header and model dialog, plus a monochrome reminder icon. No external artwork or new model downloads.
- Reviewed the deployed Pi revision. Its WhatsApp check-ins and diary routing are separate; shared text rules and test prompts were unchanged. Updated the revision pin.
- The S21 returned answers for all 18 fictional cases. Synthetic speech produced 10 English and 13 German previews matching the final transcripts. The temporary test package was removed and the installed APK hash verified.
- S21 instrumentation checked a silent and a loud synthetic input, mic reaction, waveform visibility, send versus edit routing with a test recipient, discard, preservation of typed text, icon resources and the splash theme. Live capture, launcher appearance and owner interaction still need an unlocked handset. The earlier draft-only workflow is available via ■. To roll back the app, rebuild 0.7 with a higher version code and the same signer rather than clearing data.

## s21-2026.12.13.5 — Pocket Agent 0.7: make microphone taps visible

- Reproduced a dead button during a simulated reply on the S21: 0.6 disabled the mic at full opacity. At idle it had a click listener and was enabled. Audio files were ready, but Android microphone permission was off. The exact state during the reported tap is unknown.
- Kept the mic interactive. During generation it offers to preserve the partial reply and switch to dictation; during verification or transcription it explains the wait. When access is off, the mic offers Continue or Android app settings. Denial now has a visible recovery path. No automatic recording or permission grant.
- Installed over 0.6 and checked the APK digest. On-device test touch events reached the expected dialog both at idle and during a simulated reply. Cancelled both. Synthetic English and German transcription checks passed. Removed the temporary test package. Real microphone capture and the Android consent UI need an unlocked handset.
- The Pi still ran the reviewed 0.6 agent revision at verification. The newer upstream WhatsApp check-ins and diary handling did not change the shared instructions, speech processing or test prompts. No rules or models changed here.
- Rollback: cancel the dialog to keep typing. If needed, rebuild 0.6 with a higher version code and the same signer. Do not clear chats or uninstall the app.

## s21-2026.12.13.4 — Pocket Agent 0.6: offline dictation and shared Pi rules

- Updated Pocket Agent in place. Imported both verified LFM3 Audio files from the local Pi. Mic access is optional, recording is foreground only, and a transcript stays an editable, chat-only draft. Added typed private notes, recall, forgetting, fresh context and local reminders. No Clock handler was present, so a non-exported receiver uses inexact Android alarms with optional notifications. Reboot cancels reminders.
- Reviewed the deployed public Pi agent revision and imported general chat rules without its WhatsApp length restriction. A release check flags rule or revision drift. No private data, automatic sync, Pi service changes or new network permission.
- Ran the [same 18 fictional cases](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.4/docs/comparison.md) on both devices. Both answered all 18 in this run. The first S21 build added false details, missed the shop hours and misread food questions. A shorter default improved some answers, not the English chicken-feed or caption follow-up cases. Fixed a host-test naming collision and reran successfully.
- On S21: real English and German synthetic speech inference passed key-phrase checks. Composer and voice-draft tests, isolated notes, fake reminder scheduling and input limits passed. Removed the test package. The phone was locked; actual mic capture, notification delivery and visible keyboard gestures remain unverified. No permissions granted by the installer.
- Kept stock Tarkh 1.3.1. Copied LFM3 and Nanbeige with its companion into its scanned folder and checked all three hashes. No Tarkh generation claim, Qwen download or web test.
- To stop voice or reminders, deny their permissions; cancel outstanding reminders by number. Remove only the new Tarkh folder copies if unwanted. For an app rollback, rebuild the previous source with a higher version code and the same signer; do not uninstall or clear stored data. RestlessOS, the launcher and private text model remain unchanged.

## s21-2026.12.13.3 — Pocket Agent 0.5: centered controls and live model usage

- Replaced font-dependent glyphs with a vector send triangle and a centered stop square. The circle now matches the one-line message field. Enter adds a line; only the triangle sends. Dragging through chat requests keyboard dismissal without forcing the view to the bottom.
- Tap LFM3 1.7B to see the active model, saved chat token count, prompt/reply split and Home app settings. Only LFM3 is supported inside Pocket Agent. No model switch, permission, firmware or default launcher change.
- Added a live 8,192-token context meter and generation rate. The app saves the latest measurement locally and resets it with Clear. The entire saved history is not the active prompt. No previous speed is invented for chats from older builds.
- Fixed an invisible vector caught by the first device test. Android then confirmed matching control heights, centered send/stop pixels, newline configuration and the context meter. On the S21 a 56-token prompt produced 16 tokens at **10.2 tokens/s** during decoding. This short sample excludes prompt processing and is not a sustained benchmark.
- Installed and reopened 0.5 over 0.4 without clearing chats. Verified the installed APK hash. The screen was locked for the swipe check; keyboard dismissal with the actual keyboard still needs an unlocked test. Removed the temporary test package.

[Current phone](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.3/README.md) · [Files and digests](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.3/SOURCES.md)

## s21-2026.12.13.2 — Pocket Agent 0.4: longer chat, visible progress and cleaner controls

- Updated the app in place. Removed the prototype Battery shortcut above the input; the typed battery command still works without inference. Changed the arrow to a smaller ↵ button with a 48 dp tap target. It becomes Stop during generation.
- Removed the silent 2,000-character paste filter. The formatted prompt can use up to 7,168 tokens within 32 KiB; oversized requests get an error. A previous exchange that crowds out the current question is retried without that history.
- Raised the reply budget from 96 to 1,024 tokens. The answer now appears progressively. The cap is explicit and suggests “continue”. Stopping or leaving the app preserves partial text. Earlier replies cannot be reconstructed beyond what was originally saved.
- Added native rendering of basic Markdown for assistant replies, including existing history. Typed text and code remain literal. No generated links are activated. No new permission or background service.
- Kept the exact LFM3 1.7B Uncensored model. No firmware or other permanent package changes. The host suite checked a long paste, cumulative previews, a forced limit notice and the previous chat tests.
- On the S21, verified the 3,500-character composer, formatting and an intentionally capped stream beyond the old limit. A separate repetitive stress prompt streamed 1,938 characters but failed the counting check after 126 s. Long prompts can still be slow. Verified the installed APK and rechecked the model hash. Removed the temporary test package.

[Current phone](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.2/README.md) · [Files and digests](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.2/SOURCES.md)

## s21-2026.12.13.1 — RestlessOS running, store repaired, Brave and offline chat

- Verified Android 17 boot on the Galaxy S21 Exynos, build 2026110200, Hari v5.2 kernel and file-based encryption. No LineageOS system was installed.
- Installed Signal 8.38.5, WhatsApp 2.26.49.75, F-Droid 2.0.3 and Tarkh 1.3.1. Account setup remains on the handset. Retained the existing system Messaging 19 update.
- Reproduced a startup crash in App Store 37. Reverted only its update to the bundled, signed version 36 and verified launch. Store preferences may have reset. Skip 37 on this build pending a newer fix.
- Installed Brave 1.101.63 ARM64 from Brave’s release. Verified the first-run screen, browser role and Android HTTPS link resolution. No Google services added.
- Installed Pocket Agent 0.2, then updated to 0.3. Added direct Brave and App Store commands, and retry of interrupted model import when the app resumes. Launcher3 remains the default.
- Verified the LFM3 1.7B model, battery command, six app intents and an on-device “Paris” response (one timed call: 2.989 seconds). Verified the Nanbeige model and DFlash2 files in Downloads; Tarkh activation is manual.
- Added release automation, a recovery timeline and an inventory of third-party sources, earlier attempts, build inputs and hashes. The Pocket Agent APK is a development build without model weights, not a system image.

[Phone state](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.1/README.md) · [Downloads and hashes](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.1/SOURCES.md) · [Recovery history](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.13.1/docs/bring-up.md)

## Earlier iterations — not previously released

### December 13 · Pocket Agent 0.2 and 0.1

Added an opt-in Android Home app, local history, battery and help commands, on-demand llama.cpp, pinned model import and host tests. Added exact commands to open Signal, WhatsApp, F-Droid and Tarkh. Initial host builds did not prove phone performance.

### December 13 · First boot

Backed up the relevant partitions privately. Verified a recovery-only change to device-specific Lineage recovery. The owner performed a reset there and reported RestlessOS booting. The pre-existing system and kernel remained in place. This sequence does not isolate root cause.

### December 11–12 · Initial bring-up

Recorded native Apple Silicon Heimdall, OrangeFox, vbmeta, fastbootd, RestlessOS, storage formatting, HariKernel and the failed boot attempts. Preserved the recovery history and narrowed the plan to a reversible app rather than another operating system.
