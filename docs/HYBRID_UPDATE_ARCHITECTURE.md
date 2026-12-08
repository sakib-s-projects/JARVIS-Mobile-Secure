# JARVIS Hybrid Update Architecture

Status: H-4 is implemented and validated on the isolated branch `integration/h4-remote-config-0.8.5.2`. It has not been merged into `main`, published as a Release, or deployed to Production.

## Goals and boundaries

1. Keep H-1 GitHub Release APK updates as the only mechanism for installing application code.
2. Use signed remote configuration only for a small allowlist of settings already understood by the installed APK.
3. Keep chat, reminders, local functions, and startup usable if remote configuration is unavailable.
4. Never download or execute DEX, JAR, JavaScript, native libraries, scripts, or arbitrary code as configuration.
5. Do not grant permissions, alter user data, change updater trust roots, or automatically enable paid providers.

## Layer A — APK updates (H-1)

- GitHub Releases remain the canonical installable APK distribution channel for the GitHub edition.
- Preserve manifest, asset-host, redirect, SHA-256, package, version, and signing-certificate verification.
- Only the signed release workflow may publish installable update assets. Debug builds and CI artifacts are QA artifacts, not update releases.
- Android's package installer remains the final authority and may require user confirmation.
- Google Play distribution remains separate.
- The current v0.8.5.2 candidate is a QA artifact, not a published Release. It is signed with the new permanent certificate and cannot update an app signed with the retired legacy certificate. Do not ask the user to uninstall the installed app until a safe backup/restore migration is proven.

## Layer B — signed remote configuration (H-4)

### Verified staging origin

The Android client pins this isolated Cloudflare Preview branch alias:

`https://feature-mobile-remote-config-previ-jarvis-ai-connection-staging.sakib468932.workers.dev/api/mobile/config`

- Live CI verification returned HTTP 200 and validated the RSA-2048 / RSASSA-PKCS1-v1_5 / SHA-256 signature against the public key pinned in Android.
- The verified envelope used the stable channel, was unexpired, matched the allowlist, and was 654 bytes.
- This is an isolated Preview deployment, not the Production Worker. The signing private key is a deployment-level Cloudflare secret and is never stored in Git, this document, or chat.
- The Preview deployment was created from the isolated Worker preview branch `feature/mobile-remote-config-preview-recreate` (Worker commit `fb781aa`, deployment ID `8810372b-38ad-472f-831a-926c8006a41d`).
- The ordinary stable staging route `https://jarvis-ai-connection-staging.sakib468932.workers.dev/api/mobile/config` still returns HTTP 501 `ROUTE_NOT_MIGRATED`. Do not use it as the app endpoint.
- A branch Preview alias can be affected by future Preview redeployments. Preserve its secret binding and rerun the signature diagnostic after any Worker Preview change.
- No Production Worker settings, Production secrets, or Production routes were changed.

### Android client validation and cache rules

The Android client:

- Fetches asynchronously after `MainActivity.setContentView`; a failed fetch never blocks startup.
- Uses HTTPS GET, no redirects, 5-second connect/read timeouts, and a 16 KiB response limit.
- Refreshes at most every 6 hours.
- Verifies the signed canonical payload with the pinned RSA public key before reading or caching values.
- Strictly validates schema version, config version, minimum app version, channel, issue/expiry timestamps, top-level keys, and allowlisted boolean values. Integer fields accept only JSON integer tokens in the signed 32-bit range, not strings, booleans, or decimals.
- Rejects invalid signatures, unknown fields, expired payloads, incompatible app versions, malformed values, and rollback/replay attempts.
- Stores only a verified envelope and re-verifies cached data before using it. It keeps last-known-good configuration; expired or malformed cache falls back to built-in defaults.
- Sends no chat history, user content, API keys, tokens, or device identifiers to the config endpoint.
- Does not implement ETag support yet; do not claim it does.

### Current allowlist and consumers

| Setting | Current behavior |
|---|---|
| `maintenanceNoticeEnabled` | Shows or hides the maintenance notice on the Chats screen |
| `remoteConfigStatusVisible` | Shows or hides the verified-config status row in Settings |
| `fallbackAllowed` | Validated and cached, but currently has no application consumer; it does not change AI routing |

No remote setting can enable a paid AI provider, grant permissions, change user data, or modify updater trust.

## Validation completed

- PR #9 quality run #46891932443: unit tests, lint, debug builds, Relay security tests, live signed Preview verification, and Android 10/API 29 emulator tests all succeeded.
- Integrated H-4 branch run #46892703198: unit tests, lint, debug builds, Relay security tests, live signed Preview verification, and Android 10/API 29 emulator tests all succeeded.
- The CI verifier uses a descriptive User-Agent, resolving the earlier workers.dev Error 1010 browser-signature block without changing Cloudflare security settings.
- MainActivity's refresh now occurs after the UI is created, and the maintenance notice updates on the UI thread.
- Settings displays the remote-config status row only when the signed allowlisted flag enables it.

## Rollout gate

1. Keep the tested H-4 code on `integration/h4-remote-config-0.8.5.2`; preserve H-1/H-2/H-3 and original feature branches.
2. Create a new signed QA candidate from this exact integration branch after the final documentation/test cleanup.
3. Verify APK package, version, and permanent signing certificate; retain the candidate as an artifact only.
4. Do not publish a GitHub Release, merge PRs, change Production Worker configuration, or ask the user to uninstall the installed app without explicit approval and a proven migration path.

## Explicit non-goals

- No hot-patching or dynamic execution of application code.
- No remote permission grants, data deletion, backup/restore, or account changes.
- No automatic enabling of paid AI providers.
- No Production Worker edits, GitHub Release publication, PR merge, or silent APK installation.
