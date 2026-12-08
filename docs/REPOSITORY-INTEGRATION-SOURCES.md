# Repository Integration Source and License Record

Status snapshot: 8 December 2026

This record distinguishes code actually added to JARVIS from architectural ideas that were reviewed but not copied.

## Integrated / adapted

### Jude Julius Jarvis — Android Accessibility

Source: https://github.com/judejulius/jarvis

- Repository license verified as MIT at the inspected source revision.
- JARVIS adds a Java implementation, `JarvisAccessibilityService.java`, adapted from the repository's AccessibilityService and ScreenReader design.
- Adapted concepts: bounded visible-window traversal, short-lived numbered element snapshots, screen-change invalidation, action primitives, gesture-based swipe, and foreground package reporting.
- JARVIS-specific safety changes: no screenshot capture, no network/provider integration, locked-screen refusal, password/sensitive-window suppression, exact-text approval before typing, and approval requirement for sensitive controls.
- MIT notice is preserved at `third_party_licenses/JUDE_JULIUS_JARVIS_MIT.txt`.
- The service is inert until the user manually enables it in Android Accessibility settings. It does not run actions autonomously.

### Mukeshchandu Personal-AI-Assistant — deterministic router design

Source: https://github.com/mukeshchandu/Personal-AI-Assistant

- Repository API metadata reports no license and no root LICENSE file was found at the inspected revision.
- No source code from Personal-AI-Assistant is copied.
- JARVIS independently implements the local-first routing pattern in `LocalReminderTodoRouter.java`: deterministic Bengali/English task intent routing before provider handoff, clarification, preview, explicit confirmation, and local storage.
- This is an independent implementation of a general design pattern, not a port of Naomi's code.

### Sanna — routines, skills and scheduling design

Source: https://github.com/sannabotdev/sannabotapp

- README states MIT, but the inspected repository has no root LICENSE file and GitHub repository metadata reports no recognized license.
- No Sanna source code is copied until a verifiable license file is available.
- JARVIS retains its existing RoutineStore, RoutinePlanner, RoutineTriggerScheduler and action catalog rather than importing a second agent/scheduler stack.
- Skill/step orchestration ideas remain a design reference only.

### Eva — offline inference and retrieval research

Source: https://github.com/x1watt/eva

- The inspected repository's custom license grants use to individuals for personal, educational, research or non-commercial purposes and imposes separate commercial licensing conditions.
- No Cactus engine source, binary, native library or model weight is copied into JARVIS.
- Reason: license scope and third-party model/dependency terms require separate review; the bundled native engine and models would also be a poor fit for the current low-storage Android device.
- Eva remains a research reference for optional future model/runtime benchmarking.

## JARVIS-owned local task code

- `TodoStore.java` and `ReminderCommandParser.java` were brought forward from the project's own Candidate implementation, not copied from the four external repositories.
- `TodoActivity.java` is the project's own To-do screen implementation.
- Reminder persistence and AlarmManager scheduling reuse the existing JARVIS `ReminderStore` and `ReminderScheduler`.

## Verification requirements

- Build and unit tests must pass on the exact commit.
- Physical Android 10 testing is still required for Accessibility behavior, To-do UI, reminders, alarm audibility, and reboot rescheduling.
- GitHub-hosted browser tests do not prove native Android behavior.
- No APK release, Main/Production change, or PR merge is authorized by this integration record.


## Additional source review — Local Agent architecture (2026-12-08)
### DroidAgent — MIT (reviewed; no source copied)

Repository: https://github.com/muzhou07/DroidAgent

Reviewed `AgentLoop.kt`, `ToolPolicy.kt`, and `Tool.kt`. Selected ideas: typed tool registry, separate plan/read-only/mutation policy, approval preview/request/decision. JARVIS should prefer a small Java-native adaptation because the app is Java-first and device resources are constrained. Do not import unrestricted shell, filesystem, MCP, web-fetch, or sub-agent tools. Any mutation must use JARVIS's explicit preview and approval gate.

### Mika — Apache-2.0 (reviewed; no source copied)

Repository: https://github.com/wangzan101/Mika

Reviewed `PersonalSkillFiles.kt`, `SkillImportFlow.kt`, `MemoryRuntime.kt`, `AgentLoop.kt`, and root `NOTICE`. Selected ideas: personal/pending/archive skill lifecycle, structured import review, and encrypted-memory design review. JARVIS Skills must be declarative data only; never execute imported scripts or arbitrary code. Keep existing JARVIS MemoryStore and MemoryCommandRouter; do not replace them with Mika's full runtime. Retain Apache-2.0 and NOTICE attribution if future code is copied.

### STAR-BOT — MIT (reviewed; no source copied)

Repository: https://github.com/bismarkkoima/STAR-BOT

Reviewed `ActionDispatcher.kt`, `LlmBridge.kt`, `LocalModel.kt`, `config/tools.json`, and `NOTICE.md`. Selected ideas: explicit tool schemas and separation of model bridge from action dispatch. Do not copy the dispatcher blindly because it may bypass JARVIS preview/confirmation. Do not import wake-word/always-listening behavior or heavyweight Gemma/MediaPipe runtime. Review model and transitive dependency licenses separately.

See [JARVIS-LOCAL-AGENT-INTEGRATION-ROADMAP.md](JARVIS-LOCAL-AGENT-INTEGRATION-ROADMAP.md) for the full phase plan, acceptance criteria and security invariants.


### EVA — Cactus custom personal/non-commercial license (reviewed; no source or model copied)

Repository: https://github.com/x1watt/eva

Reviewed at main tree c2cf522c5bfadc7988aa87f02b15d65f8ecb2b44: root LICENSE, README, models.json, Flutter model catalog/manager, document/RAG/voice source, package manifest, and Cactus native source layout. The checked-in root license is not MIT/Apache: it grants use to individual persons for personal, educational, research or non-commercial purposes (with separate qualifying-organisation criteria), requires retention of the license notice, and requires a separate commercial license outside its scope. Model weights and vendored libraries have independent licenses.

JARVIS already has a different on-device LLM path (MediaPipe GenAI in the optional Local component), Smart Vault local retrieval/PDF text extraction/OCR, and a small MIT Model2Vec embedding model. Those provide substantial functional overlap, but not exact code/runtime equivalence. JARVIS does not yet have local VLM image reasoning or a guaranteed bundled offline STT model. EVA's Cactus bundles are not MediaPipe .task bundles; importing Cactus now would add a second native runtime. No EVA code, Cactus library, binary or model weight has been copied. Full capability mapping is in docs/JARVIS-LOCAL-AGENT-INTEGRATION-ROADMAP.md.
