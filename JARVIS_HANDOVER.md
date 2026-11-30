# JARVIS Project Handover

> Last updated: 2026-11-30  
> Purpose: compact, durable checkpoint so work can continue in a fresh ChatGPT conversation without replaying long chat history. Update this file after each significant milestone and include it in the source ZIP.

## Project identity and working rules

- Project: JARVIS Android Assistant.
- Active repository: `sakib-s-projects/JARVIS-Mobile-Secure`.
- Current integration branch: `h1-main-port`.
- Current working branch: `h1-updater-404-release-test`.
- User wants the existing GitHub source continued; do not rebuild from the APK.
- Prefer free solutions. Do not require paid Claude API or paid audits.
- Bangla-first user communication; concise, action-oriented progress reports.
- Never merge, publish a Release, change production configuration, or delete/overwrite user data without explicit approval.
- Never ask the user to uninstall an existing APK without first proving a safe data-preserving migration path.
- Visible product branding should say JARVIS. Do not blindly rename package IDs, application IDs, storage keys, signing-secret names, or other compatibility-sensitive identifiers; migrate those only with a tested plan.

## Current work: H-1 updater first-release 404 fix

- PR: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/pull/10
- Title: H-1: Restore first-release updater fix and prepare signed v0.8.5.1 update test
- State at checkpoint: OPEN, DRAFT, UNMERGED; mergeable was reported true.
- Working branch: `h1-updater-404-release-test`.
- Source commit tested: `ae66bd04092cf440722e9fe823808d464c433a37`.
- App and Local versions are synchronized to `0.8.5.1 (823)`.

### Changes in PR #10

- Stable updater discovery uses a bounded scan of the verified release catalogue rather than the `/releases/latest` endpoint, which returns 404 when no published release exists.
- Empty catalogue is presented as a normal first-release state: “No verified Stable release is published yet. Updates will appear here after an official release is available.”
- HTTP 429, HTTP 5xx, and network errors remain errors; they must not be misreported as an empty catalogue.
- Version assertions were aligned to `0.8.5.1 (823)`.

### CI status

- Workflow run: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/46380237686
- Run ID: `46380237686`.
- Result at checkpoint: completed successfully for commit `ae66bd04092cf440722e9fe823808d464c433a37`.
- Successful jobs reported:
  - Relay prompt-context security tests
  - Local unit tests, lint, and debug build
  - App unit tests, lint, and debug build
  - Android 10 (API 29) emulator E2E tests
- Recheck CI after any subsequent commit; this run does not validate later changes.

## Release signing and install-safety facts

- A prior release-signing verification run succeeded on the base-branch commit, not on the current PR head:
  - Run: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/46367640613
  - Run ID: `46367640613`
  - It produced a signed candidate artifact and verified the permanent release certificate.
- That successful base-branch signing run is NOT proof that PR #10's `0.8.5.1 (823)` APK has been built and signed.
- A signed v0.8.5.1 candidate from the exact PR commit has NOT yet been verified at this checkpoint.
- No GitHub Release has been published for v0.8.5.1.
- Release workflow is tag-driven and validates that the tag points exactly at the checked-out source and matches the Gradle version.
- The connected GitHub actions available during this work did not expose a tag-creation or workflow-dispatch action. Do not claim a tag, signed candidate, or Release exists unless rechecked.
- Existing legacy installed-app certificate fingerprint:
  `7D:AD:61:93:85:DF:F1:1E:C7:31:AA:55:5F:2B:44:8A:94:3C:73:91:81:3D:1A:94:DF:1C:B4:23:2E:CD:41:E3`.
- Previously generated permanent JARVIS Release certificate fingerprint:
  `84D3414B60EA6574E0A0E2721884F4D8F89D3909AA72643FCEF02C1493A0688F`.
- These fingerprints differ. Do not promise an in-place update from the legacy-installed APK until its signing identity is proven compatible. Preserve app data; do not recommend uninstalling as a workaround.
- CI debug APK signatures are ephemeral and differ between runs; they are not suitable for a stable update channel.

## Immediate next steps

1. Re-fetch PR #10 and confirm its latest head SHA, draft/open state, and changed files.
2. Recheck the CI jobs for the exact latest PR head. The old successful run only applies to its recorded SHA.
3. Inspect the release workflow and signing configuration. Establish a safe, supported way to run it against the exact `0.8.5.1 (823)` commit and verify both APKs, hashes, manifest, and permanent certificate before any publication.
4. Do not merge or publish unless the user explicitly approves the specific action and all safety checks pass.
5. Once the updater candidate is verified, continue the H-1 plan and update this handover.

## Downloading a source ZIP

GitHub can generate a ZIP archive directly from the working branch. Use the branch archive URL:

https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/archive/refs/heads/h1-updater-404-release-test.zip

The archive contains this handover file along with the repository source at that branch. Refresh the ZIP after each meaningful checkpoint so the latest source and handover travel together.

## Information that must never be put in this file

Do not add API keys, OAuth tokens, passwords, keystore files, signing key material, private user data, or other secrets. Record only secret *names* when needed for troubleshooting, never their values.
