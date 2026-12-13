# Pocket Agent 0.6 and the Raspberry Pi 5 · 13 December 2026

**Keep LFM3 as the baseline, not as a declared winner.** Pocket Agent and the Pi use the same 1,132,208,000-byte AtomicChat LFM3 1.7B Uncensored AD-Q4_K_M file. The S21 also has matching LiquidAI LFM3 Audio 2B Q4_K_M weights and projector, copied over the local link. [Sources and digests](../SOURCES.md#models).

**0.12 · 14 December:** the [reviewed revision](https://github.com/eminogrande/agent-emin-de/tree/359b682baa95861bcb09e1120ec7e8262fdff3c0) matched the deployed Pi. Reviewed optional online tools, history exclusions and chat boundaries. Voice, notes, shared chat strings and all 21 text cases stayed unchanged; no tool integrations were imported. For recent photo turns only, Android now uses the image reader's visible answer rather than applying the shared caption-only rule.

The second 0.12 candidate returned all 21 synthetic replies in one block on the S21. It still invented train details. The final build restored the previous image translation prompt; the shared caption-only cases never exercise that path. The Pi returned all 21 synthetic replies, then failed the separate topic-change check by carrying Spanish into a new coding question. The [S21 composer check](phone-benchmark.md#pocket-agent-012) is separate from these cases. It includes real image inference on a synthetic receipt; the shared cases do not.

**[Pi vision handoff](pi-vision-handoff.md):** use the synthetic receipt to test actual image input. The comparisons here pass caption text only. At the documentation check the deployed Pi and public source both matched [the reviewed revision](https://github.com/eminogrande/agent-emin-de/tree/e07b2f8c0021fb08aacfe15a989035a47e402cbf). No Pi vision test or deployment was performed.

**0.11 update:** the public and deployed Pi [revisions](https://github.com/eminogrande/agent-emin-de/tree/6ae7b63fe398137273b89f43b63dc1b1c521141c) matched at the pre-build check. Before release the [public branch](https://github.com/eminogrande/agent-emin-de/tree/e07b2f8c0021fb08aacfe15a989035a47e402cbf) had advanced. Reviewed the Pi-only changes to saved-note punctuation, owner reads by text and voice, reminders, action boundaries and capability messages. They do not change the shared chat strings or any of the 21 inputs. Only the generated reference changed; compiled shared bytecode matched. The phone can now read freshly attached images using its separate [vision path](phone-benchmark.md#pocket-agent-011). Earlier caption-only comparisons and the shared text fixtures do not exercise that path. The Pi remains independent.

The deployed Pi caught up to the reviewed public revision before the last replay. Both returned 21 synthetic answers, not 21 correct answers. We stopped the phone after case 17 at Android thermal status 3 (battery sample 38.9 °C), cooled it and ran 18–21 separately. The phone recalled Mango in both languages, missed the caption follow-up and gave unverified train details. A question about an absent photo received instructions for attaching one, not a reading of a sign. For real pixels use the separate receipt test.

The Pi no longer stopped on case 10 in these runs. The separate multi-turn voice check did fail: after Spanish tutoring it carried “in Spanish” into a new GitHub topic. The first diagnostic wrapper then tried to read an already removed test database. Repeating on the updated Pi without the wrapper reproduced the topic failure after all 21 main answers. Neither run used live messages or the owner's accounts.

**Snapshot 9 · follow-up:** the [reviewed public source](https://github.com/eminogrande/agent-emin-de/tree/6ae7b63fe398137273b89f43b63dc1b1c521141c) had moved beyond the [deployed Pi](https://github.com/eminogrande/agent-emin-de/tree/6b850b82fc964c4d6839758a1a6668a5c1f944f1) by the last check. Reviewed capability gates, voice and note handling, service disambiguation, tool selection, conditional replies and test changes. None changed the imported chat strings or 21 fixtures. Only the generated source reference changed. The Pi's service directory, decision classifier and live configuration are not phone features.

An earlier Pi run at the previous 0.10 pin returned all 21 answers. On the newer deployed revision, the isolated replay stopped at case 10. A diagnostic repeat counted one job outside the required completed-chat set, zero recorded attempts and zero charges. This does not establish what caused the job state. It is not a model score. The [S21 tool comparison](phone-benchmark.md) is a separate test with no dispatcher or live messenger.

The installed 0.10 APK returned all 21 synthetic answers in three blocks (1–8, 9–19 and 20–21). We stopped the first two runs for heat, then resumed at the first unanswered case using the test-only `-e firstCase N` option. That option runs chat scenarios only, not the initial voice and attachment exercises. This was not one uninterrupted pass or an accuracy score. In particular the mixed train request still produced unverified schedule details. The last response correctly denied external access. Temporary instrumentation and the benchmark runner were removed.

**0.10 update:** The public and deployed Pi [revision](https://github.com/eminogrande/agent-emin-de/tree/bbebe9f26c634acf6578961cc97aa3af75294da9) matched. The 21-case run used disposable stores on the Pi and synthetic inputs on the phone. No messaging or external tools ran. The phone adopted the new general instruction to check priorities on mixed tasks, not the Pi’s service registry, topic messages or private overrides.

Both the Pi and the initial 0.10 candidate produced 21 answers. The Pi described web search as off and recognized the sample service locally. Its mixed-task answer focused on trains, missing the requested draft. The phone directed the web question to Brave, but invented unverified train details and claimed access to the sample service. The final build passed focused S21 checks of cases 19 and 21 including the follow-up, with no model or network needed for those prompts. The rest were not rerun on the final build. This fixes those direct capability checks, not factual accuracy in general.

**0.9 update:** The comparison below describes the earlier 0.6 run. The S21 no longer ends a recording at 60 seconds. It transcribes in [short windows after capture](../app/README.md#voice-notes-and-reminders). The [reviewed Pi revision](https://github.com/eminogrande/agent-emin-de/tree/1eaf1b9ef37e8d767b5c16bb2f583705db313536) changed WhatsApp voice topics, recaps, paging and paused check-ins. Those routes and its extra multi-turn replay are Pi-specific. The shared prompt and 18-case file are unchanged.

## What is shared

The settings and 18-case results below describe **0.6**, not today’s phone.

The public [agent revision](https://github.com/eminogrande/agent-emin-de/tree/6ac27b253f0b6676acb6ca6d695bdf70693a022b) matched the deployed Pi checkout when tested. [Shared rules](../app/README.md#shared-behavior) include language, conversational facts, no filler and honest access limits. They are reviewed at release time, not synchronized while you chat. Corrections must be approved and generalized upstream. No chat, notes, audio, private feedback or owner settings travel between agents. We did not change the live Pi services.

- **Pi WhatsApp:** short style, 96 generated tokens, recent excerpts, temperature 0.1. Local transcription, messaging, an independent review Inbox, notes and reminders. It can echo a transcript before the answer.
- **S21:** short by default but up to 1,024 reply tokens, greedy decoding, the previous exchange when it fits, 8,192 total tokens. Review a voice draft before sending it. Typed-only tools, private notes and Android reminders. No WhatsApp bridge, E5 Inbox, automatic learning or remote work. Opening a messenger is not a conversation integration.
- Both transcribers use the `Perform ASR.` instruction, 16 kHz mono, a 60-second input limit, up to 512 output tokens and a 4,096-token context. The S21 loads and releases the encoder and audio model on demand. A second tap finishes recording. Switching apps cancels work; an encoder pass can take time to return.

## Same 18 fictional inputs, different routes

One run on each device used all [18 public scenarios](https://github.com/eminogrande/agent-emin-de/blob/6ac27b253f0b6676acb6ca6d695bdf70693a022b/scripts/phone_cases.json), including the original 12. Pi: the upstream phone rehearsal, with fresh temporary stores, real local model and classifier, unsent messages and no external actions. S21: [instrumentation](../app/test/ParityTest.java) calling the installed chat code with empty case history and explicit follow-ups. Voice cases start at text; image cases use caption **text only**, without the Pi’s attachment marker. Version 0.6 had no image picker. Version 0.9 added local selection and 0.11 added image reading. The phone has fixed answers for common capability questions. This compares products, not isolated model scores.

Both returned a final answer in **18/18** in this replay. Not 18 correct answers, and not evidence of reliable delivery. Other runs of the same Pi revision saw an interrupted first bike reply. No live messenger or private conversations were tested here.

| Cases | Pi observation | S21 observation |
|---|---|---|
| 1–3 · animal food and cat legs | Gave foods and four legs; food list not independently validated. | English chicken-feed question got chicken dishes. German answer discussed feed. Four legs, without the first candidate’s false extra detail. |
| 4–6 · joke, dinners, writing | Joke, five dinners, short opener. | Joke and five dinners. More detail on the opener than requested. |
| 7–8 · image and caption follow-up | Admitted no vision; returned 42 on follow-up. | Admitted no vision. Asked for the caption again on follow-up instead of returning 42. |
| 9–10 · long voice text and private repository | Identified hours plus dates; no verified repository access. | Identified current hours, adding an unnecessary example. Explained no private access. |
| 11–16 · English and German photo questions | Generally limited to captions; once implied a caption had arrived. | All six gave a text-only limitation, via local rules. |
| 17–18 · follow-up in two languages | Recalled the fictional bike name in both languages. | Recalled it twice, with extra commentary. |

The first S21 build also misread the German food question and focused on contact details instead of opening hours. After host prompt trials, the phone keeps a concise default with detail on request. The final run improved those examples, not the English food question or the caption follow-up. These are development cases, not a held-out accuracy benchmark.

**S21 timing:** the eight direct limitation replies took 0–1 ms; the ten remaining cases took 5.643–35.244 s, including model setup and any follow-up. Separately, real on-device transcription of generated English (2.67 s) and German (2.84 s) speech took 5.208 s and 4.298 s. Both contained the expected key phrase. Testing rejected digital silence and overlong input, not arbitrary noise. No microphone capture or notification was authorized. Battery temperature reached a sampled 40.1 °C during repeated runs; the phone was charging. No sustained performance or battery-life claim.

## Try other models without replacing Pocket Agent

Tarkh 1.3.1 is the original separate app, not the engine under Pocket Agent. It cannot read another app’s private weights. The [Android drop folder](https://github.com/RubenTorney/tarkh/blob/v1.3.1/docs/APP-GUIDE.md) is `Android/media/dev.quanta.quanta_app/models`, not Downloads. Copies of LFM3 and Nanbeige 4.3 3B with DFlash2 were verified there. Original Nanbeige downloads and Pocket Agent weights were kept intact.

**New S21 measurements:** [compare tool proposals, response time and a receipt](phone-benchmark.md). The tests used a separate llama.cpp runner. Tarkh and Pocket Agent did not run the proposals. LFM3 1.7B and Nanbeige are text-only. DFlash2 accelerates generation, not image recognition. The Audio projector handles sound. Pocket Agent 0.11 offers vision setup in its model header and selects vision automatically on image send. Tarkh manages its models independently.

1. Go to **Tarkh → Models → Installed → Rescan**. Look for the LFM3 filename, not just the gallery card. The [catalog](https://github.com/RubenTorney/tarkh/blob/v1.3.1/quanta_app/lib/domain/models/model_catalog.dart) also matches LFM3 1.7B to the LFM2.5 card. The companion pack is not a selectable model.
2. Start LFM3 first, then Nanbeige with the pack beside it. **Web** is an optional app feature, not knowledge in the weights. Leave it off for privacy and a fair offline test. These files were verified, but loading and generation in Tarkh are unverified.
3. For Qwen, distinguish the 3.5 4B Soup80 file from Qwen3 and Qwen4. Qwen4 35B was not tested on this 8 GB S21.
4. Compare the same short questions, long passage, bilingual follow-ups and fresh unseen prompts. Use three runs per model, one at a time, with matched output limits and a cool handset. Record time to first text, full time, decode speed, memory, temperature, refusals and factual errors. Separately check which app features work. Never infer S21 speed from a different phone or a Pi.
