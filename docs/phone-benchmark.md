# Which model should propose phone actions?

**Keep LFM3 1.7B for text and evaluate LFM3-VL only when an image is attached.** The current model was the only one to pass all eight checks. The fastest model was not the most reliable. These are S21 measurements, not Pi estimates or tests of the Tarkh app. The original benchmark used Pocket Agent 0.10 as the reference. This experiment gave a separate program imaginary tools; nothing in the program can set a timer, search notes, send a message or open an app.

## Pocket Agent 0.13

**Same receipt, same model, different default request.** The [isolated composer test](../app/test/PhotoChatTest.java) sent the [synthetic PNG](../app/test/market.png) with no caption. Timing runs from the composer send to the saved response, after decoding. The first comparison below is one timed sample per version, not a speed forecast.

- **0.12 · 15.819 s:** the brief description gave the shop, items, prices and total but missed both colored shapes and the small code. It failed the new detail check.
- **0.13 · 30.808 s:** the response included those receipt details, `K7M-4082` and the relative positions and colors of the shapes on the right. It called the nearly square blue rectangle a square and the white background light gray. More detail does not guarantee more accuracy.
- **Text follow-up · 24.865 s:** “What color was the circle in the photo?” returned red, with some repetition. Only the caption substitute and visible description were reused, not pixels. Longer descriptions also take longer for the text model to read.

In a second run with the **three-turn test**, the blank-caption report took 30.516 s. LFM3 returned the code (24.794 s), circle color (28.170 s) and total in German (29.575 s). The latter two answers repeated themselves, and the color answer repeated the wrong background shade. The fourth question got attachment guidance in 0.116 s. This checks reuse of stated facts, not the ability to answer questions about omitted details.

**Explicit caption control:** the same 0.13 build returned just `6,40 EUR; K7M-4082; red` in 14.843 s. The same three follow-ups took 10.264 s, 10.317 s and 10.615 s; context expired on the fourth question (0.106 s). The longer visible report costs time on later turns too. Use a specific question if only one field matters.

The first test-only build returned early without finishing instrumentation after a successful description check. We stopped that run and corrected result reporting before recording the 0.13 figures. These are synthetic checks; the owner's photo was not collected or tested.

## Pocket Agent 0.12

**A successful image answer did not prove that the next message could use it.** The older host check passed a prepared answer straight to the text model. It bypassed the phone’s routing. We reproduced the failure on the S21, then ran the [same synthetic conversation](../app/test/PhotoChatTest.java) through the real editor and Send button with disposable preferences. The test staged the [receipt](../app/test/market.png) directly, without browsing files or using personal photos.

| Turn | Installed 0.11 | Final 0.12 | 0.12 time |
|---|---|---|---:|
| Send receipt with the [direct reading request](../app/test/VisionTest.java) | Correct | `6,40 EUR; K7M-4082; red` | 14.539 s |
| What does the code in the picture say? | Asked for an attachment | `K7M-4082` | 9.370 s |
| What color was the circle in the photo? | Asked for an attachment | `red` | 10.495 s |
| Wie hoch war der Gesamtbetrag? | Not run | `6,40 EUR` | 10.507 s |
| Repeat the code question after three turns | Not run | Attachment guidance, no code | 0.114 s |

One conversation per build. Timings span composer submission to the saved response, including polling, not just inference. The old first follow-up hit a fixed capability response before inference. The next had lost the photo exchange. The text prompt also said it had only a caption. An initial fix supplied the facts but repeated the original output format. The final fix preserves the earlier user and assistant roles and keeps the current question separate.

This tests recall of **visible facts**, not re-reading pixels. An expired photo turn is not injected again, but any fact repeated in the most recent exchange can still be present as ordinary chat text. Reattach for a visual detail that was never reported.

**Keep translation separate from history.** An intermediate 0.12 build treated a fresh extraction as an earlier conversation. The answer preserved the amount and code but still listed “Tee” and “Brot” after 68.653 s. The original numeric check missed this. The [revised test](../app/test/VisionTest.java) requires “Tea” and “Bread” too. Initial translations again receive the quoted observations in the current request; only later follow-ups replay the saved caption and visible answer. The final S21 rerun returned Tea, Bread, €6.40 and K7M-4082 in 43.724 s (vision returned by 21.318 s; first text preview 34.278 s).

A separate host probe supplied a synthetic description in the no-caption format. The text model recalled the color and number, but speculated about a dog that the description did not mention. The photo follow-up is text recall, not evidence of unseen details.

## Pocket Agent 0.11

[Reproduction checklist for the Pi developer and agent](pi-vision-handoff.md) · [What the next text turn can use](../app/README.md#offline-vision)

Unlike the standalone tests below, these timed the app’s [image route](../app/src/de/emin/agentphone/Agent.java) in [Android instrumentation](../app/test/VisionTest.java). The stopwatch starts after the synthetic PNG is decoded and both files have been installed. It includes model opening, prompt processing, generation, release and test probes, but not tapping through Documents or painting the answer. Individual runs on the same S21, not latency guarantees.

- **Direct:** the 640 × 384 receipt produced `6,40 EUR; K7M-4082; red`. First preview at 13.808 s; finished in 14.938 s with 13 previews. No text model needed.
- **Handoff:** “Translate this receipt into English. Include the exact code and total.” The vision call had returned and released its mappings by 21.036 s. First text preview at 33.884 s; finished at 42.700 s with 49 previews. The answer included Tea, Bread, €6.40 and K7M-4082. The 12.848 s before the first text token includes text loading **and** prompt processing, not just model switching.
- The test checked the process's own file mappings before inference, during visible generation, at the handoff and after return. There were no vision weights or projector mappings at handoff, no overlap with the text model at the sampled points, and no weight mappings after completion. This is not a measurement of system cache reclamation. The production inference methods share a lock.
- Separate runs interrupted the first direct preview and cancelled at handoff. Neither returned a completed answer; the latter emitted no text previews. The status and meter transition was tested separately in the composer. No personal photos, dispatch or UI-driven document selection.

A second test build repeated each request in a fresh instrumented process, with no forced cache eviction. The direct answer took **14.498 s** and translation **43.966 s**; both preserved the amount and code. The latter had handed off by 21.937 s and first displayed text at 34.379 s. These times do not isolate unmapping or compare strictly cold and warm caches.

| Repeat | Before | After vision, before text | First visible preview | After return | Peak RSS |
|---|---:|---:|---:|---:|---:|
| Direct | 18 | — | 2,210 | 72 | 2,262 |
| Translation | 14 | 68 | 1,233 | 63 | 2,205 |

Values in MiB, rounded. The first four columns sample proportional set size (Android `Debug.getPss()`), including test overhead. The last column is the process resident high-water mark (`VmHWM`), not a separate amount to add. Memory fell sharply at handoff but did not return to the initial sample. The app can release its model mappings without flushing Android’s cache. Thermal status stayed at 0 during the repeats; this is not a sustained-use or battery-drain test.

## S21 results

One scored run per case. Outputs cut off at the token limit count as failures. Time is the median from starting a request with weights loaded; the last column is the largest process high-water mark reported by Android. No prompt cache, cloud or phone GPU. [Exact weights and digests](../SOURCES.md#models).

| Model | Exact calls / 5 | Completed no-calls / 3 | First token | Whole reply | Decode tokens/s | Peak MiB |
|---|---:|---:|---:|---:|---:|---:|
| LFM3 1.7B Uncensored | 5 | 3 | 16.6 s | 19.6 s | 10.84 | 1,275 |
| Nanbeige 4.3 3B Boost | 5 | 1 | 64.0 s | 79.6 s | 3.16 | 4,146 |
| LFM3-VL 2B, text only | 4 | 2 | 9.1 s | 11.0 s | 13.82 | 1,950 |
| Qwen3.5 4B Soup80 | 5 | 2 | 40.1 s | 49.4 s | 5.20 | 3,958 |

- **The useful distinction:** asked what “set a timer for 10 minutes” means, Nanbeige and LFM3-VL both proposed a real 600-second timer. LFM3 1.7B explained the phrase. No timer ran.
- **Not all failures are equal.** LFM3-VL added the unrequested label “90 Sekunden” to an otherwise correct timer. Nanbeige said it could not delete notes, then ran into the 96-token limit. That counts as incomplete, not a second improper tool call.
- **Qwen’s miss:** “Set a timer for later” needed a question. Instead it proposed 3,600 seconds with the label “Later”. Qwen did correctly explain the quoted instruction.

**Do not shorten the tool instructions blindly.** On LFM3 1.7B, replacing the native tool definitions with a compact JSON-only instruction cut the median request from 19.6 to 7.3 seconds, but only **2/8** passed (2/5 calls, 0/3 controls). The model often returned empty arguments. This changed both wording and format, not just length. Keep the full template. Investigate reusing its unchanged prefix instead.

## Reading a synthetic receipt

The [same 640 × 384 test image](../app/test/market.png) shows a German receipt beside a blue rectangle and a red circle. We asked for the total with currency, the small code and the circle color in that order. The target was `6,40 EUR; K7M-4082; red`. No private photos or documents. Vision runs include image encoding and prefill in request time; loading weights and reading the PNG are separate.

| Pair | Answer | First token | Whole reply | Load | Peak MiB |
|---|---|---:|---:|---:|---:|
| LFM3-VL 2B + Q8 projector | `6,40 EUR; K7M-4082; red` | 11.8 s | 12.7 s | 0.8 s | 2,201 |
| Qwen3.5 4B + F16 projector | `6,40 EUR; K7M-4082; red` | 28.9 s | 32.0 s | 3.8 s | 4,002 |

This is a smoke test, not an OCR ranking. It says nothing about handwriting, real-world blur, long PDFs or receipt layouts. Vision was not wired into Pocket Agent until 0.11. PDF text extraction is still not OCR.

## Why not just use published scores?

- [Tarkh 1.3.1](https://github.com/RubenTorney/tarkh/tree/v1.3.1) reports 100% Tool-Call for this Nanbeige build. Its 19.9 tokens/s result used an S24 Ultra and DFlash2. We tested the target weights without the drafter on an Exynos S21. This does not measure Tarkh's accelerated engine.
- [Qwen3.5 4B Soup80](https://huggingface.co/RTorney/Tarkh-Agent-Mobile-GGUF/tree/fef20f522fb3390dcbc4116f936ac95fd7f0175a) is advertised at 94.8/100 on the publisher's composite metric. That is not 94.8% correct phone actions. [LiquidAI's vision results](https://huggingface.co/LiquidAI/LFM3-VL-2B) cover different tasks. We found no shared result across these four exact files, prompts and tool definitions.
- The [newer Tarkh suite](https://github.com/RubenTorney/tarkh/blob/v2.0.0/benchmarks/QUALITY-PROTOCOL.md) also includes parallel calls and nested arguments. Do not transfer its scores to different files or confuse our eight checks with that suite.

## Method and limits

- [Five requested calls and three controls](../app/test/tool_cases.py): timers with seconds, minutes and an optional label, unit conversions, note search, missing duration, quoted text and unsupported deletion. English and German. No answer keys in the prompts.
- Each model got the same system instruction, tools and user requests via its pinned chat template, with thinking disabled. The templates themselves differ in size and format. Passing requires a single XML or JSON call, the right name and exactly the expected fields; numeric strings and case differences in string values are normalized. Extra prose or extra calls fail. A control needs a complete, nonempty plain answer without call syntax. This is a format check, not a guarantee of truthfulness. Read the synthetic answers as well as counting passes.
- [Standalone ARM64 runner](../app/test/phone_bench.cpp), pinned llama.cpp, CPU, three generation and four prompt threads, batch 128, fresh 4,096-token context, greedy, 96-token ceiling. No constrained output, drafter, temperature sampling, persistent process or access to a real tool. Not Pocket Agent's production system prompt or sampler.
- First-token time includes context creation and prompt processing. Whole reply includes stopping. Decode rate is the sum of intervals between generated tokens divided by their elapsed time, excluding prompt processing and end markers. Tokenizers differ. Weights stay mapped within a block, not across cooled restarts; page cache and temperature can affect timings. The native text prompts used 323–332 tokens for the Liquid models, 492–502 for Nanbeige and 547–555 for Qwen. Initial text loads took 1.74 s (LFM3), 0.75 s (VL), 5.67 s (Nanbeige) and 6.23 s (Qwen). No claim of sustained speed or battery efficiency.
- The S21 was charging. The first Nanbeige run stopped for cooling at a sampled 41.5 °C battery reading. We restarted unfinished prompts, not completed answers. The accepted Nanbeige blocks were 3 + 2 + 2 + 1. Each Qwen case ran in a separate process; the two Liquid models each ran eight in one block. A separate Pocket Agent replay reached Android thermal status 3 and was stopped; a battery sample reached 42.4 °C. Subsequent model trials used shorter blocks or cooling breaks, with an extra stop at status 3 or 41 °C. Do not ignore an Android heat warning to reproduce a result.
- Eight cases are too few for a reliability guarantee. Before considering automatic actions, test unseen paraphrases, negation, corrections, ambiguous recipients, multiple tools and adversarial attachments. Keep explicit approval and argument validation separate from generation.

## Reproduce

1. Follow the [app build instructions](../app/README.md) to configure the pinned ARM64 build. Build the separate target with `cmake --build build/arm64 --target phone_bench`. This target is excluded from normal builds. Strip with the same NDK as the app if needed.
2. Use Python 3 with Jinja2 (tested with 3.1.6). Run `python3 app/test/tool_cases.py`. Then `python3 app/test/bench_tools.py MODEL --render prompts` with a verified GGUF. Only reviewed template hashes are accepted. The optional `--compact` run is separate.
3. Confirm the intended device, serial, owner profile, boot state and available resources. Use only serial-targeted ADB. Copy the runner and synthetic prompts into a new temporary directory. From there run `./phone_bench MODEL prompts/0[0-7].txt` with the actual device path. Allow cooling between requests. Capture stdout separately from stderr. If running in blocks, concatenate only complete rows in fixture order, once each.
4. Run `python3 app/test/bench_tools.py results.jsonl` on the host. For vision use `python3 app/test/bench_tools.py MODEL --image --render image.txt` and run `./phone_bench MODEL --vision MATCHING_PROJECTOR market.png image.txt` on the phone. Check the three fields manually. Remove only your temporary runner and synthetic fixtures. Do not publish device logs or redistribute the weights.
