# JARVIS Local Agent — Integration Roadmap & Source Map

Last updated: 2026-12-08
Repository: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure
Working branch: `feature/jarvis-local-agent-2026-12-08`
Current baseline before this roadmap update: `8671ad9450d7e05b27b52c6d2069a6295e158546`
Base branch: `integration/jarvis-full-stack-0.8.5.2` (`dda94d9cd7b947a6e0e291eb48186e728572b21f`)

## 1. Scope and protected boundaries

This work develops a lightweight, local-first agent layer for JARVIS. All changes stay on the feature branch above. Integration, Candidate, Main/Production branches and PR #24 are out of scope and must remain untouched. No merge or release is included.

The target remains Android 10 / 4 GB RAM / very low free storage. Keep the core app Java-first and avoid adding a large runtime, model weights, always-listening microphone, or mandatory paid API. Text and user-pressed microphone are acceptable. Cloud AI is not a silent fallback for a recognized local command.

Testing policy: Chrome Web App and CI only for this task. Do not assemble/package/release an APK or ask the user to install one. Mark native OS behavior as device-validation-required, not passed.

## 2. Current JARVIS baseline — already present, do not rebuild

The inspected feature-branch source already contains the following local capabilities:

- Main chat entry and routing: `app/src/main/java/com/orbit/assistant/AssistantClient.java`.
- Local route order includes `LocalTimeRouter`, `MemoryCommandRouter`, `LocalReminderTodoRouter`, `RoutineCommandRouter`, `DeviceStatusRouter`, `AccessibilityCommandRouter`, `LocalCommandRouter`, notification/custom-command routes, and deterministic calculators/converters before the provider continuation.
- Reminder: existing `ReminderStore` + `ReminderScheduler` / AlarmManager integration. Reuse; do not create a second reminder store or scheduler.
- To-do: `TodoStore.java` + `TodoActivity.java`; local SharedPreferences persistence, task limits, due-time support and confirmation-aware chat routing. Preserve current implementation and its backup/restore contracts.
- Memory: `MemoryStore.java` + `MemoryCommandRouter.java`; retain the current store and command behavior.
- Routine: `RoutineStore`, `RoutinePlanner`, `RoutineCommandRouter`, trigger schedulers and action catalog; do not import a parallel scheduler.
- Accessibility: `JarvisAccessibilityService.java` + `AccessibilityCommandRouter.java`; user-enabled, local-only, sensitive-field filtering and explicit confirmation controls.
- Existing optional local inference component is separate from the main app. Do not pull model runtime/dependencies into the core app.

The general route must remain local-first. Recognized local commands with missing/ambiguous fields must ask for clarification and must not silently fall through to a cloud provider.

## 3. External source map — exactly what is reused and what is not

### A. DroidAgent — MIT — selective architecture reference

Repository: https://github.com/muzhou07/DroidAgent
Reviewed files:
- `agent/src/main/java/com/muzhou/droidagent/agent/AgentLoop.kt`
- `agent/src/main/java/com/muzhou/droidagent/agent/tool/ToolPolicy.kt`
- `agent/src/main/java/com/muzhou/droidagent/agent/tool/Tool.kt`

Potentially reuse:
- Agent/tool separation and a bounded agent-loop lifecycle.
- Tool schema/registry concepts.
- Distinct plan/read-only/mutation policies.
- Approval preview/request/decision concepts before a consequential tool runs.

Integration decision:
- Prefer a small Java-native adaptation in JARVIS over importing the full Kotlin framework. The current app is Java-first and constrained-device oriented; adding Kotlin and the full dependency graph is not justified until measured.
- Map existing JARVIS routers/actions into a narrow tool catalogue; do not replace Reminder, To-do, Routine, Memory, or Accessibility internals.
- Every mutation must use JARVIS's exact preview + explicit approval contract.
- Do not import unrestricted shell, filesystem, MCP, web-fetch, or sub-agent capabilities as a first step. Any future network/file tool needs separate SSRF/path traversal/data-exfiltration review.
- No DroidAgent source code has been copied into JARVIS as of this record.

### B. Mika — Apache-2.0 — declarative Skills and memory-security reference

Repository: https://github.com/wangzan101/Mika
Reviewed files:
- `app/src/main/java/com/wangzan101/mika/skills/PersonalSkillFiles.kt`
- `app/src/main/java/com/wangzan101/mika/skills/SkillImportFlow.kt`
- `app/src/main/java/com/wangzan101/mika/memory/MemoryRuntime.kt`
- `core/src/main/kotlin/com/wangzan101/mika/core/agent/AgentLoop.kt`
- Repository root `NOTICE`.

Potentially reuse:
- Personal / pending / archived skill lifecycle and metadata organization.
- Import-review workflow for text and structured skill definitions.
- Encryption-at-rest and retrieval design as a security review reference for JARVIS memory.

Integration decision:
- Skills must be declarative data only (name, description, triggers, permitted tool IDs, argument schema, confirmation policy). Never execute imported scripts, shell commands, or arbitrary code.
- Imported skills are untrusted input; validate schema, size, encoding, duplicate IDs, tool allowlist, and permission tier before activation.
- Keep JARVIS `MemoryStore` and `MemoryCommandRouter`; do not replace them with Mika's full memory runtime. Review encryption compatibility separately before changing storage.
- Retain Apache-2.0 and NOTICE attribution if any code is later copied. No Mika source code has been copied into JARVIS as of this record.

### C. STAR-BOT — MIT — tool dispatch and local/cloud routing reference

Repository: https://github.com/bismarkkoima/STAR-BOT
Reviewed files:
- `android-app/app/src/main/java/com/personalai/assistant/ActionDispatcher.kt`
- `android-app/app/src/main/java/com/personalai/assistant/LlmBridge.kt`
- `android-app/app/src/main/java/com/personalai/assistant/LocalModel.kt`
- `config/tools.json`
- Repository `NOTICE.md`.

Potentially reuse:
- Explicit tool-schema representation.
- Separation between model bridge and action dispatch.
- Local/cloud selection as a routing concept.

Integration decision:
- Treat as a design reference, not a drop-in dispatcher. Direct Tasker/Android dispatch can bypass JARVIS preview and confirmation requirements.
- All actions must route through JARVIS policy and approval gate.
- Do not import wake-word/always-listening behavior or bundled Gemma/MediaPipe runtime; these conflict with battery, storage and memory constraints.
- Review model and transitive dependency licenses separately before considering any model/runtime.
- No STAR-BOT source code has been copied into JARVIS as of this record.

### D. Jude Julius Jarvis — MIT — already adapted

Repository: https://github.com/judejulius/jarvis
JARVIS already has a Java adaptation in `JarvisAccessibilityService.java` and `AccessibilityCommandRouter.java`. The MIT text is retained in `third_party_licenses/JUDE_JULIUS_JARVIS_MIT.txt`. JARVIS-specific changes include bounded element snapshots, screen-change invalidation, no screenshot upload/provider path, locked-screen refusal, sensitive-field/window suppression and explicit approval for typing/consequential controls.

### E. Other previously reviewed repositories — no source copied

- https://github.com/mukeshchandu/Personal-AI-Assistant — no verifiable repository license found at the inspected revision; no source copied. General routing pattern was independently implemented.
- https://github.com/sannabotdev/sannabotapp — README claims MIT, but no root LICENSE file / recognized metadata was found at the inspected revision; no source copied pending license verification.
- https://github.com/x1watt/eva — custom personal/non-commercial terms plus separate model/dependency licenses; no engine, native library, binary or model weights copied.

### F. JARVIS-owned code — not an external source

- `TodoStore.java`, `TodoActivity.java` and `ReminderCommandParser.java` were brought forward from this project's own Candidate branch, not from DroidAgent, Mika, STAR-BOT or the other public repositories.
- Existing ReminderStore/ReminderScheduler, MemoryStore, Routine engine and local command routers remain JARVIS-owned project code.

## 4. Planned architecture

```text
Chat UI
  -> AssistantClient local-first router (existing)
      -> Existing local routers and stores (preserve)
      -> Local Agent Coordinator (new, bounded)
          -> Tool Registry (allowlisted IDs + schemas)
          -> Tool Policy (READ_ONLY / PLAN / MUTATION)
          -> Preview + Approval Gate (exact action, arguments, expiry)
          -> Existing JARVIS handlers (no duplicate stores)
      -> Existing provider continuation (only for ordinary AI requests)
```

The coordinator must not be a second chat brain or autonomous background agent. It should select and sequence explicitly allowed local tools, with cancellation, timeouts, bounded steps, and clear user-visible status. A tool result is not success until the underlying JARVIS operation reports success.

## 5. Roadmap and acceptance criteria

| Phase | Work | Acceptance / evidence | Status |
|---|---|---|---|
| P0 | Branch isolation and constraints | Feature branch based on Integration; protected branches/PR untouched | DONE |
| P1 | Inspect current JARVIS local architecture | Existing routes, stores, schedulers and approval paths inventoried | DONE |
| P2 | Review external source code and licenses | Source-level map, no-license exclusions, notices and no-copy decisions recorded | DONE |
| P3 | Define Java tool contract and registry | Typed allowlist, stable tool IDs, strict argument validation, no arbitrary reflection/command execution | PLANNED |
| P4 | Add plan/read-only/mutation policy | Read-only by default; mutations require exact preview and explicit confirmation; expiry/cancel tested | PLANNED |
| P5 | Adapt existing local capabilities as tools | Reuse existing handlers/stores; no duplicate Reminder/To-do/Routine/Memory code | PLANNED |
| P6 | Declarative Skills | Import/review/validate/activate/archive; no executable scripts; all tools allowlisted | PLANNED |
| P7 | Memory security review | Assess encryption at rest, migration safety, backup/restore compatibility; do not change existing data without tests | PLANNED |
| P8 | Chrome/CI security and regression | Unit/contract/browser tests, no-provider-call assertions, offline behavior, cancellation, adversarial inputs | PLANNED |
| P9 | Final verification and handover | Latest exact commit, successful required CI, unresolved risks and Chrome/native gaps documented | PLANNED |

### Gate before implementation
- Inspect every target class and current tests at the latest feature-branch HEAD.
- Write tests first for tool allowlisting, invalid arguments, approval bypass, expiry, cancel, duplicate/replayed approval, local-only route and provider-call isolation.
- Do not add dependencies unless a documented capability cannot be implemented safely with the existing Java/Android stack.
- Keep every phase independently reversible and record exact commits.

## 6. Security invariants

1. No tool may run because untrusted screen, app, notification, webpage or imported skill text requested it.
2. READ_ONLY is the default. PLAN cannot mutate. MUTATION requires a preview containing exact target and arguments plus an explicit user confirmation.
3. Confirmation is bound to one pending action, expires quickly, is single-use, and cannot be replayed for another action.
4. No generic "yes/okay" approval for sensitive screen actions or consequential mutations.
5. No passwords, OTPs, PINs, payment credentials or financial transactions.
6. No silent cloud fallback for recognized local intents.
7. No always-listening microphone, telemetry upload, background network access or provider switching in Local mode.
8. No arbitrary shell, code execution, unbounded web access, or unrestricted file operations.
9. Imported Skills are data, never executable code.
10. No destructive restore/overwrite without exact preview and confirmation.

## 7. Verification policy

- Chrome can validate the web harness, parsing contracts, local state machine, previews, confirmation/cancel, offline web shell and browser network isolation.
- Native unit tests and Java compilation can run in CI without packaging an APK.
- Chrome cannot prove Android AccessibilityService behavior, cross-app gestures, AlarmManager, notification sound/lock-screen behavior, reboot rescheduling, OEM battery restrictions, or actual device RAM/storage/thermal performance.
- These remain `NOT TESTABLE IN CHROME / DEVICE VALIDATION REQUIRED`.
- No APK build, install, release, merge, or production deployment is part of this roadmap.

## 8. Current verification snapshot at roadmap creation

- Chrome workflow run #7: SUCCESS, 9 Playwright tests; commit `ccdf2121ac4f09823c9da76cc71f0fcd103a38f4`. This is an earlier browser-harness commit, not proof of the latest native code.
- Native workflow run #7: FAILURE at commit `1f39b1845a0f2a01f1458dca84562bbfefec7aae`. Log identified two compile errors in `AccessibilityCommandRouter.java`: calls supplied a Context argument to no-argument `clearPending()` and one-argument `writePending(Pending)`.
- Corrective commit is being made on this feature branch. A fresh native run on the corrected exact HEAD is required before marking native verification successful.
- Older failed/cancelled runs are retained as history, not counted as passes.
- No APK was built or released.

## 9. Durable records

- This roadmap: source map, architecture, roadmap, security invariants and acceptance gates.
- `docs/JARVIS-LOCAL-AGENT-WORKLOG.md`: append-only implementation and test evidence.
- `docs/JARVIS-LOCAL-STATUS-AND-HANDOVER.md`: existing project handover; this roadmap supersedes stale statements where current source inspection proves they are outdated.
- `docs/REPOSITORY-INTEGRATION-SOURCES.md` and `THIRD_PARTY_NOTICES.md`: external attribution/license record.
