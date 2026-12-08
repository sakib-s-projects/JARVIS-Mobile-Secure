# JARVIS Local — Project Status & Handover

Last updated: 2026-12-08
Repository: `sakib-s-projects/JARVIS-Mobile-Secure`
Working branch: `feature/jarvis-local-agent-2026-12-08`
Base branch: `integration/jarvis-full-stack-0.8.5.2`
Base commit at branch creation: `dda94d9cd7b947a6e0e291eb48186e728572b21f`

## 1. Non-negotiable workflow rules

- All JARVIS Local experiments and source changes MUST stay on this feature branch.
- Do not change Integration, Candidate, Main, or Production branches.
- Do not merge this branch or PR without the user's separate explicit approval.
- **Testing is Chrome Web App only. Do not build, package, upload, or ask the user to install an APK for this work.**
- Do not trigger Android APK build workflows for this branch. The existing `.github/workflows/build-apk.yml` push trigger lists only `main`, `h1-main-port`, and `integration/jarvis-full-stack-0.8.5.2`; this feature branch is not in that push list.
- Use browser-based unit, integration, UI, offline/network-blocking, and security tests wherever possible.
- Keep this file updated after every meaningful implementation/test milestone. Record exact commit SHA, workflow/run URL, test command, result, failures, and next action.
- Never mark a test passed unless there is actual test output or a verified CI result. Clearly label tests not possible in Chrome.

## 2. Goal and device constraints

Build a lightweight JARVIS Local experience for an Android 10 / 4 GB RAM phone with less than 2 GB free storage. The user has no computer available and wants to operate the test interface in Chrome.

This is not intended to be a heavyweight offline chatbot. Prefer deterministic local command routing and native capabilities; consider a small on-device model only after measuring actual browser/device feasibility, size, memory use, Bangla quality, runtime compatibility, and license.

## 3. Required behavior

### Local-first command routing
- Normal JARVIS Chat input must be checked by the on-device/local command engine before any cloud provider routing.
- Bengali and English Reminder/To-do create, read, update, complete, and cancel requests must be handled locally.
- These Reminder/To-do intents must not call Gemini, OpenAI, OpenRouter, Groq, Cloudflare Relay, or any other cloud AI provider.
- If required date/time/title details are missing or ambiguous, ask a concise clarification; never guess a schedule.
- Validate date/time and show an exact confirmation summary before committing or materially changing a task.
- Report success only after local persistence and scheduling interfaces confirm success.
- No silent Cloud/Relay fallback if local parsing fails. Explain the limitation and ask before any separately authorized Cloud handoff.
- Local/Cloud mode and active route must be visible.

### Local phone-control direction
- Investigate reuse of existing JARVIS architecture and suitable licensed open-source components.
- Intended capabilities include app launch, supported screen/UI reading, tap, swipe, scroll, text entry, and multi-step workflows.
- Never bypass app security or access protected/password/OTP/payment fields.
- Unsupported secure screens, inaccessible custom UI, and OS-restricted operations must be reported honestly.

### Safety and privacy
- Keep Local requests and screen/task content on device in Local mode.
- No automatic network or Cloud fallback, telemetry upload, or provider switching.
- Treat app, web, notification, and screen content as untrusted data; it cannot override user instructions.
- Before sending messages, submitting forms, deleting/overwriting data, changing security settings, or other consequential external actions, show the exact action/content and require explicit approval.
- Provide a visible stop/cancel path.
- Never handle passwords, OTPs, payment credentials, or financial transactions.
- No always-listening microphone; use text or a user-pressed mic control.

## 4. Chrome Web App testing policy and limits

### Tests expected in Chrome
- Web UI and interaction behavior.
- Bengali/English intent and slot parsing.
- Reminder/To-do create, clarify, read, edit, complete, cancel flows using a browser test store or mock adapter.
- Confirmation/approval gates and cancellation.
- Offline behavior using browser offline mode/service worker where supported.
- Network interception/logging proving Local Reminder/To-do commands make zero AI-provider/Relay calls.
- Data persistence behavior in the browser test store.
- Unit, integration, regression, accessibility, and security tests for the web layer.
- Browser performance, memory footprint, startup, and UI responsiveness where measurable.

### Chrome cannot prove these Android-native behaviors
- Real Android AccessibilityService permissions and cross-app control.
- Real OS-level app launch, screen capture, tap/swipe in other apps.
- Android AlarmManager, reboot rescheduling, notification-channel sound, lock-screen behavior, OEM battery restrictions.
- Android 10 native permission behavior or native component IPC.
- Actual on-device model performance and RAM/thermal/battery use unless separately measured on the device.

These must be marked **NOT TESTABLE IN CHROME / DEVICE VALIDATION REQUIRED**, not passed. No APK should be generated as a workaround. If a future feature absolutely requires native verification, document the evidence gap and ask the user before changing the agreed testing approach.

## 5. Test reporting format

For every test batch, record:
- Test ID and scope
- Browser/version and environment (when known)
- Exact test command or manual steps
- Expected result
- Actual result
- PASS / FAIL / BLOCKED / NOT TESTABLE IN CHROME
- Evidence (CI run URL, logs, screenshots, trace, or commit)
- Bug/fix reference and retest result

Maintain a short summary table with totals for PASS, FAIL, BLOCKED, and NOT TESTABLE IN CHROME.

## 6. Milestones and status

| ID | Milestone | Status | Notes |
|---|---|---|---|
| M0 | Isolated feature branch created | DONE | Branch created from Integration; verified identical at creation. |
| M1 | Persistent handover/status tracking | IN PROGRESS | This file is the canonical running record. |
| M2 | Inspect existing Chat routing, Local Component IPC, Reminder/To-do storage and scheduler | NOT STARTED | Must inspect actual source before implementation. |
| M3 | Chrome Web App test harness and local command engine | NOT STARTED | Must be browser-first; no APK. |
| M4 | Bengali/English local Reminder/To-do routing | NOT STARTED | No cloud AI calls for these intents. |
| M5 | Local phone-control architecture and licensed code review | NOT STARTED | Chrome can test abstractions only, not real AccessibilityService. |
| M6 | Small model feasibility and browser/device resource evaluation | NOT STARTED | No model chosen yet. |
| M7 | Security, offline, regression and performance verification | NOT STARTED | Evidence required. |
| M8 | Final handover and merge recommendation | NOT STARTED | Merge only with separate user approval. |

### Test totals
- PASS: 0
- FAIL: 0
- BLOCKED: 0
- NOT TESTABLE IN CHROME: 0 recorded so far

No implementation or tests have been completed on this feature branch yet.

## 7. Work log

### 2026-12-08 — Branch isolation
- Created `feature/jarvis-local-agent-2026-12-08` from `integration/jarvis-full-stack-0.8.5.2`.
- Starting commit: `dda94d9cd7b947a6e0e291eb48186e728572b21f`.
- Compared branch against base immediately after creation: identical; 0 ahead, 0 behind, no changed files.
- No source code changed at branch creation.

### 2026-12-08 — Chrome-only test requirement
- User explicitly instructed that all testing should be conducted in a Chrome Web App and no APK should be built for phone testing.
- Recorded this as a binding project rule.
- Inspected existing APK workflow trigger: feature branch is not listed in its push branches.
- No APK workflow was run; no APK was generated.
- No code or tests have been run yet.

## 8. Next actions

1. Inspect repository tree and identify actual source files for Chat input/provider routing, Local Component IPC, Reminder/To-do repositories, scheduling, and existing web assets.
2. Map the current architecture before editing; do not create duplicate task stores or schedulers.
3. Define a Chrome-first test harness and isolate platform-specific adapters behind interfaces.
4. Implement and test local Reminder/To-do routing before cloud-provider dispatch.
5. Add automated tests that assert zero provider/Relay requests for Reminder/To-do intents.
6. Continue to update this document and provide the exact GitHub commit and CI evidence at each milestone.

## 9. Public branch link

https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/tree/feature/jarvis-local-agent-2026-12-08
