# Architecture

## 1. Foundation

Build the product as a native Android application first, on a proven device-specific `o1s` LineageOS foundation. Only after the product works should it be integrated into a reproducible custom ROM build.

This separates two failure domains:

1. S21 kernel, firmware, modem, camera, recovery, and boot image.
2. Agent launcher, model runtime, tools, and UX.

A generic GSI couples both and makes failures hard to diagnose. Do not use one for the main implementation path.

## 2. Android modules

Suggested Gradle layout:

```text
app/                  HOME activity, chat UI, maintenance UI
agent-core/           conversation state, planner loop, policy engine
tool-api/             tool schemas, validation, results, approvals
tools-android/        package, intent, notification, file, device tools
control-service/      accessibility and notification listener services
model-api/            model interface, message format, token streaming
model-llama/          llama.cpp JNI/process adapter
mcp-client/           optional MCP transport and capability adapter
storage/              Room database, model registry, audit log
benchmark/            macrobenchmarks and cold-start measurements
```

Keep stable interfaces between modules. Do not create a general plugin system before the built-in tools work.

## 3. Processes

Use at least two processes:

- UI + agent service process.
- Local inference process.

A model crash or out-of-memory event must not kill the HOME activity. Bind with Android IPC. Apply memory pressure controls and unload the model when configured idle conditions are met.

Accessibility may run in its own service process if testing shows it improves reliability.

## 4. Local inference

### Runtime

Use llama.cpp through a narrow adapter. Prefer its maintained Android bindings or a minimal JNI wrapper; do not reimplement inference.

### Model selection

Start with one small instruction-following model:

- 1B to 3B parameters;
- GGUF Q4 quantization;
- tool-call or constrained JSON competence;
- permissive redistribution license;
- context small enough for S21 RAM and thermal budget.

The repository must not pin a model before benchmark results exist. Compare at least two candidates on:

- time to first token;
- tokens per second;
- peak RSS;
- tool-selection accuracy;
- idle/unload behavior;
- model license.

### Context

Keep context bounded. Store full conversation locally, but send only:

- system policy;
- recent messages;
- compressed task state;
- relevant tool schemas;
- selected local memory.

Never expose every installed tool schema on every turn.

### Structured output

The model proposes a typed object:

```json
{
  "kind": "tool_call",
  "tool": "app.launch",
  "arguments": { "package": "org.fdroid.fdroid" }
}
```

Validate against a local schema before policy evaluation. Invalid output becomes a model error, not shell text.

## 5. Agent loop

Keep the loop small:

1. Receive user message.
2. Select relevant tools.
3. Run local inference.
4. Parse text or one proposed tool call.
5. Validate and classify risk.
6. Request confirmation when required.
7. Execute with timeout and cancellation.
8. Feed a bounded result back to the model.
9. Stop after a configured maximum number of tool rounds.

No recursive autonomous loop by default. Every run has a step budget and a visible cancel action.

## 6. Android integration

### HOME

Declare the main activity with the HOME and DEFAULT categories. Do not disable the system settings package or recovery path during MVP. Kiosk hardening comes only after maintenance recovery is proven.

### Foreground service

Long-running agent or automation work uses an explicit foreground service with an honest notification. Do not abuse invisible services or accessibility to evade Android background limits.

### Package management

Unprivileged MVP:

- list packages through allowed PackageManager visibility;
- launch activities through intents;
- install via PackageInstaller with system confirmation;
- uninstall via ACTION_DELETE with system confirmation.

Custom-ROM phase:

A narrowly scoped privileged service may hold install/delete permissions. The model still calls the same policy-gated API. Do not give the app a general root shell.

### Accessibility

Reuse patterns from `phoneuse-agent`, but move the stable control API into this repository. Accessibility is optional and user-visible. The service should expose structured windows/nodes, not screenshots by default.

### Notifications

Notification listener exposes normalized fields. Redact sensitive values before remote model calls. Replies are typed actions with recipient/app context and default confirmation.

### Files

Use Storage Access Framework and app-scoped storage first. A custom-ROM build may expose a privileged file broker, but paths and operations remain allowlisted and audited.

## 7. MCP

MCP is an optional tool source, not a second authority system.

For each server:

- configured locally;
- explicit transport and endpoint;
- tool schemas imported with a namespace;
- local policy applied before every call;
- network and secret scope shown to user;
- bounded output and timeout;
- disabled by default after repeated failure.

Do not auto-install arbitrary MCP packages from a model response. Installation itself is a confirmed tool action.

## 8. Optional Linux layer

Termux is an extension for developers and advanced tasks:

- SSH on an explicit port with keys only;
- Termux:Boot for selected scripts;
- optional Debian proot for incompatible tools;
- `termux-wake-lock` only while required;
- no unrestricted bridge from the language model to Termux shell.

The core chat and model must work when Termux is absent.

## 9. Storage

- Room database for messages, tool calls, approvals, and automation state.
- Android Keystore for wrapping provider and MCP secrets.
- Model files under app-managed storage with hashes and provenance.
- Per-record retention and delete-all support.
- Audit log stores action metadata, not secret values or full notification bodies by default.

## 10. Updates

MVP uses signed APK releases. The custom-ROM phase requires:

- reproducible or documented builds;
- project-owned signing keys kept offline;
- signed OTA metadata;
- rollback path;
- separate model and app update channels;
- no unsigned in-app code loading.

## 11. Performance

- Avoid Compose until measured. Native Views are the default for the streaming chat hot path.
- Keep one active model instance maximum.
- Batch database writes.
- Stream tokens in bounded UI updates.
- Do not wake the model for notifications until a rule requires it.
- Prefer event-driven Android callbacks over polling.
- Profile on S21 hardware with Perfetto and Android benchmarks.
