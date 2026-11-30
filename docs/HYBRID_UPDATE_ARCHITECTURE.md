# JARVIS Hybrid Update Architecture

Status: design baseline. This document does not mean remote configuration is live or that a release has been published.

## Goals

1. Use the existing H-1 updater as the only mechanism for installing Android application code.
2. Use the signed GitHub Release pipeline for installable APK updates.
3. Add a narrowly scoped remote-configuration channel for settings already supported by installed app code.
4. Keep the app usable when the network or configuration service is unavailable.
5. Never download or execute DEX, JAR, JavaScript, native libraries, scripts, or arbitrary code as a configuration update.

## Current verified behavior

- `OrbitUpdater` discovers published GitHub Releases, downloads the release manifest and APK, enforces an allowlist of GitHub asset hosts and at most five redirects, and validates APK SHA-256 and the pinned signing-certificate SHA-256 before handing the APK to Android's installer.
- `.github/workflows/release.yml` builds signed release APKs, checks package/version/signing identity, and publishes release assets. It requires the existing release-keystore GitHub Actions secrets.
- `.github/workflows/build-apk.yml` is a debug-build workflow. Its Actions artifact is for QA and is not a published, signed GitHub Release. It is not a valid H-1 update source.
- A debug-signed installation may not accept an update signed with the release key. Android requires the installed and incoming APK signing identities to match. If the current installation is debug-signed, a one-time migration to the release-signed edition may require a controlled reinstall after backup/restore and signer verification. Do not uninstall until this is proven safe.
- Android's package installer remains the final installation authority; user confirmation may be required. Silent installation is not promised.
- Google Play edition remains updated by Google Play and must not use GitHub self-update.

## Layer A — APK updates (H-1)

- Keep GitHub Releases as the canonical APK distribution channel for the GitHub edition.
- Preserve strict manifest, asset-host, redirect, SHA-256, certificate, package, and version checks. Do not weaken or bypass any check.
- Only the signed release workflow may publish installable update assets. A successful debug build or CI artifact must never be represented as a published update.
- Keep Play distribution separate.

## Layer B — Remote configuration

The existing Cloudflare staging Worker is the intended configuration origin, but the mobile configuration endpoint is not yet part of the verified deployed contract. Do not point the app at a guessed endpoint or claim this layer is live until both Worker route and client are implemented and tested.

Proposed staging endpoint: `GET /api/mobile/config`. Production must remain untouched until staging verification and explicit approval.

Proposed response envelope (RSA-2048, RSASSA-PKCS1-v1_5 with SHA-256; the signature is Base64-encoded over the canonical payload):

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
  "signature": "<base64 RSA/SHA-256 signature over canonical payload>"
}
```

Only settings already supported by the installed app may be remotely changed. Remote configuration must not enable a paid provider, alter user data, grant permissions, bypass consent, or change updater trust roots.

### Client validation and cache rules

**Implementation status:** the current Android client fetches, verifies, and caches the signed envelope, but the allowlisted values are not yet connected to user-visible app behavior. Until a separately reviewed consumer is added and tested, this is transport/cache groundwork only—not a live feature-control system.

- Embed only the RSA public verification key in the app; keep the matching PKCS#8 signing private key outside the app in a controlled publishing environment. The Worker and Android client must use RSA PKCS#1 v1.5 with SHA-256 over the same canonical JSON bytes.
- Canonicalize and verify the signed payload before consuming any value.
- Reject unknown schema versions, invalid signatures, malformed values, unsupported channels, expired payloads, and incompatible minimum-version constraints.
- Enforce a strict allowlist and value bounds. Any metered provider remains explicitly opt-in; remote config cannot turn on xAI/Grok or any paid provider automatically.
- Persist only a fully verified config atomically. Keep last-known-good config and expiry metadata.
- On network failure, use the last-known-good, still-valid cached config; otherwise use safe built-in defaults. Config fetch failure must never block chat, reminders, local time/date, or startup.
- Use bounded response size, short connect/read timeouts, HTTPS only, no redirects unless separately reviewed, and a modest refresh interval with ETag support.
- Do not send chat history, user content, API keys, tokens, or device identifiers to the config endpoint.

## Staging rollout sequence

1. Preserve and test H-1 updater and signed release pipeline; do not change signing identity or allowlists.
2. Locate and version-control the source project for the existing staging Worker before changing it. Implement the config route on staging only, backed by an authenticated configuration source. Check existing Cloudflare resources and costs before adding infrastructure.
3. Add Android client, strict signature verification, safe defaults, last-known-good cache, and unit tests.
4. Verify staging response, tampering, expired payloads, unknown schema, offline cache, and paid-provider default-off behavior.
5. Run Android 10/API 29 tests and a signed release-candidate update test with matching package and signer.
6. Present staging results and obtain explicit approval before production rollout, Release publication, or merge.

## Explicit non-goals

- No hot-patching or dynamic execution of application code.
- No remote permission grants, data deletion, backup/restore, or account changes.
- No automatic enabling of paid AI providers.
- No production Worker edits, GitHub Release publication, PR merge, or silent APK installation as part of this design baseline.
