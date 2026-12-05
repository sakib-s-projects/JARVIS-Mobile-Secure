# JARVIS Project Handover

> Last updated: 2026-12-02  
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
- H-4 integration branch: `integration/h4-remote-config-0.8.5.2` (H-1/H-2/H-3 plus signed remote config; full CI and Android 10 tests passed).
  - Current recorded SHA: `5ff4a098e86d18b860dd95a156d452715c3100e0`
  - Contains the deliberate H-1 + H-2 + H-3 integration.
- Previous H-1/H-2/H-3 candidate branch: `candidate/full-integration-0.8.5.2-test` (version `0.8.5.2`, versionCode `824`).
- Current H-4 candidate branch: `candidate/full-integration-h4-0.8.5.3-test` (version `0.8.5.3`, versionCode `825`); candidate build and source-archive artifacts must be verified before reporting success.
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
- The Android client now pins the isolated, signed Cloudflare Preview branch alias:
  `https://feature-mobile-remote-config-previ-jarvis-ai-connection-staging.sakib468932.workers.dev/api/mobile/config`.
- Live verification of the exact Android-pinned Preview endpoint passed: HTTP 200, RSA/SHA-256 signature valid, stable channel, unexpired envelope, strict allowlist valid (654 bytes).
- The CI verifier now sends a descriptive `JARVIS-RemoteConfig-Verification/1.0` User-Agent. This resolved the earlier workers.dev Error 1010 browser-signature block; no Cloudflare security settings were changed.
- The pinned endpoint is a branch Preview alias, not a Production URL. Its secret is deployment-level; preserve the secret binding and rerun live signature verification after any Preview redeployment.
- The dedicated isolated Preview alias now returns HTTP 200 and passes RSA/SHA-256 verification. The ordinary stable staging route still returns HTTP 501 `ROUTE_NOT_MIGRATED`; do not use it in the app.
- Cloudflare Preview environments do not inherit production secrets. The Preview Base or individual Preview must be given the matching secret separately. The required secret name is `JARVIS_MOBILE_CONFIG_PRIVATE_KEY_PKCS8_B64`; never put its value in Git or this handover. The existing production secret is write-only and cannot be retrieved through the API.
- The working alias belongs to the isolated Worker preview branch `feature/mobile-remote-config-preview-recreate` (commit `fb781aa`, deployment `8810372b-38ad-472f-831a-926c8006a41d`). It has its own deployment-level secret binding. Do not expose the secret or change Production as a workaround.
- Worker PR #34 remains open and unmerged. The tested signing Preview is a separate isolated preview branch; Production was not changed.
- PR #9 latest head at this checkpoint: `2bb23997a35e717db0a93d7464e1401fb5ad3066`.
- PR #9 full quality run #46891932443 succeeded, including app/local unit tests, lint, debug builds, Relay security, live Preview signature verification, and Android 10/API 29 emulator tests.
- PR #9 is based on `h1-main-port` and was manually ported onto `integration/h4-remote-config-0.8.5.2`, preserving H-2 provider/settings work. Never copy whole old MainActivity/SettingsActivity files over the integration branch.
- MainActivity refresh occurs after `setContentView`; strict integer validation accepts only JSON integer tokens in range. `fallbackAllowed` remains validated but has no consumer. No ETag support is implemented.

### H-4 integration status

- Isolated integration branch: `integration/h4-remote-config-0.8.5.2`.
- H-4 client and Settings/MainActivity consumers are manually integrated without merging PR #9 or changing `main`.
- The exact Android-pinned isolated Preview endpoint is verified live; the ordinary stable staging route remains 501 and is not used.
- Full H-4 integration run #46892703198 succeeded, including Android 10/API 29 E2E.
- Final documentation/schema regression run #46895540621 also succeeded, including unit tests, lint, debug builds, Relay security, live Preview verification, and Android 10/API 29 E2E.
- PR #9 full CI run #46891932443 also succeeded.
- No PR has been merged, no Production Worker configuration has been changed, and no GitHub Release has been published.
- Candidate branch `candidate/full-integration-h4-0.8.5.3-test` has been created from the tested H-4 integration commit and bumped to version `0.8.5.3` / versionCode `825`. Its signed APK and source ZIP artifacts are pending the candidate workflow; do not claim they exist until the run succeeds.
- Keep the candidate artifact separate from a GitHub Release. The existing installed app has the retired legacy signer; do not ask the user to uninstall it.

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

- The candidate workflow now uploads a separate `JARVIS-Source-v0.8.5.3-<commit>.zip` artifact created from the exact candidate commit with `git archive`, plus a SHA-256 checksum. Verify and retain this artifact after the candidate run succeeds.
- Refresh a source ZIP from the active integration/candidate branch after meaningful milestones.
- Include this handover file in every ZIP.
- Keep source, candidate APKs, and research/backup archives separate.
- Never put secrets, signing material, or personal data in a source ZIP.


## Physical Candidate v0.8.5.3 test findings (2026-12-05)

The user installed and opened the signed candidate on an Android 10 phone and performed these manual checks. These are user-reported device observations, not CI evidence:

- Chat: basic Bangla factual Q&A answered correctly (Bangladesh capital = Dhaka).
- Memory: failed. User instructed in Bangla to remember their profession (Civil Engineer; manages Construction Sites). First Gemini attempt timed out; retry acknowledged the fact, but a later fresh-turn question about profession returned that the assistant did not know. The backup restored before this test had no prior chat history or memories, so the failure is about newly saving/retrieving a fact, not missing pre-existing backup data.
- Reminder: incomplete/failed. Reminder manager screen exists and reports precise timing, but has no create button; chat did not create the requested reminder.
- Routine: screen opens and shows New routine, Create with Orbit, Templates, Custom Commands, Run history; no routine exists. Create/run/schedule not yet tested.
- Vault: saved a harmless test item, then force-closed/reopened the app; item remained. Local save and persistence passed.
- Android action: request to open Android Settings was refused; app said it lacked permission and asked user to open Settings manually.
- Voice output: chat shows text responses and microphone input, but no visible speaker/play control. The user reports no way to hear the answer. Do not mark voice output passed.
- Backup: user completed an Export save flow and reported Done; file picker showed a new backup around 13.35 KB. This confirms export file creation only; do not claim real-data restore validation.
- Branding: visible UI still contains Orbit names in Routines, Reminders, Vault helper text, backup labels, and Settings footer.

### Memory regression fix in progress

- Root cause: `MemoryCommandRouter` handled Bengali name facts but had no explicit Bengali generic fact-save grammar. A request like “মনে রাখো, আমার পেশা Civil Engineer এবং আমি Construction Site পরিচালনা করি” therefore fell through to the cloud provider instead of being written locally.
- Isolated branch: `fix/bengali-memory-save-recall`.
- Added local handling for explicit Bengali “মনে রাখো, আমার …” / “মনে রেখো, আমার …” personal-fact instructions, with a conservative guard so obvious date/reminder phrasing is not stored as permanent memory.
- Added a local profession recall route for “আমার পেশা কী/কি” and “আমার কাজ কী/কি”.
- Added regression tests for save → new-turn recall and for not treating a date-based reminder as a memory.
- Candidate CI branch: `candidate/fix-memory-bengali-0.8.5.3-test`. Do not mark the fix complete until the actual GitHub Actions run succeeds and the user retests on Android 10.
