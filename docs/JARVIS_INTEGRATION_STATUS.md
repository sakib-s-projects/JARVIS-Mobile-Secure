# JARVIS Integration Status — Google Drive Backup

Last updated: 2026-12-06

## Branch safety and scope

- Integration branch: `integration/jarvis-full-stack-0.8.5.2`
- Feature branch: `feature/google-drive-backup-2026-12-06`
- Pull request: [#21 — Draft Google Drive backup](https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/pull/21)
- PR #21 remains **Draft / unmerged**. This document records integration planning only; it does not merge or copy feature code into Integration.
- Main and Production are not modified.
- The implementation uses direct encrypted upload/download to the user's Google Drive. Cloudflare R2 is intentionally not used, to avoid requiring an R2 subscription. D1 stores OAuth/session metadata only.

## Work completed on the isolated feature branch

- Direct-to-Google-Drive Worker endpoints and D1 migration.
- Encrypted backup envelope validation; AES-256-GCM client encryption with PBKDF2-HMAC-SHA256 (310,000 iterations); plaintext payloads rejected.
- Google OAuth authorization-code flow with PKCE S256 and one-time hashed state.
- Encrypted refresh-token storage, hashed JARVIS sessions, session revocation and Google grant revocation.
- Android Keystore-backed passphrase/session storage and opt-in WorkManager automatic backup (24-hour interval).
- Restore decrypt/validation preview and explicit user confirmation before local changes.
- Google Web OAuth Client ID corrected to the confirmed JARVIS Web Client ID in Android's `serverClientId`, Cloudflare staging variable and Wrangler configuration.
- Documentation distinguishes the Web OAuth Client from the separate Android OAuth Client. Android Client SHA-1 signing-certificate fingerprint is still unverified.
- Dedicated Cloudflare staging Worker and D1 database configured. R2 not enabled or used. Google Client Secret is configured as a Worker secret; secret values are never read back or committed.

## Verification status

| Check | Latest observed result |
|---|---|
| Drive Worker CI | Passed — run [#47641203684](https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/47641203684) |
| Android Drive unit tests | Passed — run [#47641203684](https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/47641203684) |
| Relay prompt-context security tests | Passed — run [#47641203682](https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/47641203682) |
| Local module unit-test compile | Blocked by Maven Central HTTP 429 rate limiting while resolving dependencies (JUnit, Guava, BouncyCastle, etc.) — run [#47641203682](https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/47641203682); this is an external dependency-fetch failure, not yet evidence of a source-code defect |
| Main app unit tests / lint / debug build | Still running at last check in run [#47641203682](https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/47641203682) |
| Android 10 API 29 emulator E2E for the corrected Web Client revision | Not yet confirmed |
| Real Google OAuth login and Drive upload/download/restore/disconnect | Not yet completed |
| Physical Android 10 phone test | Not yet completed |

## Remaining work — required order before merge

1. Re-run the full Quality Gate after Maven Central rate limiting clears; investigate any genuine code/test failures separately.
2. Confirm the latest app unit tests, lint and debug build pass.
3. Confirm the Android OAuth Client is registered for package `com.orbit.assistant` and the SHA-1 fingerprint of the exact signing certificate used by the test APK (debug/release certificates may differ).
4. Verify the staging Worker health endpoint and OAuth callback using the configured Web Client ID and redirect URI.
5. Complete a real Google account OAuth consent flow in staging. Do not request or expose the Client Secret or access/refresh tokens in chat.
6. Run a synthetic encrypted backup → Drive upload → download → decrypt/restore-preview round trip, then verify Disconnect/revocation. Do not use real user backup data without explicit opt-in.
7. Produce a fresh Android 10-compatible APK and test installation, Google sign-in, backup, restore and notifications on the physical phone.
8. Review final CI and staging evidence; update this document and PR #21. Keep PR #21 Draft until all required checks are complete and the user explicitly approves merge.

## Integration acceptance criteria

- No regressions to existing Reminder / To-do Manager or unrelated JARVIS functionality.
- No plaintext backup data or OAuth secrets stored in Cloudflare.
- Restore always previews and requires explicit confirmation before modifying local data.
- Automatic backup remains opt-in, retry-safe and uses network availability constraints.
- Disconnect revokes sessions/grant and stops scheduled backup without deleting the existing Drive backup.
- No merge into Integration or Main without explicit user approval.
