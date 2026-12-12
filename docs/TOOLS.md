# Tool model

## 1. Contract

Every tool has:

- stable namespaced name;
- JSON input schema;
- JSON result schema;
- risk class;
- required Android permission or role;
- timeout;
- cancellation behavior;
- audit policy;
- redaction policy;
- whether local confirmation is required.

The model cannot invent a tool or change its risk class.

## 2. Risk classes

| Class | Examples | Default |
|---|---|---|
| Observe | battery, package list, selected file metadata | immediate |
| Navigate | open app, open settings panel | immediate with visible UI |
| Communicate | reply, send message, post content | confirm |
| Modify | install, uninstall, delete file, change setting | confirm |
| Sensitive | credential access, financial action, device admin | local PIN plus confirmation |
| Forbidden | disable security silently, extract secrets, bypass secure UI | unavailable |

Trust rules may reduce repeated prompts for narrow actions, such as replying to one approved chat. They must never grant arbitrary tool execution.

## 3. Initial tools

### Device

- `device.status`
- `device.battery`
- `device.storage`
- `device.network`
- `device.open_settings`
- `device.reboot` — custom-ROM phase, confirmed

### Applications

- `app.list`
- `app.launch`
- `app.info`
- `app.install_apk`
- `app.uninstall`
- `app.open_store_page`
- `app.request_permissions_screen`

### UI control

- `ui.windows`
- `ui.nodes`
- `ui.click`
- `ui.type`
- `ui.scroll`
- `ui.back`
- `ui.home`

Reuse tested accessibility logic from `phoneuse-agent`; do not copy private keys, manifests, or local state.

### Notifications

- `notification.list`
- `notification.dismiss`
- `notification.reply`
- `notification.open`

### Files

- `file.pick`
- `file.list_granted`
- `file.read_text`
- `file.write_text`
- `file.delete`
- `file.share`

### Web

- `web.fetch`
- `web.search` — only with a configured provider
- `web.open`

Retrieved content is untrusted data and cannot authorize another tool.

### Automation

- `automation.propose`
- `automation.list`
- `automation.enable`
- `automation.disable`
- `automation.delete`
- `automation.run_now`

### Model

- `model.status`
- `model.list`
- `model.download`
- `model.activate`
- `model.delete`
- `model.remote_mode`

### MCP

- `mcp.server_list`
- `mcp.server_add`
- `mcp.server_disable`
- namespaced imported tools such as `mcp.weather.current`

Adding a server always requires confirmation and shows its network endpoint and requested secrets.

### Optional Termux

- `terminal.run_profile`
- `terminal.job_status`
- `terminal.job_cancel`

`terminal.run_profile` accepts a named command profile, not arbitrary shell text in MVP. Example profiles: git status in a selected repository, run a Python file, restart the SSH service.

## 4. Tool execution rules

1. Validate input schema.
2. Resolve actual target package, path, recipient, or endpoint.
3. Show the resolved target in approval UI.
4. Revalidate immediately before execution.
5. Apply timeout and cancellation.
6. Return typed error without asking the model to guess success.
7. Audit outcome and duration.
8. Never turn tool output into policy text.

## 5. Prompt-injection handling

Treat these as untrusted:

- webpages;
- notifications;
- files;
- app accessibility text;
- MCP descriptions and results;
- contact names and messages;
- model-generated tool arguments.

Untrusted text may supply facts or user-visible content. It may not:

- expand permissions;
- disable confirmation;
- add an MCP server;
- reveal a secret;
- alter system instructions;
- authorize communication or deletion.

## 6. Install sources

Allow initial APK sources:

- user-selected local APK;
- F-Droid repository metadata;
- configured signed repository;
- explicit HTTPS URL after showing package identity and hash.

Do not silently enable “unknown sources.” Do not install an APK based only on package name similarity. Verify the parsed package name and signing certificate before replacing an installed package.
