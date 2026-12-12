# Handoff

## Purpose

This repository is a complete product and implementation brief for turning the connected Galaxy S21 into a local, chat-only agent phone. The next implementer should be able to start from these documents without reconstructing the earlier conversation.

## Owner decisions already made

- Target is the Samsung Galaxy S21 Exynos, SM-G991B, codename `o1s`.
- The product is chat-first: one native Android chat is the only normal interface.
- Local inference is the default; remote models are optional.
- No mandatory Google Play Services, microG, Samsung services, or cloud account.
- No Hermes, Debian container, or Termux requirement in the core runtime.
- Native Kotlin/Android implementation; no browser-shell product.
- Tools are explicit, typed, policy-gated, auditable, and cancellable.
- Accessibility and notification access are optional and user-visible.
- No root requirement for the MVP.
- A device-specific LineageOS foundation is preferred over a generic GSI.
- The S21 stays unlocked and connected for implementation work.
- Flashing and installation happen only after a baseline boot is proven.

## What the next person should do first

1. Read `README.md`, `docs/PRODUCT.md`, `docs/SECURITY.md`, and `docs/S21_BRINGUP.md`.
2. Inspect the phone read-only with ADB. Do not flash.
3. Record the current state in an issue.
4. Choose the baseline ROM and its exact recovery.
5. Get owner approval before the first destructive install.
6. Complete Phase 0 and attach boot-proof logs.
7. Then implement Phase 1 on a known-good Android device.

## Phone handling rules

- The phone is the owner's device and is expected to stay plugged in.
- Never flash an image for another S21 variant.
- Never erase EFS, param, persist, vbmeta_system, or misc without a documented reason and backup.
- Never relock the bootloader while custom partitions are installed.
- Stop after two identical failures and change the diagnosis method.
- Save exact commands, hashes, and logs for every boot experiment.
- Do not run destructive experiments merely to test a hypothesis.
- Ask before wiping data again.

## Current phone facts

- Serial: `R5CR701K92J`
- Model: SM-G991B / `o1s`
- Bootloader: unlocked, verified-boot state `orange`
- Currently boots OrangeFox recovery
- RestlessOS is present on the system logical partition but has not completed an Android boot
- No user data is expected
- Local artifacts and checksums are listed in `docs/S21_BRINGUP.md`

## Decisions still needed from the owner

- Baseline ROM: LineageOS 23.2 community build, iodéOS, or another device-specific build.
- Whether to use the phone's own recovery or the baseline ROM's recovery.
- Whether a SIM will be available for cellular testing.
- Whether the project should ever include root or only privileged system APIs.
- Whether remote chat transport is Telegram, WhatsApp, or neither.
- Which local model license is acceptable for redistribution.
- Whether a public release should ship models or only download instructions.

## Working agreements

- Use small atomic changes and prove behavior on hardware.
- Keep device images, models, keys, and private configuration out of Git.
- Do not weaken security controls to make a demo work.
- Do not describe the unlocked device as having verified-boot security.
- Prefer Android-supported APIs over accessibility workarounds.
- Treat model output as untrusted input.
- Review every new tool as a permission expansion.
- Update `docs/S21_BRINGUP.md` with every boot experiment.

## Useful existing work

The owner has two related private/local projects:

- `nuri-phone-hermes`: Termux-based Hermes agent, watchdog, messaging bridges, and accessibility control.
- `phoneuse-agent`: ADB bootstrap, Termux SSH setup, accessibility control channel, and farm control plane.

Reuse tested ideas and code patterns with attribution. Do not copy private configuration, keys, phone numbers, logs, or deployment secrets. The new product deliberately does not require Hermes or Termux at runtime.
