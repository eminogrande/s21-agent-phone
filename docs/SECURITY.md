# Security model

## 1. Security statement

This project improves privacy and minimizes software, but an unlocked Galaxy S21 cannot provide the verified-boot guarantees of a supported locked device running a security-hardened OS. Do not market it as GrapheneOS-equivalent.

## 2. Assets

- user messages and memories;
- model/provider credentials;
- MCP credentials;
- notification contents;
- contacts and communications;
- files granted to the agent;
- Android permissions and accessibility authority;
- app installation authority;
- local model files and prompts;
- audit history.

## 3. Trust boundaries

- user versus model;
- model versus policy engine;
- policy engine versus tools;
- app process versus inference process;
- local device versus remote model;
- agent versus accessibility service;
- built-in tools versus MCP servers;
- Android user space versus unlocked bootloader/recovery.

The model is never trusted to enforce security policy.

## 4. Primary threats

### Prompt injection

Untrusted text can instruct the model to disclose information or call tools. Mitigate with typed provenance, policy outside the prompt, confirmation, and data-flow restrictions.

### Over-privileged agent

Accessibility, notification access, and package management together can control most of a phone. Keep each optional, auditable, revocable, and isolated behind typed APIs.

### Remote takeover

Remote chat transports must not become root-equivalent command channels. Use end-to-end authentication, explicit identities, replay protection, rate limits, and restricted tool scopes. Remote requests cannot approve local-PIN actions.

### Model supply chain

Models are executable data consumed by native code. Download from explicit sources, verify hashes, track license/provenance, and keep the inference runtime patched.

### APK and MCP supply chain

Show package identity and signing certificate. Pin or verify repository metadata. MCP servers receive only configured secrets and capabilities; server descriptions are untrusted.

### Persistence abuse

Always-on service must be visible and pausable. No hidden microphone, camera, or location collection. No background tool calls after pause.

### Unlocked bootloader

A person with physical access can modify software. Display this limitation in setup. Encrypt user data with a strong lock credential. Do not store high-value wallet seeds or primary recovery secrets until a stronger boot trust design exists.

## 5. Authorization

The policy engine decides from:

- authenticated local user state;
- tool risk class;
- resolved resource;
- source of request;
- user trust rule;
- current lock state;
- local versus remote model mode.

The prompt cannot override the policy engine.

Sensitive actions require the user to unlock the phone and confirm locally. The model receives only success, cancellation, or error—not the credential.

## 6. Secrets

- Wrap secrets with Android Keystore.
- Never place secrets in prompts, logs, notifications, Git repositories, or MCP schemas.
- Redact before remote model calls.
- Support per-provider deletion and full reset.
- Avoid backup unless the user explicitly exports encrypted state.

## 7. Network

Default release must document every expected endpoint. Before configuration:

- no analytics;
- no crash upload;
- no model request;
- no MCP connection;
- no Google or Samsung service dependency.

A local network log in maintenance mode shows recent destinations by tool/provider.

## 8. Audit

Record:

- tool name;
- resolved target identifier;
- request source;
- approval result;
- start/end time;
- outcome/error class.

Do not store complete message bodies, notification contents, tokens, or file contents merely for audit.

## 9. Recovery

- Maintenance mode works with the model disabled.
- Safe mode disables automations and remote transports.
- Recovery/flash artifacts are kept outside Git.
- An install runbook contains model/firmware checks, exact hashes, and rollback steps.
- Never relock the bootloader with unsigned custom partitions.

## 10. Security release gate

Before calling a build secure or production-ready:

- threat-model review independent of the implementer;
- permission and exported-component audit;
- prompt-injection tests across web, notifications, files, accessibility, and MCP;
- no-secret-in-log tests;
- APK signature and update verification;
- dependency and native-runtime review;
- physical-device verification after reboot;
- documented remaining unlocked-bootloader risk.
