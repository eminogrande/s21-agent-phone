# Implementation roadmap

Each phase is one observable outcome. Do not start the next phase while the current one lacks proof.

## Phase 0: baseline boot proof

**Outcome:** the connected S21 boots one documented Android build normally.

- [ ] Select one device-specific `o1s` build.
- [ ] Record source URL, release date, maintainer, and license.
- [ ] Obtain the exact required recovery and install method.
- [ ] Verify checksums for ROM and recovery.
- [ ] Read the phone state and save current partition evidence.
- [ ] Install the baseline through its documented path.
- [ ] Complete boot proof checklist from `S21_BRINGUP.md`.
- [ ] Verify reboot persistence and basic hardware.
- [ ] Save logs and final `getprop` output.
- [ ] Confirm no Google packages are present if the baseline is de-Googled.

**Not done until:** Android reaches the home screen twice after reboot and the kernel is not the recovery kernel.

## Phase 1: native chat shell

**Outcome:** an APK provides a responsive single conversation and can be set as HOME.

- [ ] Create Gradle project and CI.
- [ ] Build a native message list and composer.
- [ ] Implement streaming message state and cancellation.
- [ ] Add typed message/tool-card models.
- [ ] Add local persistence and delete controls.
- [ ] Add maintenance screen and gesture.
- [ ] Set as HOME and verify Home behavior.
- [ ] Measure cold start and frame latency.
- [ ] Test on emulator and the baseline S21.

**Not done until:** cold boot opens chat and Home always returns to chat.

## Phase 2: local model runtime

**Outcome:** one small GGUF model answers offline on the S21.

- [ ] Benchmark two candidate models.
- [ ] Choose one based on quality, speed, RAM, and license.
- [ ] Integrate llama.cpp behind a narrow interface.
- [ ] Run inference in a separate process.
- [ ] Implement download, resume, hash, activation, and deletion.
- [ ] Stream tokens and enforce context limits.
- [ ] Unload after configured idle time.
- [ ] Measure cold/warm latency, RSS, heat, and battery.
- [ ] Recover from model crash without killing chat.

**Not done until:** airplane-mode prompts receive local responses and model crash recovery works.

## Phase 3: agent and policy engine

**Outcome:** the model can propose typed tools and the policy engine decides execution.

- [ ] Define tool schemas and result types.
- [ ] Implement registry and validation.
- [ ] Implement risk classes and approvals.
- [ ] Add local PIN flow for sensitive actions.
- [ ] Add step budget, timeout, and cancellation.
- [ ] Add provenance labels for untrusted content.
- [ ] Add audit log and redaction.
- [ ] Add prompt-injection test corpus.
- [ ] Verify invalid model output never executes.

**Not done until:** every tool call is validated, classified, audited, and cancellable.

## Phase 4: core Android tools

**Outcome:** the chat performs useful phone work through Android APIs.

- [ ] Device status, battery, storage, network.
- [ ] App list, launch, info.
- [ ] APK install and uninstall through system confirmation.
- [ ] Notification list, dismiss, reply, open.
- [ ] File picker and granted-file operations.
- [ ] Settings-panel navigation.
- [ ] Web fetch with bounded untrusted output.
- [ ] Optional accessibility UI control.
- [ ] Automation proposal and execution.

**Not done until:** the acceptance scenarios in `PRODUCT.md` pass on the S21.

## Phase 5: launcher hardening

**Outcome:** the phone behaves as a chat-first appliance while remaining recoverable.

- [ ] Remove unnecessary launcher affordances.
- [ ] Add status line and activity indicators.
- [ ] Add pause, safe mode, and maintenance controls.
- [ ] Verify permission revocation behavior.
- [ ] Verify reboot and watchdog idempotence.
- [ ] Add kiosk restrictions only after recovery is proven.
- [ ] Document every Android permission and exported component.
- [ ] Verify no unexpected network activity.

**Not done until:** a non-technical user can operate the phone and still recover it without the model.

## Phase 6: custom ROM integration

**Outcome:** a reproducible `o1s` build contains the agent as a controlled system component.

- [ ] Pin device and kernel sources.
- [ ] Document proprietary vendor-blob handling.
- [ ] Add the agent to the build as a privileged app.
- [ ] Expose only required signature permissions.
- [ ] Keep maintenance and recovery independent of the model.
- [ ] Build and sign with offline project keys.
- [ ] Document install and rollback.
- [ ] Verify the complete acceptance suite again.

**Not done until:** a clean install boots, the agent works, and recovery remains reachable.

## Phase 7: release validation

- [ ] Independent security review.
- [ ] Dependency and native-runtime review.
- [ ] Model license review.
- [ ] 24-hour idle battery and thermal test.
- [ ] Repeated reboot and crash test.
- [ ] Prompt-injection test suite.
- [ ] Update and rollback test.
- [ ] Final install runbook with hashes.

## Definition of done

The project is done when a clean S21 installation:

1. Boots directly into the chat.
2. Runs a local model offline.
3. Performs the accepted tool set with correct approvals.
4. Has no mandatory Google or Samsung services.
5. Keeps maintenance and recovery accessible.
6. Survives reboots and model failures.
7. Documents its hardware and security limitations honestly.
