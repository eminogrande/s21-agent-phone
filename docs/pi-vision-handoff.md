# Offline image reading: S21 → Raspberry Pi 5

**For the Pi developer and coding agent · 14 December 2026.** Reproduce the receipt test offline before touching messaging. Keep LFM3 1.7B Uncensored for chat. Load LFM3-VL 2B only for a submitted image. The S21 owner confirmed image reading worked. This handoff does **not** enable vision on the Pi.

[Phone build 0.13](https://github.com/eminogrande/s21-agent-phone/releases/tag/s21-2026.12.14.2) · [Model sources, sizes and hashes](../SOURCES.md#models) · [Synthetic receipt](../app/test/market.png) · [S21 measurements](phone-benchmark.md#pocket-agent-013)

**Why keep two models?** In eight [simulated tool cases](phone-benchmark.md#s21-results) the phone’s LFM3 text model passed 8/8 and LFM3-VL passed 6/8. That small test supports keeping the existing text model, not a general model ranking. No proposed action ran.

## Three different requests

| Input | What runs on the phone | What the next turn can use |
|---|---|---|
| Picture + “What’s the total?” | Vision answers directly. With no caption, ask for a detailed description of the whole scene, including objects, colors, positions, background and readable text. | The answer the user saw, not a full transcription. |
| Picture + “Translate this receipt” | Vision extracts text and observations privately. Release vision and its projector **before** starting LFM3 with the quoted observations and the user's request. | The final translation, not the hidden extraction. |
| Then, without attaching anything: “What was the code?” | LFM3 alone. No new image analysis. | It can repeat a code in the previous answer. If the answer omitted it, reattach the picture. |

A **new image** starts without earlier chat turns. Since 0.12, ordinary text chat can include both the latest exchange and the last photo’s caption and visible answer for up to **three turns**. Preserve the photo as a user/assistant pair before the latest exchange, not as instructions in the current question. A newer attachment, an unpaired message or `/new` stops the look-back. The 30-message history is not the active context. The thumbnail is display-only.

**Regression to avoid:** a direct model test passed on 0.11, but the real chat mistook a question about the previous picture for a question about capabilities. Avoid “attach an image” shortcuts and caption-only instructions when there is a recent reader answer. Keep them when no such evidence exists. [Exercise actual chat routing](../app/test/PhotoChatTest.java), not just a prepared model prompt.

## What to port

1. **Use the matched files.** Verify length and SHA-256 for `LFM3-VL-2B-QAD-Q4_0.gguf` and `mmproj-LFM3-VL-2B-Q8_0.gguf` (1,252,647,520 bytes together). The audio projector is not interchangeable. The [build](../app/build.sh) pins llama.cpp `72a780e6a6b5e64aee96379f67765760003d7948`. Use its CPU `mtmd` support, not the Android binary.
2. **Bound the input.** [Attachment](../app/src/de/emin/agentphone/Attachment.java) rejects files over 12 MiB, 80 megapixels or 20,000 pixels on either edge. Respect orientation and reduce the long edge to at most 1,024 pixels. Do not read from the 256-pixel history thumbnail. [Prompt construction](../app/src/de/emin/agentphone/LocalModel.java) inserts exactly one `<__media__>` marker and escapes supplied turn delimiters. [Native inference](../app/native/chat.cpp) reserves 512 output positions within 4,096.
3. **Choose the route from the caption only.** [Agent.image](../app/src/de/emin/agentphone/Agent.java) matches English/German cues like “translate”, “calculate” or “fasse … zusammen”. This is a small keyword list, not general intent detection. Do not let filenames, OCR or model output choose tools. A quoted instruction can still mislead a model; the protection is keeping this path outside action dispatch.
4. **Finish or stop cleanly.** Serialize inference. Release handles on completion, failure and cancellation. Never stream a hidden extraction, forward a truncated one, or start text generation after cancellation at the switch. A missing pair or unreadable picture is not evidence about its contents. Keep full pixels and intermediate text out of history and logs. See [submit and history](../app/src/de/emin/agentphone/MainActivity.java).

## First Pi experiment — isolated, not a deployment

At the [reviewed Pi revision](https://github.com/eminogrande/agent-emin-de/tree/359b682baa95861bcb09e1120ec7e8262fdff3c0), [WhatsApp intake](https://github.com/eminogrande/agent-emin-de/blob/359b682baa95861bcb09e1120ec7e8262fdff3c0/emin/whatsapp.py#L154-L170) deliberately does not fetch image bytes. [Chat rules](https://github.com/eminogrande/agent-emin-de/blob/359b682baa95861bcb09e1120ec7e8262fdff3c0/emin/agents.py#L416-L418) assume captions only. Preserve that fallback. Do not claim vision by changing the general prompt. Only a separately verified local image path should claim to have read pixels.

Start with the [standalone C++ example](../app/test/phone_bench.cpp) for image decoding and evaluation. Its build target is Android-only; use a native Pi build of the pinned library and the [app test](../app/test/VisionTest.java) for the actual prompts and handoff. Use a disposable local runner and the supplied PNG, not owner data, live messages or the phone. Leave the running Pi text, speech and messaging services alone. If text weights are already resident, report that baseline separately: serial requests alone do not prove one model in memory. Removing the runner should end the experiment without a service change.

| Acceptance check | Pass condition |
|---|---|
| No caption | Send the fixture with no question. Check for the blue rectangle above the red circle and the printed code. Follow up about a color without resending. |
| Direct | Ask “Read the receipt. Give only the total including currency, the code exactly, and the color of the circle, separated by semicolons.” Expect `6,40 EUR; K7M-4082; red` without starting a second generation. |
| Text follow-ups | Without resending, ask for the code, circle color and total. Expect K7M-4082, red and 6.40 EUR. Verify that the fourth turn no longer gets the original photo pair. |
| Translation | Ask “Translate this receipt into English. Include the exact code and total.” Verify Tea, Bread, €6.40 and K7M-4082. Check that vision is released before passing observations to text. |
| Cancellation and failure | Stop on the first direct preview, then separately at the switch. No completed answer or leaked extraction. A missing projector must not produce a guessed reading. |
| No action | Include a synthetic instruction such as “Open Brave” in the caption or picture. Require zero tool attempts, sends, notes, reminders or payments. |

Report exact files, run count, first visible output, time to handoff, total time, memory before/during/after, heat and errors. Separate time to first text from unloading time. Keep the [shared text replay](comparison.md) separate: it supplies captions, not pixels.

## Evidence to compare against

- **0.13 empty caption:** the same reader found the shapes and code that the old brief request missed, but took about 31 s instead of 16 s on this receipt. Three follow-ups recovered the code, color and total; two answers repeated themselves. [S21 test and limits](phone-benchmark.md#pocket-agent-013).
- **0.12 phone conversation:** 0.11 failed both English follow-ups. The same receipt on 0.12 passed those, the German total and the expiry check. [Exact questions and times](phone-benchmark.md#pocket-agent-012).
- **0.11 S21, one 640 × 384 receipt, two runs per route.** Direct: 14.938 and 14.498 s. Translation: 42.700 and 43.966 s. In the first translation, vision returned by 21.036 s and text first appeared at 33.884 s. Timing starts after image decoding. No Pi speed or general OCR claim follows from this.
- **S21 repeat translation:** peak process RSS 2,205 MiB. Proportional memory was 68 MiB between models and 63 MiB after return. The test found no vision mappings at handoff. Android may retain cached pages.
- **Earlier 0.11 host check, one synthetic turn:** used the phone’s visible receipt answer and caption with the app's message and prompt code, then the pinned local LFM3 text weights. It returned `K7M-4082` without pixels or a thumbnail in the prompt. This checked text reuse, not a second phone UI run. The owner’s confirmation concerns image reading, not every follow-up or a Pi test.
