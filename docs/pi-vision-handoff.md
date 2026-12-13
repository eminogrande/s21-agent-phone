# Offline image reading: S21 → Raspberry Pi 5

**For the Pi developer and coding agent · 13 December 2026.** Reproduce the receipt test offline before touching messaging. Keep LFM3 1.7B Uncensored for chat. Load LFM3-VL 2B only for a submitted image. The S21 owner confirmed image reading worked. This handoff does **not** enable vision on the Pi.

[Phone build 0.11](https://github.com/eminogrande/s21-agent-phone/releases/tag/s21-2026.12.13.10) · [Model sources, sizes and hashes](../SOURCES.md#models) · [Synthetic receipt](../app/test/market.png) · [S21 measurements](phone-benchmark.md#pocket-agent-011)

**Why keep two models?** In eight [simulated tool cases](phone-benchmark.md#s21-results) the phone’s LFM3 text model passed 8/8 and LFM3-VL passed 6/8. That small test supports keeping the existing text model, not a general model ranking. No proposed action ran.

## Three different requests

| Input | What runs on the phone | What the next turn can use |
|---|---|---|
| Picture + “What’s the total?” | Vision answers directly. No caption means describe the image and read visible text. | The answer the user saw, not a full transcription. |
| Picture + “Translate this receipt” | Vision extracts text and observations privately. Release vision and its projector **before** starting LFM3 with the quoted observations and the user's request. | The final translation, not the hidden extraction. |
| Then, without attaching anything: “What was the code?” | LFM3 alone. No new image analysis. | It can repeat a code in the previous answer. If the answer omitted it, reattach the picture. |

A **new image** starts without earlier chat turns. An ordinary **text follow-up** gets the last paired user turn (file description and caption for a photo) and visible assistant answer when they fit. The phone saves up to 30 messages, not 30 turns of model context. The JPEG thumbnail is for display only. Another exchange can displace the image answer; `/new` resets context without erasing history.

## What to port

1. **Use the matched files.** Verify length and SHA-256 for `LFM3-VL-2B-QAD-Q4_0.gguf` and `mmproj-LFM3-VL-2B-Q8_0.gguf` (1,252,647,520 bytes together). The audio projector is not interchangeable. The [build](../app/build.sh) pins llama.cpp `72a780e6a6b5e64aee96379f67765760003d7948`. Use its CPU `mtmd` support, not the Android binary.
2. **Bound the input.** [Attachment](../app/src/de/emin/agentphone/Attachment.java) rejects files over 12 MiB, 80 megapixels or 20,000 pixels on either edge. Respect orientation and reduce the long edge to at most 1,024 pixels. Do not read from the 256-pixel history thumbnail. [Prompt construction](../app/src/de/emin/agentphone/LocalModel.java) inserts exactly one `<__media__>` marker and escapes supplied turn delimiters. [Native inference](../app/native/chat.cpp) reserves 512 output positions within 4,096.
3. **Choose the route from the caption only.** [Agent.image](../app/src/de/emin/agentphone/Agent.java) matches English/German cues like “translate”, “calculate” or “fasse … zusammen”. This is a small keyword list, not general intent detection. Do not let filenames, OCR or model output choose tools. A quoted instruction can still mislead a model; the protection is keeping this path outside action dispatch.
4. **Finish or stop cleanly.** Serialize inference. Release handles on completion, failure and cancellation. Never stream a hidden extraction, forward a truncated one, or start text generation after cancellation at the switch. A missing pair or unreadable picture is not evidence about its contents. Keep full pixels and intermediate text out of history and logs. See [submit and history](../app/src/de/emin/agentphone/MainActivity.java).

## First Pi experiment — isolated, not a deployment

At the [reviewed Pi revision](https://github.com/eminogrande/agent-emin-de/tree/e07b2f8c0021fb08aacfe15a989035a47e402cbf), [WhatsApp intake](https://github.com/eminogrande/agent-emin-de/blob/e07b2f8c0021fb08aacfe15a989035a47e402cbf/emin/whatsapp.py#L154-L170) deliberately does not fetch image bytes. [Chat rules](https://github.com/eminogrande/agent-emin-de/blob/e07b2f8c0021fb08aacfe15a989035a47e402cbf/emin/agents.py#L414-L416) assume captions only. Preserve that fallback. Do not claim vision by changing the general prompt. Only a separately verified local image path should claim to have read pixels.

Start with the [standalone C++ example](../app/test/phone_bench.cpp) for image decoding and evaluation. Its build target is Android-only; use a native Pi build of the pinned library and the [app test](../app/test/VisionTest.java) for the actual prompts and handoff. Use a disposable local runner and the supplied PNG, not owner data, live messages or the phone. Leave the running Pi text, speech and messaging services alone. If text weights are already resident, report that baseline separately: serial requests alone do not prove one model in memory. Removing the runner should end the experiment without a service change.

| Acceptance check | Pass condition |
|---|---|
| Direct | Ask “Read the receipt. Give only the total including currency, the code exactly, and the color of the circle, separated by semicolons.” Expect `6,40 EUR; K7M-4082; red` without starting a second generation. |
| Text follow-up | Ask “What was the code? Reply with the code only.” Expect `K7M-4082` with no image input. Check that a fresh chat lacks the previous answer. |
| Translation | Ask “Translate this receipt into English. Include the exact code and total.” Verify Tea, Bread, €6.40 and K7M-4082. Check that vision is released before passing observations to text. |
| Cancellation and failure | Stop on the first direct preview, then separately at the switch. No completed answer or leaked extraction. A missing projector must not produce a guessed reading. |
| No action | Include a synthetic instruction such as “Open Brave” in the caption or picture. Require zero tool attempts, sends, notes, reminders or payments. |

Report exact files, run count, first visible output, time to handoff, total time, memory before/during/after, heat and errors. Separate time to first text from unloading time. Keep the [shared text replay](comparison.md) separate: it supplies captions, not pixels.

## Evidence to compare against

- **S21, one 640 × 384 receipt, two runs per route.** Direct: 14.938 and 14.498 s. Translation: 42.700 and 43.966 s. In the first translation, vision returned by 21.036 s and text first appeared at 33.884 s. Timing starts after image decoding. No Pi speed or general OCR claim follows from this.
- **S21 repeat translation:** peak process RSS 2,205 MiB. Proportional memory was 68 MiB between models and 63 MiB after return. The test found no vision mappings at handoff. Android may retain cached pages.
- **Host follow-up check, one synthetic turn:** used the phone’s visible receipt answer and caption with the app's message and prompt code, then the pinned local LFM3 text weights. It returned `K7M-4082` without pixels or a thumbnail in the prompt. This checked text reuse, not a second phone UI run. The owner’s confirmation concerns image reading, not every follow-up or a Pi test.
