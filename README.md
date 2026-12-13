# S21 Agent Phone

> **[Pocket Agent prototype](app/README.md)** · optional Android Home app, not firmware. Keep the working RestlessOS installation. The broader feature list below is a proposal.

Turn a Samsung Galaxy S21 into a personal agent phone.

The phone has one main interface: **a chat**.

The goal is to leave it at home as an always-on agent or carry it as an everyday phone. When you pick it up, you talk to the same agent on the screen. Future tools could install apps, work with files, receive messages, browse, automate tasks, and connect to other services.

No Samsung interface. No Google requirement. No app drawer as the primary experience. No complicated agent framework. No artificial refusal or policy layer added by this project.

The owner asks. The agent tries to do it. If Android itself requires a tap, permission, password, or confirmation, the phone shows it.

## The idea

```text
┌──────────────────────────────────┐
│                                  │
│          Agent chat              │
│                                  │
│  You: Install Signal             │
│                                  │
│  Agent: Done. Open it?           │
│                                  │
│  You: Research this company      │
│                                  │
│  Agent: Working...               │
│                                  │
│  ┌────────────────────────────┐  │
│  │ Ask anything...            │  │
│  └────────────────────────────┘  │
└──────────────────────────────────┘
```

The chat is the launcher, assistant, command line, and control surface.

The user should not need to think about apps, settings, files, terminals, models, MCP, or Android internals. Those are tools behind the conversation.

## Two ways to use it

### Carry it

Use it like a normal phone, but the home screen is the agent.

Ask it to:

- install or remove an app;
- open and operate an app;
- write or reply to a message;
- find a file;
- take a note;
- research something;
- change a phone setting;
- create an automation;
- run a local script;
- connect to an MCP server;
- show any temporary app screen when needed.

Pressing Home always returns to the chat.

### Leave it at home

Keep it plugged in and online as an always-on personal agent.

Reach it through the same local chat, SSH, Telegram, WhatsApp, or another small remote transport. It can run scheduled tasks, react to messages, use phone apps, and expose selected tools.

Local and remote conversations should reach the same agent state.

## What to build

Keep the first version small:

1. A bootable, minimal Android base for the S21 `SM-G991B / o1s`.
2. One native Android chat app that is also the HOME launcher.
3. One small local model running through llama.cpp.
4. A tiny agent loop that can answer or call a tool.
5. A handful of useful phone tools.
6. Optional remote access.

That is enough.

Do not start by building a new Android operating system from zero. First make the experience work as an app on a proven device-specific Android build. Only package it as a custom ROM after the product works.

## Suggested minimal stack

These are suggestions, not permanent architecture decisions.

| Part | First suggestion |
|---|---|
| Android base | Existing RestlessOS installation on `o1s` |
| Main interface | Native Android views in Java |
| Local model | Small 1B–3B GGUF model |
| Inference | llama.cpp, arm64 |
| Agent | Small loop: message → model → optional tool → result |
| Phone control | Android APIs first, accessibility when needed |
| Storage | Simple local conversation and settings database |
| Remote access | Optional Telegram, WhatsApp, SSH, or small HTTP bridge |
| Extra tools | Optional MCP client and Termux |

Use something else if it is simpler and works better.

## How open the agent should be

This is an owner-operated personal device.

The project should not add a second moral, policy, or refusal system between the owner and the model. Do not build a bureaucracy of risk classes, approval engines, policy documents, or speculative safeguards.

Keep behavior direct:

- ordinary requests run;
- Android-required confirmations remain visible;
- destructive requests can ask one clear confirmation;
- passwords and device unlock stay in Android's normal secure UI;
- everything else should remain simple and owner-controlled.

The local model can be replaced. The tools can be replaced. Remote providers are optional. The user owns the phone, data, configuration, and agent.

## First tools

Start with only the tools needed to prove the idea:

- list, launch, install, and uninstall apps;
- read and reply to notifications;
- open Android settings;
- read and write user-selected files;
- fetch a webpage;
- show battery, storage, and network state;
- control an app through accessibility;
- run a small named script or Termux command;
- connect to one MCP server.

Add tools only when a real use requires them.

## Local model

Do not choose a model on paper.

Test two or three small models on the real S21. Pick the one that feels best for:

- response quality;
- tool use;
- speed;
- memory;
- heat;
- battery.

The phone should still support an optional remote model when the local model is not good enough. Local remains the default idea, not a dogma.

## Minimal interface

The normal interface should contain only:

- conversation history;
- text input;
- optional voice button;
- compact tool progress/results;
- a small connection/model indicator;
- a simple settings screen.

No dashboard. No complex workflow builder. No developer console in the main UI. Advanced tools can stay behind chat commands or a small settings page.

## Existing work to reuse

Two existing projects already prove useful parts:

- [`eminogrande/nuri-phone-hermes`](https://github.com/eminogrande/nuri-phone-hermes) — always-on phone agent, messaging bridges, Termux boot, watchdogs.
- [`eminogrande/phoneuse-agent`](https://github.com/eminogrande/phoneuse-agent) — Android accessibility control, ADB bootstrap, Termux SSH, phone farm.

Reuse working code and lessons. Do not bring their full architecture into this project unless it is actually needed.

## RestlessOS on the Galaxy S21 — first boot, 2026-12-13

**Keep the working system.** The owner saw RestlessOS start on a Galaxy S21 5G (SM-G991B, Exynos 2100, `o1s`, bootloader build G991BXXSJHZC2). This is one observation, not a reproducible installation guide. RestlessOS is an unofficial GSI, not an official GrapheneOS port.

- **Already installed:** [RestlessOS ARM64 AB 17.0.0-202611021750](https://github.com/cawilliamson/treble_restlessos/releases/tag/17.0.0-202611021750), standard image, not the EROFS variant. The retained archive matched the release digest. Earlier attempts mounted the system but returned to OrangeFox R12.0. OrangeFox reported failures mounting both `/data` and `/metadata`.
- **What changed:** after backing up the existing images, we replaced only the recovery partition with the [o1s Lineage recovery dated October 6](https://github.com/Macktherealonereally/Exynos-LineageOS-Mack-ROM/releases/tag/lineage-23.2-20261006) and verified its readback. The owner performed a factory reset there. **No LineageOS system package was installed.** We did not replace the kernel, vendor image, or system in this attempt.
- **Likely explanation, not a proven cause:** the reset may have recreated usable storage and encryption metadata. Both recovery configurations map `/data` to F2FS and use an encryption key directory under `/metadata`. The Lineage recovery configuration also marks `/data` as formattable; the earlier OrangeFox configuration did not. This alone does not establish what the reset did. Changing recovery, resetting and rebooting were not isolated experiments. The reported boot without a new boot image weakens the earlier boot-header rejection theory.
- **Next evidence:** confirm Android's running build and kernel, then test a normal reboot and Wi-Fi, charging, USB, touch, cameras, microphone and audio. Do not repeat a reset to test the theory. A factory reset is destructive.

### Contributing upstream

Offer the [RestlessOS maintainers](https://github.com/cawilliamson/treble_restlessos) a short device compatibility report with the exact build, recovery, known failures and a tested/not-tested list. Start in their [support group](https://t.me/restlessos); file a bug only for an observed, reproducible problem. Do not post device identifiers, raw logs or backup images. No report has been submitted on the owner's behalf.

## Build order

### 1. Preserve the existing base

Test Pocket Agent as a normal app first. Changing the default Home app is optional and reversible. No recovery changes are needed.

### 2. Build the chat launcher

Create a native chat app. Set it as HOME. Make Home always return to chat.

### 3. Run a small local model

Integrate llama.cpp, download one model, and stream a response offline.

### 4. Add a tiny tool loop

Let the model return either text or one tool call. Execute it and return the result.

### 5. Add useful tools

Install apps, operate Android, read notifications, work with files, and connect one MCP.

### 6. Make it always on

Start after boot, survive model crashes, avoid duplicate processes, and support optional remote chat.

### 7. Package it

Publish a repeatable app installation that leaves RestlessOS intact.

## First proof

The first meaningful demo is:

1. S21 boots into the chat.
2. Wi-Fi is connected.
3. The phone is in airplane mode except Wi-Fi.
4. User asks: “What can you do?”
5. Local model answers.
6. User asks: “Show my battery.”
7. Agent calls the battery tool and answers.
8. User asks: “Install F-Droid.”
9. Android shows its normal install confirmation.
10. Home returns to chat.
11. Phone reboots and returns to the same chat.

If this works, the product exists. Everything else can follow from actual use.

## Repository state

The [app](app/README.md) is the first slice. Its host inference test is not proof of S21 performance or a completed device trial. It does not yet implement remote messaging, voice, autonomous tools, or a system installer.

## License

MIT. Models, Android source, vendor blobs, and third-party tools keep their own licenses.
