# JARVIS paused work status — 2026-12-08

## Status
The Reminder / To-do / Google Drive Backup / Restore Preview practical validation cycle is paused at the user's request. Do not continue implementation, run new remediation work, merge feature branches, or deploy to Production until the user starts that work again.

## Practical test results
1. **Reminder — failed:** a reminder scheduled a few minutes ahead did not produce an audible alarm while the screen was off. After the display was turned on, only a notification was observed.
2. **To-do Manager — failed:** the user reports its scheduled alert behavior is the same as Reminder and is not working as expected. Keep this as a separate tracked issue.
3. **Google Drive Backup — passed:** the app displayed: "Encrypted backup uploaded directly to your Google Drive." Staging Worker logs previously showed a successful `PUT /v1/backup` (HTTP 200).
4. **Restore Preview — passed (preview only):** a valid Orbit 0.8.5.3 backup preview showed 3 chats, 0 memories, 0 routines, 0 Custom Commands, 1 reminder, 2 To-do tasks, 0 extensions, and 1 saved Vault item. User was instructed to cancel. **Restore was not executed**; do not claim restore functionality has been end-to-end tested.

## Deferred remediation backlog
- Diagnose and fix audible Reminder alarm behavior for Android 10 and newer, including screen-off / Doze behavior, notification channel sound settings, and appropriate alarm audio handling.
- Diagnose and fix To-do due-time alert behavior; test create, edit, complete, and reminder lifecycle.
- Add a discoverable Home Screen entry/shortcut for To-do Manager (currently user was directed through Settings > Personal Data > Manage To-do tasks).
- Review Restore Preview labels and replace remaining user-facing Orbit branding with JARVIS where appropriate.
- Add safe Restore execution and post-restore integrity tests in a controlled test environment. Never execute Restore on the user's live device without a separate explicit instruction.
- After all deferred fixes, run the full relevant CI, Android 10/API 29 tests, build verification, and user-device validation.

## Current safety constraints
- Keep this work paused until the user explicitly resumes it.
- Do not modify Main or Production, deploy any Worker to Production, publish a release, or merge a PR without explicit authorization.
- Preserve the current backup and device data; Restore remains unexecuted.
- Record the observed user-facing branding mismatch: Restore Preview currently says Orbit although the product branding target is JARVIS.

## Branch context
This note is recorded on `integration/jarvis-full-stack-0.8.5.2`. It is a status/backlog record only; it does not implement the deferred fixes.
