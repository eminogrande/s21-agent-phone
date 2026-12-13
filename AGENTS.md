# S21 release rules

Preserve the working RestlessOS installation. Never assume a connected Android device is the S21. Confirm the intended device and owner profile first and use an explicit serial on every ADB command. Do not commit identifiers, account details, logs, backups, keys or downloads.

For every iteration, including a device-only change:

1. Verify what actually changed. Update README.md with current versions, tests, unresolved issues and the next release link. Record new or changed artifacts, original sources, exact byte counts, SHA-256 and installed/unused status in SOURCES.md. Keep the existing table format for SHA256SUMS.
2. Prepend a CHANGELOG.md section headed `## s21-YYYY.MM.DD.N — Short title` using a fresh sequence number for the day. Note unsuccessful attempts, rollback scope and what still needs a phone confirmation.
3. Run the relevant tests, inspect the full staged diff for private data, and push the signed changes together to main. The release workflow requires a new tag and current README for each push; never move a published tag.
4. Verify the release, its tag target and its documentation downloads. When the app changes, attach only the verified, matching Pocket Agent development APK and compare its downloaded digest to the installed APK. Do not redistribute third-party packages; provide links and checksums instead.
