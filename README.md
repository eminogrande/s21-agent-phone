# S21 Agent Phone

A minimal, local-first **chat-only Android phone** for the Samsung Galaxy S21 Exynos.

The device boots directly into one conversation. A small language model runs on-device. The model understands requests and calls narrowly defined tools. Those tools operate Android, install apps, manage files, read notifications, run automations, and expose selected capabilities through MCP. There is no normal home screen, app drawer, Google feed, or Samsung UI.

> **Conversation is the launcher. Tools do the work.**

## Project status

**Implementation-ready specification, not a flashable release.**

The repository defines the product, architecture, security boundaries, tool contracts, build phases, acceptance tests, and lessons from an attempted S21 bring-up. No Android application or custom ROM has been built yet.

A connected Galaxy S21 is available for the implementer. It has an unlocked bootloader and currently runs OrangeFox recovery. See [`docs/S21_BRINGUP.md`](docs/S21_BRINGUP.md) before touching the phone.

## Product in one screen

1. Boot completes.
2. The default launcher opens one chat.
3. The user types or speaks.
4. A local model responds and proposes tool actions.
5. Low-risk actions run automatically; sensitive actions require confirmation.
6. Results appear as compact cards inside the conversation.
7. Home always returns to the conversation.

The phone should feel like a dedicated conversational appliance, not Android with a chatbot installed on top.

## Design principles

- **Local-first:** local inference is the default; cloud models are optional.
- **Minimal runtime:** native Kotlin/Android UI and service, not a browser shell.
- **No mandatory Google:** no Play Services, microG, or Samsung services.
- **No mandatory Termux:** Termux and Linux containers are optional power-user extensions.
- **One interface:** chat, tool cards, confirmation sheets, and a hidden maintenance screen.
- **Small model:** a compact instruction-tuned GGUF model via llama.cpp.
- **Explicit tools:** every action has a schema, permission level, executor, and audit entry.
- **Model is not authority:** model output never directly grants Android permissions or executes arbitrary shell.
- **Fast boot and idle:** no polling loops, no heavyweight framework, no desktop environment.
- **Recoverable:** hidden maintenance UI, recovery path, and reversible updates.
- **Honest hardware support:** SM-G991B / `o1s` first; no generic-GSI promises.

## Architecture

```text
┌──────────────────────────────────────────────────────────────┐
│ Android HOME: native Kotlin chat                             │
│ messages · tool cards · approvals · voice input · maintenance│
└─────────────────────────────┬────────────────────────────────┘
                              │ typed internal IPC
┌─────────────────────────────▼────────────────────────────────┐
│ Agent foreground service                                     │
│ conversation state · planner loop · tool registry · policies │
└──────────────┬──────────────────────────────┬────────────────┘
               │                              │
┌──────────────▼─────────────┐  ┌─────────────▼────────────────┐
│ Local model process        │  │ Tool executors               │
│ llama.cpp · GGUF · arm64   │  │ Android APIs · intents · a11y│
│ separate crash boundary    │  │ files · notifications · MCP  │
└────────────────────────────┘  └─────────────┬────────────────┘
                                              │
                              ┌───────────────▼────────────────┐
                              │ Optional extensions            │
                              │ remote OpenAI-compatible model │
                              │ MCP servers · Termux tools     │
                              └────────────────────────────────┘
```

The local model and agent runtime do not require root. A later custom ROM build may make the agent a privileged system component for smoother package and settings management, but root is not a product requirement.

## What the agent can do

Initial target capabilities:

- Answer questions and run small local tasks.
- Install and uninstall applications with confirmation.
- Launch apps and operate their UI through accessibility.
- Read, reply to, and dismiss notifications.
- Open websites and extract selected content.
- Manage files and shared storage.
- Inspect battery, storage, network, and device state.
- Open Android settings panels.
- Create automations and scheduled actions.
- Use optional MCP servers.
- Optionally expose selected commands through Termux.
- Optionally connect to Telegram or another remote chat transport.

See [`docs/TOOLS.md`](docs/TOOLS.md) for the initial contracts and Android restrictions.

## What this is not

- Not an Android rewrite from scratch.
- Not a generic system image.
- Not a GrapheneOS port.
- Not a Telegram bot wrapper.
- Not a normal launcher with a chat widget.
- Not an unrestricted root shell exposed to a language model.
- Not a cloud-only assistant.
- Not a claim of Pixel/GrapheneOS-level verified-boot security on an unlocked Samsung device.

## Hardware target

| Item | Target |
|---|---|
| Device | Samsung Galaxy S21 5G |
| Model | SM-G991B |
| Codename | `o1s` |
| SoC | Exynos 2100 |
| Architecture | `arm64-v8a` |
| RAM | 8 GB |
| Initial OS foundation | Proven device-specific LineageOS build for `o1s` |
| Google services | None by default |
| Root | Not required for MVP |

Other S21 variants are out of scope until explicitly ported and tested.

## Implementation defaults

- Kotlin and native Android Views for the launcher/chat hot path.
- `minSdk` 30; target the SDK used by the chosen Android 16 foundation.
- Single ABI: `arm64-v8a`.
- llama.cpp local inference in a separate process.
- Room for conversation/tool audit data; Android Keystore for secrets.
- No WebView for the primary chat UI.
- No analytics or telemetry by default.
- No Debian container in the core runtime.
- Optional remote model through an OpenAI-compatible API.
- Optional MCP client; MCP never bypasses local authorization.
- GitHub Actions builds and tests the APK; model weights are not committed.

## Repository map

| Document | Purpose |
|---|---|
| [`docs/PRODUCT.md`](docs/PRODUCT.md) | Product behavior, UX, setup, and acceptance scenarios |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Modules, processes, inference, storage, and Android integration |
| [`docs/TOOLS.md`](docs/TOOLS.md) | Tool API, initial tools, permissions, and confirmations |
| [`docs/SECURITY.md`](docs/SECURITY.md) | Threat model, trust boundaries, prompt injection, and release security |
| [`docs/ROADMAP.md`](docs/ROADMAP.md) | Atomic implementation phases and definition of done |
| [`docs/S21_BRINGUP.md`](docs/S21_BRINGUP.md) | Verified device history, failed approaches, artifacts, and safe next steps |
| [`docs/HANDOFF.md`](docs/HANDOFF.md) | Instructions for the next implementer |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | Workflow, evidence rules, and review requirements |

## Suggested first milestone

Prove a device-specific Android foundation boots normally on this exact S21, then build and test the native chat launcher on that foundation. Do not begin with another generic GSI experiment.

The implementation sequence is:

1. Baseline Android boot proof.
2. Native chat shell.
3. Local model runtime.
4. Core Android tools.
5. Chat-only launcher hardening.
6. Privileged/custom-ROM integration.
7. Release validation.

## Important warning

The bootloader is unlocked. That makes experimentation possible but removes the stock device's verified-boot guarantee. Do not treat this project as a high-security wallet or primary authentication device until the security limitations in [`docs/SECURITY.md`](docs/SECURITY.md) have been addressed and independently reviewed.

## License

MIT. Third-party models, firmware, vendor blobs, and dependencies retain their own licenses and must be reviewed before redistribution.
