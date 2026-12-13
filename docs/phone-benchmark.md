# Which model should propose phone actions?

**Keep LFM3 1.7B for text and evaluate LFM3-VL only when an image is attached.** The current model was the only one to pass all eight checks. The fastest model was not the most reliable. These are S21 measurements, not Pi estimates or tests of the Tarkh app. Pocket Agent 0.10 still uses LFM3 1.7B. This experiment gave a separate program imaginary tools; nothing in the program can set a timer, search notes, send a message or open an app.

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

This is a smoke test, not an OCR ranking. It says nothing about handwriting, real-world blur, long PDFs or receipt layouts. No vision model is wired into Pocket Agent. Its image cards remain previews, and PDF text extraction is not OCR.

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
