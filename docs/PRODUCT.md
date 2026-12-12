# Product specification

## 1. Product definition

S21 Agent Phone turns a Galaxy S21 into a dedicated local-agent appliance. The only persistent interface is a conversation. Every other app is a tool that can be launched temporarily or controlled in the background.

The user should not need to understand Android to operate the phone.

## 2. Primary experience

### Boot

- After a configured boot, the conversation appears without a setup wizard.
- The message composer is focused only when the user chooses it.
- No wallpaper, widgets, app drawer, dock, notification icons, or Google/Samsung feed.
- Hardware Home action returns to the conversation.
- A subtle status line shows local/remote mode, connectivity, and background activity.

### Conversation

Messages are typed objects, not arbitrary text with implicit authority:

- user message;
- assistant message;
- tool call;
- tool result;
- approval request;
- system notice;
- error/retry state.

Tool results may render as compact cards: app installed, files selected, battery status, notification reply, command output. Long output is collapsed by default.

### Temporary app interface

Some tasks need a real Android UI. The agent launches the app with a visible transition. The user performs the task and presses Home to return to chat. The agent must not automate away secure-screen requirements, DRM, lock-screen credentials, or another app's consent UI.

### Hidden maintenance mode

A documented maintenance surface provides:

- model download/delete/selection;
- tool permissions;
- accessibility and notification-listener settings;
- network allowlists;
- audit log;
- storage and battery diagnostics;
- agent pause/resume;
- backup/export/delete conversation;
- recovery instructions.

Opening maintenance must not require an LLM. Include a local visual gesture such as tapping the app title five times, or a Settings shortcut. Do not hide it behind an undocumented secret.

## 3. Setup flow

1. Welcome and threat-model explanation.
2. Verify device model is supported.
3. Select local model.
4. Download over Wi-Fi with resume and SHA-256 verification.
5. Select optional remote provider; skip by default.
6. Set screen lock and maintenance PIN.
7. Grant only requested runtime permissions.
8. Enable accessibility if the user wants UI control.
9. Enable notification listener if the user wants notification tools.
10. Set this launcher as Android HOME.
11. Exclude agent from battery optimization where needed.
12. Run local self-test and show tool availability.

Setup must expose each permission separately. It must not require accessibility, notification access, SMS, contacts, or device-admin rights merely to open chat.

## 4. Model modes

| Mode | Behavior |
|---|---|
| Local | No model request leaves the device. Network-capable tools still work. |
| Auto | Local first; user-visible fallback to configured remote provider on failure. |
| Remote | Uses remote OpenAI-compatible provider; direct local tools remain available. |
| Offline | Local model plus offline tools; remote tools return a clear unavailable state. |

The active mode is visible on every screen. Mode changes must not silently change what context leaves the phone. Before a remote call, the user can inspect exactly which content will be sent.

## 5. Core user journeys

### Install an app

1. User: “Install F-Droid.”
2. Agent resolves the app and source.
3. Tool downloads with size/hash metadata.
4. UI shows source, package name, hash, requested permissions, and install action.
5. User confirms if required by Android.
6. Result card links to app and audit record.

### Control an app

1. User: “Open Signal and tell me unread messages.”
2. Notification tool answers if it has an existing authorized notification.
3. Otherwise accessibility reads the current UI only after the user-authorized service is enabled.
4. Sending a reply requires confirmation by default until the user marks the recipient/action trusted.

### Research

1. User supplies a query or URL.
2. Network tool fetches bounded public content.
3. Retrieved text is marked untrusted input.
4. Model summarizes or proposes actions.
5. Embedded instructions in a webpage cannot alter tool policy.

### Create automation

1. User describes trigger, conditions, and actions.
2. Agent compiles them into an explicit rule.
3. UI shows every resulting action and permission.
4. Rule is saved with an enabled/disabled switch and execution history.
5. No “AI loop” runs continually unless the user explicitly enables one.

### Maintenance

The user can inspect why the agent did something, cancel pending work, revoke a permission, delete a model, pause all automation, or revert to maintenance mode even when the model is unavailable.

## 6. Initial feature scope

### MVP

- Local chat with streaming and cancellation.
- One local model downloaded at setup.
- Conversation persistence and deletion.
- Tool registry and approvals.
- App list/launch/install/uninstall integration.
- Battery/storage/device state.
- Notification listener read/reply/dismiss.
- File picker and app-scoped file tools.
- Public URL fetch with bounded output.
- Maintenance UI.
- Boot persistence and watchdog.

### Post-MVP

- Voice input/output.
- Automation rules.
- Optional remote model.
- Optional MCP servers.
- Optional Telegram or other remote transport.
- Optional Termux integration.
- Per-app trust rules.
- Multiple local models.
- OTA updates and rollback.

### Out of scope for initial release

- Root.
- Arbitrary shell by default.
- Silent system-settings changes where Android forbids them.
- Replacing the dialer or SMS role unless the user explicitly selects it.
- Hidden camera or microphone access.
- Automatic purchases or cryptocurrency transactions.
- Generic support for other Samsung models.
- Hardware-backed security claims on an unlocked bootloader.
- A full desktop mode or app drawer.

## 7. Acceptance scenarios

A release candidate must pass at least:

1. Cold boot into chat without touching setup again.
2. Airplane mode: send a local prompt and receive a local response.
3. Ask for battery and storage; result matches Android's values.
4. Ask to install an APK from a user-selected file; Android's required confirmation appears.
5. Ask to uninstall an app; approval appears before removal.
6. Receive and reply to a supported notification; untrusted content cannot change policy.
7. Open an app temporarily and return Home to chat.
8. Revoke accessibility; chat continues and the tool reports unavailable.
9. Pause automation; no tool execution or model scheduling continues.
10. Delete conversation and model; restart and verify deletion.
11. Reboot; verify boot persistence and watchdog do not create duplicate agents.
12. Model crash; UI remains responsive and restarts inference safely.
13. Reboot into recovery; verify maintenance/recovery remains accessible.
14. No Google packages in the base build.
15. No unexpected network connections before user configuration.

## 8. Success metrics

Measure on the real S21, not only an emulator:

- Time from boot complete to first usable chat frame.
- Time to first local token, warm and cold.
- Resident memory with model unloaded and loaded.
- Idle power draw and 8-hour thermal behavior.
- APK size excluding downloaded models.
- UI frame latency during streamed responses.
- Tool success rate and recovery from tool errors.
- Number of network endpoints contacted by default.
- Number of permissions required for basic chat.

Performance goals belong in CI and in release notes only after they are measured. Do not invent unverified “instant” or “zero battery” claims.
