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
| M1 | Persistent handover/status tracking | DONE | This file is the canonical running record; update after each milestone. |
| M2 | Inspect existing Chat routing, Local Component IPC, Reminder/To-do storage and scheduler | IN PROGRESS | Chat routing and ReminderStore/Scheduler inspected. No dedicated To-do store or To-do manager class found in the current source tree; investigate whether To-do is represented elsewhere or is absent before designing it. |
| M3 | Chrome Web App test harness and local command engine | IN PROGRESS | Initial PWA harness, deterministic parser, explicit confirmation gate, browser-local demo store, and Playwright Chromium tests added. CI result pending. |
| M4 | Bengali/English local Reminder/To-do routing | NOT STARTED | No cloud AI calls for these intents. |
| M5 | Local phone-control architecture and licensed code review | NOT STARTED | Chrome can test abstractions only, not real AccessibilityService. |
| M6 | Small model feasibility and browser/device resource evaluation | NOT STARTED | No model chosen yet. |
| M7 | Security, offline, regression and performance verification | NOT STARTED | Evidence required. |
| M8 | Final handover and merge recommendation | NOT STARTED | Merge only with separate user approval. |

### Test totals (latest verified browser CI)
- Playwright E2E: PASS 9 / FAIL 0 (run #7).
- In-page deterministic parser suite: PASS 11 / FAIL 0 (asserted by E2E test).
- Android/native integration tests: NOT RUN.
- Physical-device, RAM/storage/thermal/battery tests: NOT RUN.
- Provider/Relay network isolation: browser harness test passed for the tested Reminder path only; this is not yet proof for the native Android app.

Initial Chrome Web App harness and automated browser tests are committed. Native app integration has not started.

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

### 2026-12-08 — Source architecture inspection
- Confirmed the normal Chat path enters `AssistantClient.send(...)`; deterministic local routes run before `sendToProvider(...)`. The provider handoff point is after the existing local routers and optional Orbit Local action attempt.
- Confirmed existing `ReminderStore` persists reminder items in Android SharedPreferences, with a maximum of 100, and supports one-time, daily, and weekly repeats.
- Confirmed `ReminderScheduler.schedule(...)` validates future time, schedules via Android AlarmManager, and stores the reminder after a scheduling success; `cancel(...)` removes the alarm and stored item.
- Confirmed there is no dedicated To-do store/activity class in the current repository tree under the expected Task/To-do naming. This is a source-tree finding, not yet proof that no To-do behavior exists under another class. Investigate before creating any store.
- No Android code changed. No APK built.

### 2026-12-08 — Chrome Web App harness committed
- Added `web-local/index.html`, `app.js`, `tests.js`, `manifest.webmanifest`, and `sw.js`.
- Added a browser-local demo store. Data is written only after the user presses the explicit Confirm button.
- Added initial Bengali/English Reminder and To-do parsing, clarification for missing Reminder date/time or To-do title, and local-only routing behavior.
- Added Playwright Chromium end-to-end tests for UI, local confirmation gate, clarification, provider-callback isolation, browser test suite, and service-worker registration.
- Added `.github/workflows/jarvis-local-web-tests.yml`; it runs only web-local Playwright tests on this feature branch. It does not build an APK.
- These tests currently validate a browser prototype only; they do not prove the Android app's real Chat/Reminder/To-do integration.
- Commits: `d28ed481`, `39200e99`, `34df46f`, `e45b8ba`, `4d5dead`, `659a1f8`, `3c9847b`, `51854a7`, `8287fdd`, `41c1a33`.

### Additional source mapping — read-only Candidate inspection
- `AssistantClient.send(...)` runs local routers before the final provider handoff. The explicit provider continuation is `sendToProvider(...)`; the new deterministic Reminder/To-do router must return before that handoff.
- Integration base includes `ReminderStore` and `ReminderScheduler`, but not a dedicated To-do store/activity class.
- Read-only inspection of PR #24 Candidate found `TodoStore`, `TodoActivity`, and `ReminderCommandParser` with existing unit tests. This is a candidate reuse source only; PR #24 and its branch have not been changed.
- Candidate `TodoStore` stores local tasks in SharedPreferences, supports up to 500 tasks, optional due times, completion and deletion. Candidate `TodoActivity` uses existing ReminderScheduler for due-time notifications. Porting these requires reconciling the Candidate/base differences and checking task-reminder cancellation/restore behavior.
- Candidate `ReminderCommandParser` is conservative: it returns no parsed reminder if date/time/title are missing or ambiguous. A chat-level clarification state is still needed; a null parse must never trigger silent cloud fallback for a recognized Reminder intent.

### CI tracking update — 2026-12-08
- Chrome-only workflow run #6: `48090102300`, commit `f3eff824092f9937a9bf27e44dc7967e62f06dd2`; final outcome 8 passed / 1 failed. Failure was the first-install service-worker controller wait.
- Chrome-only workflow run #7: `48091412940`, commit `ccdf2121ac4f09823c9da76cc71f0fcd103a38f4`; final outcome SUCCESS, 9 Playwright tests passed.
- Earlier runs #1–#5 were superseded/cancelled while the harness was being corrected; they are not passing test evidence.
- Verified branch comparison: feature branch is 20 commits ahead of Integration, 0 behind; comparison reports only the 10 added JARVIS Local docs/web harness/workflow files. Integration remains unchanged.
- No APK build workflow was triggered and no APK artifact was created.


### 2026-12-08 — Chrome CI run #7 verified successful
- Run: #7, ID `48091412940`, URL: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48091412940
- Tested commit: `ccdf2121ac4f09823c9da76cc71f0fcd103a38f4`.
- Run conclusion: SUCCESS. All workflow steps completed, including dependency install, Chromium install, and Playwright tests.
- Playwright result from job log: **9 passed (2.3s)**, 0 failed.
- In-page parser suite assertion: **0 FAIL, 11 TOTAL**.
- Coverage includes Bengali-first UI, Bengali Reminder preview/explicit confirmation, English To-do preview/no persistence before confirmation, missing Reminder time clarification, local route does not invoke supplied provider callback, service-worker active registration, offline app-shell reload, and no external browser request for the tested Reminder command.
- Run #6 had 8 passed / 1 failed because its service-worker test waited for `navigator.serviceWorker.controller` on first installation. Updated the test to await `navigator.serviceWorker.ready` and verify an active registration. The corrected test passed in run #7.
- This is browser prototype evidence only. It does not prove native Android ReminderStore/AlarmManager, native To-do, Accessibility, real-device Chrome use, or all provider/Relay isolation paths.
- No APK built. Integration/Main/Production untouched; Candidate PR #24 untouched.
- Latest feature commit: `ccdf2121ac4f09823c9da76cc71f0fcd103a38f4`.


### Next implementation gate after successful browser harness
1. Expand deterministic parsing and state machine for Reminder/To-do read, update, complete, cancel, recurrence, and missing/ambiguous slots.
2. Add robust tests for Bengali/English date/time variants, invalid/past dates, ambiguity, duplicates, and explicit confirmation before every material write.
3. Review and selectively port compatible Candidate To-do code only after source diff, permissions, tests, and scheduler semantics review; do not change PR #24.
4. Map native AssistantClient chat route and add a Local-first deterministic router before `sendToProvider(...)`; null/ambiguous recognized local intents must ask clarification and never fall through to cloud.
5. Build Chrome contract tests and request/route instrumentation for every local intent; no APK build. Native integration remains separately marked NOT TESTABLE IN CHROME until a suitable browser simulation boundary is implemented.


## Repository integration work added — pending native CI verification

Latest integration commits on `feature/jarvis-local-agent-2026-12-08`:
- `f79821a282a8b9e99a458375bbe626e8c93caf9f`: added local Reminder/To-do chat routing, ReminderCommandParser, TodoStore, TodoActivity and Robolectric tests; AssistantClient now checks local tasks before routine/device/provider routing.
- `5b0e49597937a527f29b4e1ad94fc38733b080ee`: added a user-enabled Java AccessibilityService adapted from Jude Julius Jarvis's MIT-licensed AccessibilityService/ScreenReader design; added service config, manifest declaration, MIT attribution and source/license decision record.

### New native behavior (not yet CI-verified)
- Reminder and To-do commands are intercepted before provider handoff, regardless of selected cloud model.
- Reminder creation uses the existing ReminderStore and ReminderScheduler; no duplicate reminder database/scheduler was added.
- To-do storage and UI are brought forward from the project's own Candidate implementation; TodoActivity is declared in the manifest.
- Create, complete, delete, cancel and rename task operations require a separate confirmation turn. Pending approvals expire after ten minutes.
- Reminder create asks for date/time/title if the conservative parser cannot resolve them. Reminder cancellation requires confirmation.
- The AccessibilityService is inert until the user enables it in Android Accessibility settings. It is local-only, does not capture screenshots or upload screen content, withholds windows containing password/sensitive fields, refuses locked-screen actions, and requires explicit approval for typing and sensitive controls.

### External repository source decisions
- Jude Julius Jarvis: MIT verified; adapted accessibility code; notice preserved in `third_party_licenses/JUDE_JULIUS_JARVIS_MIT.txt`.
- Sanna: README says MIT but no root LICENSE file and GitHub metadata has no recognized license; no code copied.
- Naomi: no root LICENSE file and no recognized repository license; no code copied. The deterministic local router is independently implemented.
- Eva: custom license limits use to personal/educational/research/non-commercial users and has separate commercial terms; no Cactus engine, binary or model weights copied. Kept as research reference.
- Detailed record: `docs/REPOSITORY-INTEGRATION-SOURCES.md`.

### Required next verification
- Run native unit tests and Java compilation on the exact latest commit.
- Fix every compile/test failure before claiming native integration passes.
- Physical Android 10 testing is still required for Accessibility settings, screen reading/actions, To-do UI, reminder alarms, and offline provider isolation.
- Do not build an APK, merge, publish or touch Main/Production under the current scope.


### Native CI finding and correction
- Run `48096960037` (commit `037d813ffb43e8ee5917c44f43ced25482c92693`) failed at Java compilation because the newly ported To-do screen referenced the private `ReminderStore.MAX_ITEMS` limit.
- Corrected by exposing the existing 100-item cap as a public constant; the cap and stored data behavior are unchanged.
- Re-run native tests/compilation on the next commit before claiming success.


### Accessibility chat bridge and confirmation hardening (added after initial native CI run)
- Added `AccessibilityCommandRouter` ahead of provider routing for explicit screen-read, tap, long-press, scroll and type commands.
- Screen content is returned locally and never sent to a provider by this route.
- Typing always shows the exact text and requires the dedicated phrase `Confirm screen action`; sensitive taps also require that phrase. This confirmation is separate from Reminder/To-do confirmations.
- Added credential-field filtering for password, passcode, OTP, verification/security code and PIN labels; these windows are withheld from screen reading.
- Added a Chat route to open the To-do Manager screen.
- Generic `yes/okay` no longer commits pending Reminder/To-do writes; explicit `Confirm` is required.
- Added parser/router unit tests. These changes still require the latest Native CI result and Android 10 device verification.


### 2026-12-08 — Personal-use license policy and latest native fix
- User clarified that JARVIS is for personal use only; there is no commercial-use plan.
- Personal use does not override copyright or license conditions. MIT notices are retained; code with no verifiable license is not copied.
- Added root `THIRD_PARTY_NOTICES.md` with the adapted Jude Julius Jarvis MIT attribution, exact upstream license file location, and explicit no-copy decisions for Sanna, Mukeshchandu Personal-AI-Assistant, and Eva.
- Corrected the source decision record to name the actual `mukeshchandu/Personal-AI-Assistant` repository.
- Latest native CI attempt on commit `2734cb032bf733e86497da06a208788b60811b78` failed because two call sites still used the old `isPasswordField` method name after it had been replaced by `isSensitiveField`. Both call sites have now been corrected.
- Pending Accessibility text-entry approvals are now held in memory only (not plaintext SharedPreferences), with a two-minute expiry; this avoids persisting the exact text a user is asking JARVIS to type.
- Commits for this correction: `13eba92f485563df5c1bc520f5b896dcb6104bf4`, `1f39b1845a0f2a01f1458dca84562bbfefec7aae`.
- Native CI must be run against the final head after these documentation commits; no native pass is claimed until that run completes.
- No APK was built; Integration/Main/Production and PR #24 remain untouched.


## 2026-12-08 — Local Agent source-map refresh and handover correction
The current source tree has since advanced beyond the earlier M2/M3 snapshot above. In particular, `TodoStore.java`, `TodoActivity.java`, `LocalReminderTodoRouter.java`, `MemoryStore.java`, `MemoryCommandRouter.java`, the Routine engine, `JarvisAccessibilityService.java`, and `AccessibilityCommandRouter.java` are present. The earlier statement that no To-do store/activity exists is stale; do not create a duplicate implementation.

The authoritative source map, planned architecture, phase gates, external repository decisions and security invariants are now in [JARVIS-LOCAL-AGENT-INTEGRATION-ROADMAP.md](JARVIS-LOCAL-AGENT-INTEGRATION-ROADMAP.md). Append-only commits and test evidence are in [JARVIS-LOCAL-AGENT-WORKLOG.md](JARVIS-LOCAL-AGENT-WORKLOG.md).

DroidAgent (MIT), Mika (Apache-2.0), and STAR-BOT (MIT) were source-reviewed. At this stage, no source code from those three repositories has been copied. Their selected architectural ideas and exclusions are documented in the roadmap. The existing Jude Julius Jarvis MIT-derived Accessibility adaptation remains attributed; To-do files originate from this project's own Candidate branch.

Native workflow run #7 failed on two incorrect helper signatures in `AccessibilityCommandRouter.java`; both were corrected in commit `a1f01c8c412941df79c16f1245e635a5e4406ec8`. Native workflow run #8 was triggered on that corrective commit and is pending/being verified. Do not mark native checks complete until its final result is captured. No APK has been built.


## 2026-12-08 — EVA capability comparison and regression fixes

EVA was reviewed separately and is now mapped in [JARVIS-LOCAL-AGENT-INTEGRATION-ROADMAP.md](JARVIS-LOCAL-AGENT-INTEGRATION-ROADMAP.md). JARVIS already has substantial equivalents: MediaPipe GenAI in the optional Local component, Smart Vault local retrieval/PDF text extraction/OCR, and the MIT-licensed ~30 MB Model2Vec embedding model. These are not EVA code/runtime ports. Local VLM image reasoning and a guaranteed bundled offline STT model remain gaps; Android SpeechRecognizer and TextToSpeech depend on installed system services/voice data. EVA uses Cactus C++/FFI and a custom personal/non-commercial license; no EVA code, Cactus binary, or model weights have been copied.

Native CI run #8 found 14 existing regression-test failures (10,164 executed, 42 skipped); Java compilation itself succeeded. The affected tests were updated to reflect the already-present protected JarvisAccessibilityService and TodoActivity predictive-navigation contract. A fresh Native CI run is pending on the latest feature-branch code. See [JARVIS-LOCAL-AGENT-WORKLOG.md](JARVIS-LOCAL-AGENT-WORKLOG.md) for exact commits and test evidence. No APK was built.


## 2026-12-08 — Offline text/VLM research update

- Research report: [JARVIS-SMALL-OFFLINE-MODEL-AND-VISION-RESEARCH.md](JARVIS-SMALL-OFFLINE-MODEL-AND-VISION-RESEARCH.md).
- Native CI run #14 succeeded on code/test commit `cad21df3911a99b8e16c0d04ef4209e4dc331b96`: app + local unit-test tasks and Java compile tasks passed. Run: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48107948198. This is not an APK build or device test.
- Qwen3-0.6B INT4 is the first text-model benchmark candidate, but published peak RSS near 1.9 GiB on a Pixel 8a is a significant warning for the 4 GB target phone.
- VisionPsy Flash is a VLM research lead, not integration-ready: English declared, two GGUF files required, patched llama.cpp fork noted by the model distribution, and no Android 10 benchmark.
- SmolVLM2-500M is the LiteRT-LM Android comparison candidate; published Android 16 / Galaxy S26 peak memory cannot be assumed for Android 10.
- No model weights downloaded, no runtime/dependency added, no app source changed. Existing MediaPipe Local component, Smart Vault, Reminder, To-do, Routine, Memory and Accessibility code are unchanged.
- All candidates remain RESEARCH ONLY / DEVICE VALIDATION REQUIRED. No APK, merge, release or Production change.

## Offline model benchmark pack — 2026-12-08

- Benchmark protocol and gates: [docs/benchmarks/README.md](benchmarks/README.md)
- Text fixtures: [20 cases](benchmarks/offline-text-benchmark.jsonl)
- Vision fixtures: [10 categories](benchmarks/offline-vision-benchmark.jsonl)
- Results template: [CSV](benchmarks/offline-model-results-template.csv)
- Status: fixtures prepared only. No inference has run and no model/runtime is included. Actual target-device tests remain required.
- Root project uses `:app` and `:local`; both declare minSdk 29. Optional `:local` is ARM64-only and currently includes MediaPipe GenAI. This does not validate LiteRT-LM or patched llama.cpp runtime compatibility on the handset.
- Preserve all existing Reminder/To-do/Routine/Memory/Smart Vault/Accessibility code. Do not add a second runtime or download weights without separate review.


## 2026-12-08 — Runtime compatibility handover

- Static review report: [JARVIS-OFFLINE-RUNTIME-COMPATIBILITY-REVIEW.md](JARVIS-OFFLINE-RUNTIME-COMPATIBILITY-REVIEW.md).
- JARVIS modules declare minSdk 29 / Java 17; optional :local is arm64-v8a and currently uses MediaPipe GenAI 0.10.35.
- LiteRT-LM is Kotlin-first; Java adapter and exact AAR compatibility still require an isolated build test. Qwen3 INT4 is benchmark-only due ~1.9 GiB published long-prompt RSS on Pixel 8a.
- VisionPsy Flash is blocked pending an Android NDK/API-29 build path for its patched llama.cpp fork. SmolVLM2-500M is the leading VLM comparison, not an approved integration.
- No runtime/model/dependency/app code/APK changed. No emulator or handset inference test. Preserve existing features and MediaPipe Local.
- Next safe experiment requires separate authorization for an isolated API-29 test harness; no APK build or install has been authorized.


## 2026-12-08 — LiteRT-LM isolated smoke harness

- Added isolated Gradle project at `tools/litertlm-smoke/`, deliberately not included by root `settings.gradle` and not connected to `:app` or `:local`.
- LiteRT-LM AAR is pinned to `0.20.1`. A Java compile-time API probe references core Kotlin API classes and reflectively reports public constructors/methods; no Engine initialization or model load occurs.
- Dedicated workflow: `.github/workflows/litertlm-android-smoke.yml`. It installs Android SDK 36 and runs dependency resolution, AAR ABI/size inspection, and `compileDebugJavaWithJavac` only. It does not assemble or package an APK.
- Latest workflow commit: `969a316023c52ed1af49ce237fd3b8b46fb060da`.
- **Result pending:** no workflow run or commit status was returned when checked. Do not describe dependency resolution or Java compilation as passed until a real Actions result is inspected.
- If push-triggered execution does not appear, manually run the workflow from GitHub Actions. Keep all failures isolated; do not add Kotlin/AGP plugins or dependencies to the main project without a separate review.
- No app source, root Gradle settings, existing Local runtime, or existing Reminder/To-do/Routine/Memory/Smart Vault/Accessibility code changed. No APK build/install, merge, release, or Production deployment.


### Smoke CI status correction — 2026-12-08

- First run #1 failed before Gradle execution because the Android SDK setup action requested obsolete SDK package `tools`. Log: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48116571751
- Workflow corrected in `98f77cc20119e64d54af9664f4bd852884cecf59` to use the runner's preinstalled SDK and install only Android 36 platform/build-tools.
- Added `tools/litertlm-smoke/README.md` in `5ede23000132f52b9e0047abdea3175e5430faaa`.
- The failure occurred before Gradle, so it says nothing about LiteRT-LM AAR compatibility or Java compilation. The corrected workflow result is still pending; no successful smoke test is claimed.
