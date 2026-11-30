# JARVIS Project Handover

> Last updated: 2026-11-30
> Purpose: durable checkpoint for continuing work across chats. Refresh this file and the source ZIP after each meaningful milestone.

## Project identity and non-negotiable rules

- Active repository: `sakib-s-projects/JARVIS-Mobile-Secure`.
- Continue the existing GitHub source; do not rebuild the project from an APK.
- Bangla-first, concise, action-oriented communication.
- Prefer free solutions; do not require paid Claude API or paid audits.
- Never merge a PR, publish a Release, change production configuration, or delete/overwrite user data without explicit approval.
- Never ask the user to uninstall an installed APK unless a safe data-preserving migration has been proven.
- Keep user-facing branding as JARVIS. Do not rename package IDs, storage keys, signing identifiers, or compatibility-sensitive internals without a tested migration.
- Never mark a feature complete from a source diff alone: require tests and, where applicable, device verification.

## Branch and integration policy (critical)

- Fully integrated source branch: `integration/jarvis-full-stack-0.8.5.2`.
- Signed test candidate branch: `candidate/full-integration-0.8.5.2-test`.
- The integration branch was assembled from the H-1 updater candidate plus the H-1/H-2/H-3 integration work. It preserves the original feature branches and existing draft PRs.
- Future feature work must branch from the current integration branch (or a newer explicitly designated integration branch), not from an isolated updater/feature branch.
- Feature PRs should target the integration branch first. Review conflicts, tests, security boundaries, version compatibility, and signing before creating a new candidate branch.
- Build an APK only from the designated candidate branch after the complete integration test suite passes. Do not assume GitHub automatically combines branches.
- Keep each candidate isolated. Do not merge into `main` or publish a Release until the user explicitly approves the exact PR/release action.
- After each significant milestone, update this handover and refresh the source ZIP so the latest code and checkpoint travel together.

## Current integrated scope

- H-1: updater 404/empty-catalogue handling, bounded Stable release scan, network/HTTP error distinction, redirect limit, and release-certificate verification.
- H-2: official Gemini provider, Gemini as fresh-install default, Android Keystore-protected Gemini API key, model fallback/catalogue, and provider-selection hardening.
- H-3: memory/context trust-boundary hardening, prompt-injection regression coverage, authenticated relay integration, and Cloudflare/FastAPI relay security.
- Candidate version: app and Local Component both `0.8.5.2`, versionCode `824`.
- Permanent JARVIS signing certificate SHA-256:
  `84:D3:41:4B:60:EA:65:74:E0:A0:E2:72:18:84:F4:D8:F8:9D:39:09:AA:72:64:3F:CE:F0:2C:14:93:A0:68:8F`.

## Verification completed for integration commit

Integration commit: `5ff4a098e86d18b860dd95a156d452715c3100e0`.

- H-1/H-2/H-3 verification workflow: [Run 46452432307](https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/46452432307) — success.
- Full quality workflow: [Run 46452432352](https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/46452432352) — success.
- App unit tests, lint, and debug build — success.
- Local Component unit tests, lint, and debug build — success.
- Relay prompt-context security tests, Cloudflare adapter syntax/tests, FastAPI security tests, and Docker build — success.
- Android 10 (API 29) emulator end-to-end instrumented tests — success.
- Test artifacts are retained by GitHub Actions; they are not a published app release.

## Current signed-candidate build

- Branch: `candidate/full-integration-0.8.5.2-test`.
- Latest source change: integration scope recorded in `CHANGELOG.md`; handover updated in this commit.
- Candidate workflow: [Run 46461604141](https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/46461604141).
- Status at this checkpoint: candidate workflow was running; do not claim a signed APK artifact exists until the run is rechecked and its artifact is listed.
- Candidate workflow is designed to build and verify signed APK artifacts only. It does not create a GitHub Release, tag, or publish updater metadata.

## Not yet integrated / next staged work

1. H-4 remote configuration: Draft PR #8 (architecture document) and Draft PR #9 (signed remote-config client/offline cache). Review against the current integration branch; do not merge blindly.
2. Google Drive Backup/Restore and scheduled cloud backup: planned, not complete.
3. Offline Queue: planned, not complete.
4. Full To-do/Task Manager and broader plugin integrations: planned, not complete.
5. Recheck updater in-place behavior on the user's actual Android 10 phone after a verified signed candidate is made available through an approved test route. Do not publish a Release without explicit approval.

## Open draft PRs to preserve

- PR #4: H-1 updater/signing migration.
- PR #5: H-2 Gemini provider and sign-in hardening.
- PR #6: H-1/H-2/H-3 integration.
- PR #7: H-1 updater 404 fix.
- PR #8: H-4 hybrid update architecture.
- PR #9: H-4 signed remote configuration.
- PR #10: H-1 updater release test.

These PRs are not to be merged automatically. Their work has been assessed/integrated selectively into the isolated integration branch; preserve the originals for review and traceability.

## Secrets and user data

Never put API keys, OAuth tokens, passwords, keystore files, signing key material, or private user data in this file. Record secret names only when needed for troubleshooting, never values.
