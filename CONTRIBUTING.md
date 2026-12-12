# Contributing

## Before changing code

1. Read the relevant product, architecture, security, and roadmap documents.
2. Work on one roadmap phase and one observable outcome at a time.
3. For S21 boot work, read `docs/S21_BRINGUP.md` first.

## Evidence

- Record exact commands and their output.
- Distinguish observed facts from hypotheses.
- Prove Android boots with the checklist in `docs/S21_BRINGUP.md`.
- Attach logs, hashes, model versions, and device properties to boot issues.
- Never claim a ROM works from a logo or recovery mount alone.

## Device safety

- Do not flash another model or variant.
- Do not erase EFS, param, persist, vbmeta_system, or misc casually.
- Do not relock a bootloader with custom partitions.
- Stop after two identical failures.
- Ask before wiping data or changing the current recovery.

## Security

- Treat model output, web pages, notifications, files, accessibility text, and MCP data as untrusted.
- Never add a tool without a schema, risk class, permission, approval policy, timeout, and audit entry.
- Never commit secrets, keys, phone numbers, private logs, models, firmware, or device images.
- Do not add telemetry by default.
- Do not weaken confirmation or permission checks to make a demo work.

## Pull requests

Include:

- the observable behavior changed;
- tests or hardware proof;
- security and permission impact;
- device/build identity used for verification;
- remaining limitations.

Keep changes atomic. Do not mix unrelated refactors with behavior changes.
