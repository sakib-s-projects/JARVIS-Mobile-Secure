# JARVIS Hybrid Update Architecture

Status: design and implementation boundary, not a production rollout.

## Goals

1. Make the existing H-1 updater the only mechanism for installing Android application code.
2. Use the existing signed GitHub Release pipeline for installable APK updates.
3. Add a narrowly scoped remote-configuration channel for settings that the installed app already knows how to consume.
4. Keep the app usable when the network or configuration service is unavailable.
5. Never download or execute DEX, JAR, JavaScript, native libraries, scripts, or arbitrary code as a "configuration update".

## Current verified repository behavior

- `OrbitUpdater` already discovers published GitHub Releases, downloads the release manifest and APK, enforces an allowlist of GitHub asset hosts and at most five redirects, and validates APK SHA-256 and the pinned signing-certificate SHA-256 before handing the APK to Android's installer.
- `.github/workflows/release.yml` builds signed release APKs, checks package/version/signing identity, and publishes release assets. It requires the existing release-keystore GitHub Actions secrets.
- `.github/workflows/build-apk.yml` is a debug-build workflow. Its Actions artifact is for QA and is not a published, signed GitHub Release. It is not a valid H-1 update source.
- The currently installed debug APK may not be updatable in place by the release-signed APK: Android requires the installed and incoming APK signing identities to match. If the installed build is debug-signed, a one-time uninstall/reinstall (after exporting any needed app data) may be required before H-1 signed updates can be used. Never ask the user to uninstall until the release signer and backup/restore path are verified.

## Layer A — APK updates (H-1)

- Keep GitHub Releases as the canonical APK distribution channel for the GitHub edition.
- Keep the existing updater's strict manifest, asset-host, redirect, SHA-256, certificate, package, and version checks. Do not weaken or bypass any check.
- Only the signed release workflow may publish installable update assets. A successful debug build or CI artifact must never be represented as a published update.
- Android's package installer remains the final installation authority. The app must explain when the user needs to confirm installation; no silent installation is promised.
- Keep Google Play distribution separate: Play edition continues to receive updates from Google Play and must not use GitHub self-update.

## Layer B — Remote configuration (no APK for supported values)

The existing Cloudflare staging Worker is the intended configuration origin, but the mobile configuration endpoint is not yet present in the deployed Worker contract. Do not point the app at a guessed endpoint or claim this layer is live until the Worker route and client are both implemented and tested.

Proposed endpoint: `GET /api/mobile/config` on the staging Worker first. Production must remain untouched until staging verification and explicit approval.

Proposed response envelope:

```json
{
  "schemaVersion": 1,
  "configVersion": 1,
  "issuedAt": "2026-11-29T00:00:00Z",
  "expiresAt": "2026-12-06T00:00:00Z",
  "minimumAppVersionCode": 0,
  "channel": "stable",
  "config": {
    "featureFlags": {},
    "routingPolicy": {}
  },
  "signature": "<base64 Ed25519 signature over canonical payload>"
}
```

The final schema must only include values already supported by app code. No remote switch may silently enable a paid provider, alter user data, grant permissions, bypass consent, or change updater trust roots.

### Client validation and cache rules

- Embed only the public verification key in the app; keep the signing private key outside the app (Worker secret / controlled publishing environment).
- Canonicalize and verify the signed payload before reading any config value.
- Reject unknown schema versions, invalid signatures, malformed values, unsupported channels, expired payloads, and incompatible minimum-version constraints.
- Enforce a strict allowlist, value bounds, and explicit opt-in for any potentially metered provider. Remote config cannot turn on xAI/Grok or any paid provider automatically.
- Persist only a fully verified config atomically. Keep the last-known-good config and its expiry metadata.
- On network failure, use the last-known-good, still-valid cached config; otherwise use safe built-in defaults. Config fetch failure must never block chat, reminders, local time/date, or app startup.
- Use bounded response size, short connect/read timeouts, HTTPS only, no redirects unless separately reviewed, and a modest refresh interval with ETag support.
- Do not send chat history, user content, API keys, tokens, or device identifiers to the config endpoint.

## Staging rollout sequence

1. Preserve and test the existing H-1 release pipeline and updater; no signing or allowlist changes.
2. Implement the Worker route on the staging Worker only, backed by a durable, authenticated configuration source. Do not create paid infrastructure without checking the existing account/resources and costs.
3. Add the Android client, strict signature verification, safe defaults, last-known-good cache, and unit tests.
4. Verify staging endpoint responses, tampering, expired payloads, unknown keys, offline cache behavior, and that paid-provider flags remain disabled by default.
5. Run Android 10/API 29 tests and a signed release-candidate update test. Verify same signing certificate and package before any install.
6. Only after all tests pass, present the staging results and obtain explicit approval before production rollout or release publication.

## Explicit non-goals

- No hot-patching or dynamic execution of application code.
- No remote permission grants, data deletion, backup/restore, or account changes.
- No automatic enabling of paid AI providers.
- No production Worker edits, GitHub Release publication, PR merge, or silent APK installation as part of this design document.
