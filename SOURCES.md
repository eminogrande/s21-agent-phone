# S21 sources and checksums · s21-2026.12.14.1

[Pi vision handoff](https://github.com/eminogrande/s21-agent-phone/blob/s21-2026.12.14.1/docs/pi-vision-handoff.md) · Pocket Agent 0.12 uses the existing private weights. The test receipt is synthetic. No Pi vision package was installed.

This is an inventory of the phone project, not a set of instructions to flash all these files. **Only the installed applications section describes the current APK set managed or observed during this work.** It is not an inventory of private user apps or every Android system package.

SHA-256 identifies the exact bytes used. A digest obtained locally is not independent proof of origin. Where possible we also verified publisher digests or signing keys. Some URLs are publisher landing pages or rolling downloads: a later version should have a different hash. Never downgrade an app just to match this snapshot. Do not mix up the standard RestlessOS image and the EROFS variant.

The release provides a plain SHA256SUMS file using the names below. Some files have descriptive names to distinguish versions. Compare only the entries you intend to use. Third-party binaries, firmware, tools and models are subject to their own licenses. No third-party files are rehosted here.

## Installed applications

| File | Bytes | SHA-256 | Source and purpose |
|---|---:|---|---|
| `Pocket-Agent-0.12-arm64.apk` | 6595733 | `b729514fae0f1904de848c9a1b9eaf14c1da712962367624ad055663f45a5c5e` | [Project APK](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.14.1/Pocket-Agent-0.12-arm64.apk) · de.emin.agentphone 0.12 (12), development build. |
| `Bravearm64Universal.apk` | 215094011 | `6732b97211367987c5722584e45f6b96283754a4ce2055b0276abc914ccc333c` | [Brave 1.101.63](https://github.com/brave/brave-browser/releases/download/v1.101.63/Bravearm64Universal.apk) · com.brave.browser (430106304). Publisher asset digest matched. Browser role and welcome screen verified. |
| `Signal.apk` | 118084319 | `6aba97e2bb592acc281024d48511c96dae66f528461181fe164999e3c0ae2c78` | [Signal 8.38.5](https://updates.signal.org/android/Signal-Android-website-prod-universal-release-8.38.5.apk) · org.thoughtcrime.securesms (179102). Website distribution; update manifest hash and [signer](https://signal.org/android/apk/) matched. |
| `WhatsApp.apk` | 174638550 | `746867528554699d6f5ae39f3c7444d980ea1361c1ed6f050705bfd6f6114643` | [WhatsApp 2.26.49.75](https://www.whatsapp.com/download/android) · com.whatsapp (264907516). Direct publisher download; both signing keys match [WhatsApp’s published fingerprints](https://www.whatsapp.com/.well-known/assetlinks.json). Temporary CDN URLs deliberately omitted. |
| `F-Droid.apk` | 12774751 | `dac55a0d17b1edf7e7286b48cfbd70c7c52fbb32a00af062c68830a437c47959` | [F-Droid 2.0.3](https://f-droid.org/packages/org.fdroid.fdroid/) · org.fdroid.fdroid (2000053). [APK](https://f-droid.org/F-Droid.apk) certificate and [detached signature](https://f-droid.org/F-Droid.apk.asc) verified against [published keys](https://f-droid.org/en/docs/Release_Channels_and_Signing_Keys/). |
| `Tarkh-v1.3.1-arm64.apk` | 19680347 | `fd65f88d844be66c40058d2832f7a684685d4b739def8249d3b9fb88d60dd54b` | [Tarkh 1.3.1](https://github.com/RubenTorney/tarkh/releases/download/v1.3.1/Tarkh-v1.3.1-arm64.apk) · dev.quanta.quanta_app (2008). GitHub release digest matched. |
| `AppStore-37.apk` | 4091420 | `23dc49313d2ff508b0249f767a81ed48892e57b90ed1094a8d094fd41f6df3b7` | [App Store 37](https://github.com/GrapheneOS/AppStore/releases/tag/37) · installed again, hash rechecked. Previously crashed on startup; not launched this time. |
| `Messaging-19.apk` | 21697004 | `c8d5d3e39ba58968b802a3b4df83bd81badc198a5ff61469a42a1c4b158989de` | [System Messaging 19](https://github.com/GrapheneOS/Messaging/releases/tag/19) · com.android.messaging (20000019). Existing update over 16, observed only. Hash from installed base APK; descriptive filename, not a hosted asset. |

## Models

| File | Bytes | SHA-256 | Source and purpose |
|---|---:|---|---|
| `LFM3-1.7B-Uncensored-AD-Q4_K_M.gguf` | 1132208000 | `b22df65673b54ed326f18f74826d76f3b65dadc237ffd6306cd52be04544827d` | [AtomicChat LFM3](https://huggingface.co/AtomicChat/LFM3-1.7B-Uncensored-GGUF/resolve/3ad712542eb9de349dbd28f2739b69c925cdec7d/LFM3-1.7B-Uncensored-AD-Q4_K_M.gguf) · checked against the local reference, imported by Pocket Agent. Same verified bytes copied to Tarkh’s model folder. |
| `LFM3-Audio-2B-Q4_K_M.gguf` | 1099626016 | `9a773289bd321ed879cd3a76545f6aca506e403851a45fb315420aee45625be2` | [LiquidAI LFM3 Audio 2B Q4_K_M](https://huggingface.co/LiquidAI/LFM3-Audio-2B-GGUF/resolve/16545e15b5d3a32fb419bc7a35a5874eff7ff830/LFM3-Audio-2B-Q4_K_M.gguf) · verified against the Pi copy; imported privately on S21. |
| `mmproj-LFM3-Audio-2B-Q4_K_M.gguf` | 172418048 | `1a3a895160aad17c1f52117a6ee4cea8e68988651ea5a33c5b990539e8eae81d` | [LiquidAI LFM3 Audio projector Q4_K_M](https://huggingface.co/LiquidAI/LFM3-Audio-2B-GGUF/resolve/16545e15b5d3a32fb419bc7a35a5874eff7ff830/mmproj-LFM3-Audio-2B-Q4_K_M.gguf) · verified against the Pi copy; imported privately on S21. |
| `Nanbeige4.3-3B-Tarkh-Boost-Mobile-GSQ-Q4_0.gguf` | 2641513056 | `8ca84e907b0a4dd36c57ce45603d5787605ce6f5056a1bb8460b4cb314928056` | [RTorney model](https://huggingface.co/RTorney/Nanbeige4.3-3B-Tarkh-Boost-GGUF/resolve/35cc5ec7cf679d7014575c82441e482899223a18/Nanbeige4.3-3B-Tarkh-Boost-Mobile-GSQ-Q4_0.gguf) · verified in Downloads and Tarkh’s scanned folder; benchmarked with llama.cpp, not the Tarkh app. |
| `nanbeige43-dflash2-q4.pack` | 491309632 | `54b70e0750a69af0fc00dd5f53fd7a78d1dac6a9df62690945b500413a218af1` | [RTorney DFlash2 companion](https://huggingface.co/RTorney/Nanbeige4.3-3B-Tarkh-Boost-GGUF/resolve/35cc5ec7cf679d7014575c82441e482899223a18/nanbeige43-dflash2-q4.pack) · same revision; copied and verified beside Nanbeige in both folders, not benchmarked. |
| `Qwen3.5-4B-Tarkh-QAT-DistillV5-Soup80-Q4_0.gguf` | 2549795040 | `40547398187758bb4ddd5d1190b91243ab32e512c402d9b4b7133d89aea97385` | [RTorney](https://huggingface.co/RTorney/Tarkh-Agent-Mobile-GGUF/resolve/fef20f522fb3390dcbc4116f936ac95fd7f0175a/Qwen3.5-4B-Tarkh-QAT-DistillV5-Soup80-Q4_0.gguf) · verified in Tarkh’s model folder. Benchmarked separately, not active in Pocket Agent. |
| `mmproj-Qwen3.5-4B-F16.gguf` | 672423616 | `cd88edcf8d031894960bb0c9c5b9b7e1fea6ebee02b9f7ce925a00d12891f864` | [unsloth](https://huggingface.co/unsloth/Qwen3.5-4B-GGUF/resolve/e87f176479d0855a907a41277aca2f8ee7a09523/mmproj-F16.gguf) · publisher name `mmproj-F16.gguf`; Qwen3.5 4B alias, verified in Tarkh’s model folder. |
| `LFM3-VL-2B-QAD-Q4_0.gguf` | 1049615648 | `621c455376cb96a20891697deb9975c6fb47dd5ea98ed3ad1f3b7e8f24f0b1e6` | [LiquidAI](https://huggingface.co/LiquidAI/LFM3-VL-2B-GGUF/resolve/1add221a5ea6c047fcf1eaaf2d247939d7cf8849/LFM3-VL-2B-QAD-Q4_0.gguf) · verified in Downloads/Pocket-Bench and imported into Pocket Agent private storage for on-demand image requests. |
| `mmproj-LFM3-VL-2B-Q8_0.gguf` | 203031872 | `c5c5b58d544a18da919172d2d0368090ea1a4a351b6feb7f8a326a264a5918ab` | [LiquidAI](https://huggingface.co/LiquidAI/LFM3-VL-2B-GGUF/resolve/1add221a5ea6c047fcf1eaaf2d247939d7cf8849/mmproj-LFM3-VL-2B-Q8_0.gguf) · matching vision projector. Verified in Downloads/Pocket-Bench and imported privately alongside the vision weights. |

## Shared upstream inputs

| File | Bytes | SHA-256 | Source and purpose |
|---|---:|---|---|
| `WHATSAPP.md` | 139 | `dc4a926c5e182f7e8c89bf9ed2cd5e252373872490d4ff1077740b4db5e2fe93` | [Shared chat style](https://github.com/eminogrande/agent-emin-de/blob/359b682baa95861bcb09e1120ec7e8262fdff3c0/emin/WHATSAPP.md) · upstream source, not shipped as a file. |
| `agents.py` | 40642 | `217c6044afe14a7e28644ed392cb376f31754d5679663b2ea63dba908b2d0e88` | [Chat boundaries, read as data only](https://github.com/eminogrande/agent-emin-de/blob/359b682baa95861bcb09e1120ec7e8262fdff3c0/emin/agents.py) · upstream source, not shipped as a file. |
| `phone_cases.json` | 3701 | `30844bfd012fecb4abab34ed2ccc727848306d33b05749339dd4feb6eaff1810` | [21 synthetic cases, test only](https://github.com/eminogrande/agent-emin-de/blob/359b682baa95861bcb09e1120ec7e8262fdff3c0/scripts/phone_cases.json) · upstream source, not shipped as a file. |

## System and recovery

| File | Bytes | SHA-256 | Source and purpose |
|---|---:|---|---|
| `RestlessOS-arm64-ab-17.0.0-202611021750.img.xz` | 942916716 | `321e4834585876c3f4e78a93f5ea2176046958cf0292aec3ffc09936f237e81a` | [RestlessOS system](https://github.com/cawilliamson/treble_restlessos/releases/download/17.0.0-202611021750/RestlessOS-arm64-ab-17.0.0-202611021750.img.xz) · standard ARM64 AB, not EROFS. Compressed archive verified against release metadata and SHA-512. |
| `RestlessOS-arm64-ab-17.0.0-202611021750.sha512sum` | 714 | `c16ff5a325def2277d8e23dc1bbd9146f378b7040b6038738a529027ef87631c` | [RestlessOS checksum file](https://github.com/cawilliamson/treble_restlessos/releases/download/17.0.0-202611021750/RestlessOS-arm64-ab-17.0.0-202611021750.sha512sum) · includes multiple variants. |
| `OrangeFox-R12.0-Unofficial-o1s.img` | 66723856 | `b49725fa1cfe209c8f69d31714fb68f1d804edbfc9221239b837afff3058ac24` | [OrangeFox o1s thread](https://xdaforums.com/t/recovery-unofficial-orangefox-12-1-for-galaxy-s21-5g-exynos-o1s.4801620/) · unofficial R12.0 filename, despite a later thread title. Earlier recovery, replaced. Local digest, not the partition readback. |
| `vbmeta_disabled.img` | 4096 | `e9f0f23cf362fd9ed921ef7da04716e987370949cef7480d26afc60fd761bf5b` | [Same o1s distribution](https://xdaforums.com/t/recovery-unofficial-orangefox-12-1-for-galaxy-s21-5g-exynos-o1s.4801620/) · historical verification-disabled metadata image. Local hash, not a recommendation or evidence of current lock state. |
| `HariKernel_v5.2_AOSP-GSI_o1s.zip` | 18108569 | `6ee6a6b746cef7ce387853442b4dc3da1d79bdc5ad6a23eef3d42bedbab2dd9d` | [HariKernel v5.2](https://github.com/haridhayal11/android_kernel_samsung_exynos2100/releases/download/v5.2/HariKernel_v5.2_AOSP-GSI_o1s.zip) · historical AOSP-GSI kernel archive. Live kernel string agrees with v5.2; hash is of the ZIP, not the boot partition. |
| `recovery.tar` | 67112960 | `c0a0504b1c810389cf536374fac55bf47efbc5a0b3eec9f7bef2690d17e8ca44` | [October 6 o1s Lineage 23.2 recovery](https://github.com/Macktherealonereally/Exynos-LineageOS-Mack-ROM/releases/download/lineage-23.2-20261006/recovery.tar) · release archive, digest verified. |
| `recovery.img` | 67108864 | `c1699a02b00b1843e05a87b6291f5af59f98dea918ae8990bd3e76bd1426568f` | Extracted from the preceding tar; last recovery write matched this digest on readback. No other image from that release was installed. |

## S21 benchmark and replay artifacts

| File | Bytes | SHA-256 | Source and purpose |
|---|---:|---|---|
| `phone_bench` | 6835584 | `9681987e09dcd773f25349a03ba2c1aeaddd082a6ac5473ea91adadbc52ebca8` | [Standalone test](app/test/phone_bench.cpp), local stripped ARM64 build using the pinned llama.cpp below. Temporary, not in the app. |
| `market.png` | 18177 | `e8c79075b418cbb3786c2482bada957c3356b77927f6d6986262d863b4db4726` | [Original synthetic receipt](app/test/market.png). No owner image. |
| `phone-tests-resume.apk` | 697050 | `d259b7d4e0de941bee528f049790a18e0cef20c4f2ceb8b72ce764b6431ce44a` | [Isolated replay instrumentation](app/test/ParityTest.java), local development build for resuming interrupted cases only. |

## Tools, previous builds and unused downloads

| File | Bytes | SHA-256 | Source and purpose |
|---|---:|---|---|
| `heimdall-2.0.2-macos-arm64.tar.xz` | 50199040 | `c04645333f4f15c60665ac38aa2be316789a0f5ee0715370d784736a6cea2087` | [Heimdall for Apple Silicon](https://github.com/fathonix/heimdall-osx-arm64/releases/tag/heimdall-2.0.2) · native 2.0.2 worked. Archive matched the accompanying checksum file. |
| `heimdall-arm64` | 162352 | `636997aca4845d1ff253bf30adc98b4f2bd7a9fafbdceda7e7647527d17843ef` | Native arm64 command-line binary extracted from the preceding archive. Both executable names here include architecture to avoid a name collision. |
| `heimdall-x86_64` | 255200 | `c4ba379a5ea75d108eb89e3bdce1307bdbb592f8a83f25c91217d53b6f5dea65` | Retained Intel binary. Heimdall 2.2.2 under Rosetta failed to end sessions cleanly. |
| `TWRP_AIO_Fix_v5_GSI_exynos2100.zip` | 8698 | `3001684ea40024911d1db6ef67e8e56618fc2581761a0f14d4a0c2e32432792c` | [Community reference](https://gist.github.com/drnightshadow/cb68f9400a982afbe8b43d785804c38e), not an authenticated original URL. Inspected only; not installed. |
| `lineage-23.2-20261119-UNOFFICIAL-o1s-NG.zip` | 1293358764 | `3343ea503de5cafc7cca783887f675e9f70176edb89749b57a30843db7abe725` | [November 19 LineageOS alternative](https://github.com/Macktherealonereally/Exynos-LineageOS-Mack-ROM/releases/download/lineage-23.2-20261119/lineage-23.2-20261119-UNOFFICIAL-o1s-NG.zip) · complete Google-free system ZIP verified but **never sideloaded**. |
| `llama.tar.gz` | 40280206 | `ae4c18b66e8aaadd435fdb9984ebd2e44527c90031422cb5d5f28d86103c568a` | [llama.cpp 72a780e6](https://codeload.github.com/ggml-org/llama.cpp/tar.gz/72a780e6a6b5e64aee96379f67765760003d7948) · source archive pinned in the build. CPU-only JNI, including mtmd for audio and still images. |
| `Pocket-Agent-0.1.apk` | 5223020 | `48466bf7f6755ea50addb9dacd5344e4424d1f207e4b4b7d6f5fd441156c29e7` | First local build, tested on the host. Superseded before provisioning. |
| `Pocket-Agent-0.2.apk` | 5223020 | `667b65791e621c1fd1d32495135594ce58e2ba68d52d9939eed53ff4ae9b6abd` | First launcher installed on this phone. Superseded by 0.3. |
| `AppStore-36.apk` | 2740009 | `0247e7ad3f244cf7d79a00b1bc5780cbf195da6484ad6545b4940223ddb24e52` | [Bundled App Store 36](https://github.com/GrapheneOS/AppStore/releases/download/36/AppStore-36.apk) · app.grapheneos.apps. Worked after the earlier rollback; superseded again by 37. |
| `Pocket-Agent-0.3-arm64.apk` | 5223020 | `5b821923852ea456de768bc19f966e6efe7c9491b1281cbfc2400d696a71e668` | [Previous project APK](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.13.1/Pocket-Agent-0.3-arm64.apk) · de.emin.agentphone 0.3 (3), development build. |
| `Pocket-Agent-check-0.4.apk` | 12715 | `182b25b9cf4aeffe2b51c22a3cbe12dc350fe48606599f0fade02832890b8de8` | First temporary 0.4 test: model hash, Markdown and a repetitive stress prompt. Superseded by the bounded check. |
| `Pocket-Agent-check-0.4b.apk` | 12715 | `45789dea6e89011ff43eaebea0be8af98c298127c641292ad34be55e342974a0` | Temporary 0.4 verification of the composer, model digest, Markdown and a forced 128-token reply limit. Removed after testing. |
| `Pocket-Agent-0.4-arm64.apk` | 5243500 | `d3e5414ac348f693feebbdee6c0903da68cca95c3dfac6d9464dd1de64dd6f02` | [Previous project APK](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.13.2/Pocket-Agent-0.4-arm64.apk) · de.emin.agentphone 0.4 (4), development build. |
| `Pocket-Agent-0.5-arm64.apk` | 5243500 | `89a5f0e637d0d08a58e6249eabb759b0fd864283439f06081a927c0e781e4e00` | [Previous project APK](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.13.3/Pocket-Agent-0.5-arm64.apk) · de.emin.agentphone 0.5 (5), development build. |
| `Pocket-Agent-0.6-arm64.apk` | 6521452 | `74228354e4d42dd4743a9a9a7bd91fd723e56b4b4dc7c03c750afdd50375c462` | [Previous project APK](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.13.4/Pocket-Agent-0.6-arm64.apk) · de.emin.agentphone 0.6 (6), development build. |
| `Pocket-Agent-0.8-arm64.apk` | 6538389 | `3e7597a36a8be332bf59776a4702eb1ecb440af0388ddf095155d0cffda7025b` | [Previous project APK](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.13.6/Pocket-Agent-0.8-arm64.apk) · de.emin.agentphone 0.8 (8), development build. |
| `Pocket-Agent-0.9-arm64.apk` | 6571157 | `ae1eb444f60855688b9dca36b19ccb44e49c9d149e9b99f2be220cabcfbe4ac0` | [Previous project APK](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.13.7/Pocket-Agent-0.9-arm64.apk) · de.emin.agentphone 0.9 (9), development build. |
| `Pocket-Agent-0.10-arm64.apk` | 6571157 | `6a2c4f5dbc30bdef188bfe68e7cada4c1946bb040ed0e18bef1469971058d52a` | [Previous project APK](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.13.8/Pocket-Agent-0.10-arm64.apk) · de.emin.agentphone 0.10 (10), development build. |
| `Pocket-Agent-0.11-arm64.apk` | 6595733 | `b6048f68c4e8583a8194ee25651024424044f5e1892cf2c3c7729f7fad603b80` | [Previous project APK](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.13.10/Pocket-Agent-0.11-arm64.apk) · de.emin.agentphone 0.11 (11), development build. |
| `Pocket-Agent-0.12-candidate.apk` | 6595733 | `363ffb17918a7621f52458c06d0f7d021dcb646eeacf1365e03edf7fb0b50c75` | First development build. Recovered the fields but echoed old formatting. Superseded in place, not distributed. |
| `Pocket-Agent-photo-check.apk` | 721689 | `ea93a569321fe8323407e1f3bc211ccd9a845adb114a2c0438741bd7b5117afd` | Local [composer replay](app/test/PhotoChatTest.java) before adding third-turn and expiry checks. Temporary, not distributed. |
| `Pocket-Agent-0.12-roles.apk` | 6595733 | `980bd424bd283e46166eec01b20f2bd5fcfd9d5bf499ade29429dea2433cb34b` | Second development build. Passed follow-ups but left the item names untranslated. Superseded in place. |
| `Pocket-Agent-roles-check.apk` | 721689 | `fcacca8bf1ed3b43c3a3c4f3532892626c13736b46e615976f4c90c5d0657571` | Temporary second test build. Added the third turn and expiry, but not yet the English item-name check. |
| `Pocket-Agent-check-0.12.apk` | 721689 | `46bbd7b90b4ca46970b60f05f2690273bda6e0bcbc121d95ca787ba3db8c4d75` | Final local [photo follow-ups](app/test/PhotoChatTest.java) and [translation checks](app/test/VisionTest.java). Temporary, not distributed. |
| `Pocket-Agent-check-0.11.apk` | 717593 | `19c7b6b0d28688363a7a020df903ad2d2de7f05f238268698b84415778d64a08` | [Local instrumentation](app/test/VisionTest.java) · synthetic receipt, cancellation, mapping, composer and regression checks. Temporary, not distributed. |
| `Pocket-Agent-memory-0.11.apk` | 717593 | `ef3d0f9e69e8d1550ac4798317f12137339a2dbf4919d3155a080162e16f2364` | [Second local test build](app/test/VisionTest.java) · adds process memory samples to the direct and handoff checks. Temporary, not distributed. |
| `Pocket-Agent-0.10-candidate.apk` | 6571157 | `476437a6cbf04613e32a0a42ba593f2f33a75a42fc7c6979c7c7f01231ee3753` | Initial local 0.10 build before correcting external tool availability answers. Superseded; not a release asset. |
| `Pocket-Agent-tools-check-0.10.apk` | 12778 | `e95cbff10854212986ac2d7f4b063b943dc552c82fe0664f8402b57f128df201` | Local temporary same-signer check for cases 19 and 21, split browser markup and Brave intent resolution. Removed; not distributed. |
| `Pocket-Agent-check-0.10.apk` | 697050 | `68e582276c13e6a8a84ed93e3c5dcd9533c02fc2707a35b35fad6d1ffe95f192` | Locally built temporary test package (app/test): status alignment, hidden calls, voice, documents and 21-case replay. Not distributed. |
| `Pocket-Agent-check-0.9.apk` | 692954 | `42fc47ef5aa1d633fa03ee1801ef54fc150e14ba8226ff94f6399f92b545fe1a` | Locally built temporary test package (app/test): synthetic documents, voice, composer and replay. Not distributed. |
| `Pocket-Agent-0.7-arm64.apk` | 6521452 | `c80f798aae37f6a701adc42808da0c553c56bebc48dc1b5cce861f5fd2846335` | [Previous project APK](https://github.com/eminogrande/s21-agent-phone/releases/download/s21-2026.12.13.5/Pocket-Agent-0.7-arm64.apk) · de.emin.agentphone 0.7 (7), development build. |
| `Pocket-Agent-0.6-candidate.apk` | 6521452 | `ea08db22d54a948223048a3d9f5dd7e189e28c3d47c3df02bab8f51d34ee05c6` | First test build before prompt and microphone icon refinements. Superseded, not the release APK. |
| `Pocket-Agent-0.5-candidate.apk` | 5243500 | `53bd6a433c1be27cd119372a3b16047d7bfbb9913bf6894661878ca9986be4c0` | First 0.5 candidate, superseded immediately after icon rendering failed the on-device check. Not the release APK. |
| `Pocket-Agent-composer-check.apk` | 12715 | `57f5ba0f77b3255866a26afd075968f4e602f533b96589c3dc8f80ed3d5712cb` | Temporary same-signer UI check for one-line layout, Enter configuration, context capacity and centered icons. Replaced by the metrics check. |
| `Pocket-Agent-metrics-check.apk` | 12715 | `f37c97ddd670c25485bf9bf19b58a854b44ba1481aad519a8a09bb8966209fcf` | Temporary tokenizer and native throughput check; removed after testing. |
| `Pocket-Agent-check.apk` | 12715 | `2d3a53fe00f78b56b24a1c3515576c91a658f2ce7181cfd3b9dff7d6531e69f9` | Temporary same-signer test package (de.emin.agentphone.test), used for the local model and intent checks and removed. Not a runtime dependency. |

## Verification and environment

- **Device:** Android 17 on o1s. See [the timeline](docs/bring-up.md) for what was written and when. RestlessOS upstream [release](https://github.com/cawilliamson/treble_restlessos/releases/tag/17.0.0-202611021750) identifies GrapheneOS 2026102100 as its base. This does not make the S21 an officially supported GrapheneOS device.
- **Installed packages:** compared on-device package versions and SHA-256 of the base APKs. Signal, WhatsApp, Brave, F-Droid and Tarkh passed Android signature verification. The local Pocket Agent development signer’s certificate SHA-256 is `9a3881a02731eaf2b2b8bed39fd2676c0d95b110acaa71e23564baebbf81d1ed`. Rebuilding with another keystore gives a different signer.
- **Store:** both store APKs matched their GitHub release hashes, with the same signer (`3384c31fce4a7c008a8f7b2652bc48cc4321f1d2c877b18e30a4ed619af12f6b`). The updated store crashed before the browser was installed; the system version opened after removing only its update.
- **Artwork:** original vector resources in [app/res](app/res/), built into the Pocket Agent APK. No third-party emoji assets or font dependency.
- **Build:** Apple Silicon Mac, [JDK 17](https://www.azul.com/downloads/), [Android SDK](https://developer.android.com/tools/releases/platform-tools) Platform 36, Build Tools 36.0.0, NDK 27.1.12297006, SDK CMake 3.22.1 and Platform Tools 36.0.2 (ADB and fastboot). [Build steps](app/README.md). libmtp 1.1.23 was temporarily extracted for a connection check, not installed on the phone.
- **Tests:** locally available Python 3.9.6, macOS speech synthesis and FFmpeg 9.0.1 for synthetic test fixtures. No speech samples or third-party models are release assets.
- **Exclusions:** partial downloads, transient build outputs, raw diagnostic logs, partition readbacks, backups, signing keys, device identifiers and account data are deliberately not release assets. The prior OrangeFox download is not interchangeable with an individual device’s recovery backup. No private partition images are needed to build the app.
