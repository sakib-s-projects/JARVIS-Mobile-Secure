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
