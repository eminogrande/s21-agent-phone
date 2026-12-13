# S21 handover · Pocket Agent 0.13 · 14 December 2026

[Release and downloads](https://github.com/eminogrande/s21-agent-phone/releases/tag/s21-2026.12.14.2) · [Checksums and model sources](../SOURCES.md) · [Open proof of concept #11](https://github.com/eminogrande/s21-agent-phone/issues/11) · [Pi implementation notes](pi-vision-handoff.md)

**Start with the working phone, not a flash.** The Galaxy S21 (SM-G991B, o1s, Exynos 2100, 8 GB) boots RestlessOS on Android 17. Keep it, its data and the existing launcher. Do not wipe, replace Android or relock the bootloader. Lineage recovery was used during bring-up, not the LineageOS system. [What happened and what remains uncertain](bring-up.md).

## Resume here

1. Open **🤔 Pocket Agent** from Launcher3. No initial setup is needed on the provisioned phone. The installed development build is `de.emin.agentphone` version 13. The APK does not contain the models.
2. Tap **+**, choose a local picture, leave the caption empty and press Send. Expect a description of the subject, surroundings, colors, positions and readable text. For a short reply, attach the image with a specific question instead.
3. Ask about a detail **in the answer** without attaching the image again. The next three turns can reuse the caption and visible answer, not the original pixels. A new attachment or `/new` stops reuse. Reattach to inspect something the answer missed. The saved thumbnail is for display only.
4. For an independent check, use the [synthetic receipt](../app/test/market.png). Look for the blue rectangle above the red circle, code `K7M-4082` and total `6,40 EUR`. Ask separately for the code, circle color and total. A fourth question about the picture should prompt for another attachment.

**What changed:** 0.12 asked for a brief description. 0.13 changes only the default image request and its representation in follow-up history. The same on-device model included the shapes and code previously omitted, but called the white background light gray. The description took about 31 seconds instead of 16. Three follow-ups recovered the requested facts in 25–30 seconds each; two repeated themselves. This is [one synthetic example](phone-benchmark.md#pocket-agent-013), not a general accuracy claim. The reported short answer on a personal photo has not been reproduced.

## What runs where

- **Phone:** LFM3 1.7B Uncensored for chat, LFM3 Audio 2B for dictation and LFM3-VL 2B for pictures. No network permission or Pi dependency. One model runs at a time. Selected English/German requests such as translation use vision first, then pass observations as quoted text to the chat model after vision unloads. No hidden extraction is saved.
- **Actions:** direct typed commands can check battery, open supported apps, manage notes and request reminders. “Install F-Droid” opens the official website, not an unattended installer. Model output, image text and voice cannot execute commands. Opening a messenger does not read it or send a message. Keep sign-in and verification on the handset.
- **Separate systems:** Tarkh has its own model library. The public and deployed [Pi revision](https://github.com/eminogrande/agent-emin-de/tree/359b682baa95861bcb09e1120ec7e8262fdff3c0) matched at review. Shared rules and fixtures did not change. The S21 update did not deploy Pi vision or change messenger handling. [Shared checks and limits](comparison.md).

## Reproduce without owner data

Use the release tag, not a moving branch. Follow the [build guide](../app/README.md#build) and [host test](../app/README.md#local-test-without-a-phone). The image request lives in [Agent.java](../app/src/de/emin/agentphone/Agent.java); [MainActivity.java](../app/src/de/emin/agentphone/MainActivity.java) selects recent turns; [LocalModel.java](../app/src/de/emin/agentphone/LocalModel.java) formats them. Do not change the translation prompt just to change the no-caption default.

Before any device command, select the intended S21 by its private serial. Verify model, device, completed boot and Android owner profile 0. Never target another attached device. Do not interrupt a live session. Use a matching signing key for in-place updates and the [separate test package](../app/README.md#shared-behavior). If the key differs, use a separate test handset; do not uninstall the owner's app or clear storage.

With both packages and verified models installed, run each command separately on a cool device:

```sh
test_component=de.emin.agentphone.test/de.emin.agentphone.PhotoChatTest
adb -s "${S21:?select the verified S21}" shell am instrument -w -r -e mode description "$test_component"
adb -s "${S21:?select the verified S21}" shell am instrument -w -r "$test_component"
```

[PhotoChatTest](../app/test/PhotoChatTest.java) uses disposable history and the real composer, not the picker. Check for `passed=true` and inspect the synthetic answers. The second run requests only the total, code and color. On this S21 that took about 15 seconds, with follow-ups around 10 seconds each. Monitor battery temperature and Android thermal status; pause between runs. Remove only the temporary test package afterward. Keep private chats, photos, serials, keys and logs out of GitHub.

## Next work, in order

1. **Owner check:** try a normal photo and the real picker offline. Check whether the details are useful and whether missing information triggers a request to reattach rather than a guess. Test dictation longer than a minute: red mic sends, square stops for editing, × discards.
2. **Finish the reversible HOME proof:** Launcher3 is still the default. With the owner present, use the model header → **Home app settings**, verify Home and return after reboot and unlock, then confirm Launcher3 can be restored. Do not disable the fallback launcher. Issue #11 remains open: no autonomous tool loop or silent app installation.
3. **Reliability:** verify reminder notification delivery and cancellation with permission, measure sustained heat and battery use, and check App Store 37 startup. Keep generated actions inert. For Pi vision, start with the [isolated experiment](pi-vision-handoff.md), not a live inbox.

To revert the description change, prefer an explicit short caption. If a code rollback is needed, restore the 0.12 behavior in a higher-version, same-signer update. Follow the [release rules](../AGENTS.md) for every iteration.
