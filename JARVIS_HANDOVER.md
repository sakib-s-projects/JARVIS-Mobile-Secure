# JARVIS Project Handover

> Last updated: 2026-11-30  
> Purpose: durable checkpoint for continuing work in a fresh ChatGPT conversation. Keep this file current and include it in source ZIPs.

## Project identity and non-negotiable rules

- Project: JARVIS Android Assistant.
- Repository: `sakib-s-projects/JARVIS-Mobile-Secure`.
- Continue the existing GitHub source; never rebuild the project from an APK.
- User-facing branding should say JARVIS. Preserve package IDs, storage keys, signing IDs, and compatibility-sensitive internals unless a tested migration is prepared.
- Prefer free solutions. Do not require paid Claude API or paid audits.
- Bangla-first, concise, action-oriented user communication.
- Never merge a PR, publish a GitHub Release, deploy a production Worker, alter production configuration, or make a risky data change without explicit approval.
- Never ask the user to uninstall an installed APK unless a safe, data-preserving migration path is proven.
- Never put API keys, tokens, passwords, keystore files, signing key material, or user data in this file.

## Branch strategy

- Tested integration branch: `integration/jarvis-full-stack-0.8.5.2`
  - Current recorded SHA: `5ff4a098e86d18b860dd95a156d452715c3100e0`
  - Contains the deliberate H-1 + H-2 + H-3 integration.
- Candidate branch: `candidate/full-integration-0.8.5.2-test`
  - Candidate SHA: `c5c524cf17d05d2266e490b4b6409b7272daff07`
  - Candidate version: `0.8.5.2`, versionCode `824`.
- Future feature work must branch from the integration branch, not from an isolated old feature branch.
- Review and integrate features into a fresh integration branch, resolve conflicts manually, run the full quality/security/Android 10 test suite, then build a candidate from that exact integration commit.
- Preserve source branches and draft PRs for traceability. Never assume separate branches are automatically combined.

## H-1 / H-2 / H-3 integrated scope

- H-1 updater hardening: bounded Stable release discovery, first-release/empty-catalogue handling, HTTP/network error distinction, redirect limit of five, release manifest/hash/package/version/certificate verification.
- H-2 AI provider hardening: Gemini provider restored and first in provider order, Gemini default for new installs, encrypted API key storage, quota fallback, and Auto Routing permission model.
- H-3 memory/context and relay security: prompt-injection hardening, untrusted context escaping, authenticated Cloudflare relay integration, and security regression tests.
- Do not claim Gemini Live WebSocket transport is restored; the current app uses Android SpeechRecognizer/TTS rather than the earlier Gemini Live transport.

### Integration test runs

- H-1/H-2/H-3 security integration: Run #46452432307  
  https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/46452432307
- Full quality and Android 10/API 29 E2E: Run #46452432352  
  https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/46452432352
- Both runs completed successfully for the integration branch code.

## Signed candidate v0.8.5.2

- Candidate workflow: Run #46462156751  
  https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/46462156751
- Result: success. Unit tests, temporary release keystore setup, signed candidate APK build, APK verification, artifact upload, and temporary keystore cleanup all succeeded.
- Artifact: `JARVIS-Candidate-0.8.5.2-c5c524cf17d0` (artifact ID `15399137607`).
- Artifact contains:
  - `JARVIS-Candidate-v0.8.5.2-c5c524cf17d0.apk`
  - `JARVIS-Local-Component-v0.8.5.2-c5c524cf17d0.apk`
  - `CANDIDATE-INFO.txt`
  - `SHA256SUMS.txt`
- Artifact ZIP SHA-256: `163383e2611ac6a337b9c3fc963c943f08fd10b81af32e217e455cafb03f6c5d`.
- Main APK SHA-256: `53ed200a1972c7dd7ccda412d9d07b1db8c890d730d986990909f98c41d8c410`.
- Local Component APK SHA-256: `bff390cb7868b4147d55f34a8ea3f847047e0f8eb8494f5391c4b1997aebdb48`.
- Both APKs were verified by `apksigner` against the permanent JARVIS certificate:
  `84:D3:41:4B:60:EA:65:74:E0:A0:E2:72:18:84:F4:D8:F8:9D:39:09:AA:72:64:3F:CE:F0:2C:14:93:A0:68:8F`.
- The legacy installed-app certificate is different:
  `7D:AD:61:93:85:DF:F1:1E:C7:31:AA:55:5F:2B:44:8A:94:3C:73:91:81:3D:1A:94:DF:1C:B4:23:2E:CD:41:E3`.
- Candidate metadata explicitly warns that this APK cannot update an installation signed with the retired legacy certificate. Do not tell the user to uninstall or overwrite an existing app. Verify the installed signer and backup/restore path first.
- This is a QA/physical-testing candidate, not a published GitHub Release. No Release was created.

## H-4 hybrid APK + signed remote configuration

Draft PRs remain open and unmerged:
- PR #8 architecture document: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/pull/8
- PR #9 Android remote-config client: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/pull/9
- Worker endpoint PR in `sakib-s-projects/JARVIS-Source` PR #34: https://github.com/sakib-s-projects/JARVIS-Source/pull/34

### H-4 code and security review status

- PR #8 documentation now correctly specifies RSA-2048 / RSASSA-PKCS1-v1_5 with SHA-256, matching the Worker and Android implementation. The earlier Ed25519 wording was inconsistent and has been corrected.
- PR #9 adds a signed, allowlisted Android remote-config client, bounded HTTPS fetch, no redirects, signature verification, expiry/app-version checks, last-known-good cache, tamper rejection, rollback/replay tests, a maintenance notice, and a Settings status row.
- The client does not enable paid providers, grant permissions, execute downloaded code, or send user content/API keys/device identifiers.
- `fallbackAllowed` is allowlisted but currently has no application consumer; do not claim that it changes live routing behavior.
- The Android H-4 client now pins the isolated signing Preview alias:
  `https://feature-mobile-remote-config-previ-jarvis-ai-connection-staging.sakib468932.workers.dev/api/mobile/config`.
- Live CI verification of this exact alias passed on 2026-12-02: HTTP 200, RSA/SHA-256 signature valid against the Android-pinned key, stable channel, unexpired envelope, allowlist valid (654 bytes). The alias is the branch-based Preview `feature/mobile-remote-config-preview-recreate`, not a deployment-specific Version URL.
- Cloudflare API confirms the dedicated Preview exists and its latest deployment has a `secret_text` binding named `JARVIS_MOBILE_CONFIG_PRIVATE_KEY_PKCS8_B64`; the secret value remains hidden. The preview branch is `sakib-s-projects/JARVIS-Source:feature/mobile-remote-config-preview-recreate` at `fb781aa8f69c7c3da0f2a73bfc6309206cea3641`. Preserve this branch and Preview; deleting the branch may remove the stable alias.
- The original Worker PR Preview alias `feature-mobile-remote-config-stagi` returns HTTP 503 `REMOTE_CONFIG_NOT_CONFIGURED`; the stable staging route `jarvis-ai-connection-staging...` returns HTTP 501 `ROUTE_NOT_MIGRATED`. These are secondary diagnostics, not the app's pinned endpoint.
- Cloudflare Preview environments do not inherit production secrets. Each Preview needs its own matching secret binding. The required secret name is `JARVIS_MOBILE_CONFIG_PRIVATE_KEY_PKCS8_B64`; never put its value in Git or chat. The existing production secret is write-only and cannot be retrieved through the API.
- Do not deploy to production or change the production Worker as a workaround.
- PR #34 Worker security CI Run #46269136053 (run #126) passed. Its Preview alias is deployed, but the signing secret is missing in that Preview environment.
- PR #9 latest head at this checkpoint: `2bb23997a35e717db0a93d7464e1401fb5ad3066`.
- PR #9 fixes added after initial review: MainActivity now starts remote-config refresh only after `setContentView`; schema/config/minimum-app version fields require bounded JSON integer tokens (strings, decimals, negative values, and out-of-range Long values are rejected); malformed cached version metadata no longer blocks a verified refresh; tests cover these cases.
- The obsolete paid Claude audit workflow was removed from the H-4 client branch. Do not restore it.
- Latest quality run #46891932443: relay security tests and live isolated Preview signature verification passed; app/local unit tests, lint/build, and Android 10 emulator tests were still in progress at the last check. Recheck before claiming full H-4 PR CI success.
- PR #9 is based on `h1-main-port`, 81 commits behind the tested integration branch. Its Android changes overlap with H-1/H-2/H-3 integration and must be manually ported/reviewed; never copy whole old MainActivity/SettingsActivity files over the integration branch.
- Before integration, manually port the H-4 client and UI changes onto the current integration branch; preserve H-2 provider/settings code and do not copy old MainActivity/SettingsActivity files wholesale. Also review whether remoteConfigStatusVisible is actually used by the Settings row and keep fallbackAllowed inert until a real, separately tested consumer exists.

### H-4 integration gate

Do not integrate H-4 into the candidate yet. First:
1. Finish and inspect the latest PR #9 CI run.
2. Fix the MainActivity UI-refresh race and strict numeric schema checks, then rerun Android unit/lint/build and Android 10 emulator tests.
3. Configure the matching signing key in Cloudflare Preview Base/Preview settings without exposing it in GitHub or chat; then verify the stable Preview alias returns a signed envelope.
4. Replace the temporary Version URL in the Android client with the verified stable staging endpoint.
5. Manually port PR #9 files onto a new branch from `integration/jarvis-full-stack-0.8.5.2`, preserving H-2 provider/settings changes and current MainActivity/SettingsActivity UI.
6. Run full CI, relay security tests, Android 10/API 29 emulator tests, and live staging signature/tamper/expiry/offline checks.
7. Only then create a new signed candidate. No PR merge, production deployment, or GitHub Release without explicit user approval.

## Other preserved draft PRs

- PR #4 H-1 updater/signing migration.
- PR #5 H-2 Gemini provider/sign-in hardening.
- PR #6 H-1/H-2/H-3 integration.
- PR #7 H-1 updater 404 fix.
- PR #8 H-4 architecture.
- PR #9 H-4 Android remote-config client.
- PR #10 H-1 updater 404 release test.

Keep all these PRs and source branches for traceability; do not merge automatically.

## Next project backlog

After H-4 is safely integrated:
- Google Drive Backup/Restore security and scheduled backup.
- Offline Queue so background work can resume after connectivity returns.
- Full Reminder/To-do Manager, with alarm when screen is off and normal sound notification when screen is on.
- Broader Android native integration and assistant actions, always requiring explicit approval before data deletion/overwrite or financial activity.

## Source ZIP continuity

- Refresh a source ZIP from the active integration/candidate branch after meaningful milestones.
- Include this handover file in every ZIP.
- Keep source, candidate APKs, and research/backup archives separate.
- Never put secrets, signing material, or personal data in a source ZIP.
