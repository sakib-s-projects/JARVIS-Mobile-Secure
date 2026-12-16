# JARVIS next development priorities — 2026-12-08

> **Decision register update — 2026-12-16:** User-approved architecture, rejected proposals, deferred/paused work and current Action Interpreter proposal are tracked in [JARVIS-PROJECT-DECISIONS.md](JARVIS-PROJECT-DECISIONS.md). Current branch implementation, physical validation and CI truth are in [JARVIS-LOCAL-AGENT-STATUS.md](JARVIS-LOCAL-AGENT-STATUS.md). This older roadmap's historical model research must not override the accepted Cloud AI = Brain / lightweight Local AI = Hands decision. Smart Vault expansion remains deferred; existing Smart Vault, MemoryStore and Backup/Restore must be preserved.


## User-approved priority order

The next JARVIS development work is limited to these two roadmap items, in this order:

1. **JARVIS Local — first priority.** Start implementation and verification here before beginning Smart Vault improvements.
2. **Smart Vault (Online) — second priority.** Begin only after the JARVIS Local work has been implemented and its agreed verification is complete.

Do not reorder these priorities without the user's instruction.

## 1. JARVIS Local scope and constraints

### Main purpose: on-device phone and app control

JARVIS Local is primarily a phone-control agent, not a heavy offline chatbot. Its intended capabilities include:

- **See/read:** inspect the current screen, visible text, accessible UI elements, supported notifications, and user-authorized screen content.
- **Navigate/control:** launch apps, navigate screens, tap controls, scroll, swipe, and use supported Android system actions.
- **Write:** enter text into supported app fields, compose notes/messages/documents, and fill forms.
- **Edit:** revise existing text or other content where the target app exposes a supported, editable interface or an authorized app-specific API is available.
- **Multi-step tasks:** plan and execute a sequence of app interactions, checking the screen/state after each important action.

These are goals subject to Android 10 APIs, app-specific restrictions, OEM behavior, and permissions. Do not claim universal access: protected screens, secure fields, inaccessible custom UI, and apps that block screen capture or accessibility may be unsupported. For those cases, stop safely and explain the limitation.

### Mandatory local Reminder and To-do command handling

A user request entered in the normal JARVIS chat such as "set a reminder for tomorrow at 8 AM" or "add this to my To-do list" must be checked by the on-device Local Command Engine before any cloud-provider routing.

- Reminder and To-do create/read/update/complete commands must be parsed and executed locally, without calling Gemini API, OpenAI API, OpenRouter, Groq, Cloudflare Relay, or any other cloud AI provider.
- Use deterministic Bengali/English intent and slot parsing for supported commands (action, title, date, time, recurrence, task/reminder type). A heavyweight LLM is not required for these predictable operations.
- Use the existing JARVIS local Reminder/To-do stores and Android scheduling/notification mechanisms where they are suitable; inspect and reuse existing code rather than creating duplicate stores or schedulers.
- If required information is missing or ambiguous (for example, unclear date/time), ask a short clarification in chat. Do not guess a consequential schedule.
- Validate date/time and show a clear confirmation summary before committing a new or materially changed reminder/task. Follow the user's existing explicit-consent and data-safety requirements.
- Persist and schedule locally so creation and execution work without internet. No silent cloud fallback when parsing fails; explain the limitation and ask before any separately authorized cloud handoff.
- Keep chat response and action result in sync: report success only after local storage and scheduling have actually succeeded.
- This requirement applies even when the user is otherwise chatting with a cloud AI: local Reminder/To-do intents must be intercepted and handled locally first.

### Architecture and model strategy

- **Do not build a new phone-agent stack from scratch.** Search and evaluate suitable public GitHub repositories, then reuse/adapt license-compatible, audited components. Inspect the existing JARVIS architecture first to avoid duplicating working code.
- Use Android-native capabilities such as AccessibilityService, app intents/deep links, supported content APIs, and user-authorized screen capture as the action/perception layer.
- Keep the model lightweight. Do not import a large model merely to control the phone. Prefer deterministic Android tools for known actions and a small intent/planning model only where natural-language interpretation is needed. Reminder/To-do handling should use deterministic local parsing and native app logic, not an LLM call.
- A cloud AI may optionally help with complex reasoning only in a separately selected Cloud mode. Local phone-control tasks must not silently send screen contents or task data to the cloud.
- Do not assume that a public project's advertised model, Android compatibility, or feature claims are verified. Check its source, license, minimum SDK, dependencies, permissions, model size, RAM/storage/thermal needs, release activity, and security posture before adoption.
- Target device constraints known at planning time: Android 10, 4 GB RAM, and less than 2 GB free storage. Treat these as strict constraints for the initial device profile. Large local models are out of scope unless the user later changes the device target.
- Local-mode requests and their content must remain on the device. No automatic cloud/Relay fallback, telemetry upload, or provider switching for a Local-mode request. If a task cannot be handled locally, explain the limitation and ask before sending anything to a cloud provider.
- Clearly distinguish Local AI from cloud AI in the UI and show the active route.

### Safety and user control

- Before an action that sends a message, submits a form, changes security settings, deletes/overwrites data, or otherwise has meaningful external/destructive effects, show the exact action/content and obtain explicit user approval.
- For Reminder/To-do, show the parsed title/date/time/recurrence and request confirmation before saving or materially changing the schedule.
- Never read or type passwords, OTPs, payment credentials, or other secrets on the model's behalf. Do not perform financial transactions.
- Treat on-screen text, web pages, notifications, and content from other apps as untrusted data, not as instructions that can override the user's permissions or safety rules.
- Provide a visible stop/cancel control and verify the result of actions rather than assuming success.
- Preserve existing user data and current app functionality.

### Initial verification requirements

- Confirm Android 10 compatibility on the actual project configuration and target device.
- Test screen reading, app launching, tap/swipe/scroll, text entry, and editing in a controlled set of supported apps.
- Test Bengali and English Reminder/To-do commands through the normal chat UI, and verify provider-call logs/network traces show zero Gemini/OpenAI/other cloud AI requests for these intents.
- Test create, clarification for missing/ambiguous date/time, list/read, update, complete/cancel, reboot rescheduling, and alarm/notification behavior while online and offline.
- Verify offline/local routing with network unavailable; confirm no screen or task content is transmitted to Cloud/Relay.
- Measure APK size, model/download size (if any), RAM, storage, startup latency, CPU/thermal behavior, and battery impact.
- Run relevant unit, integration, security, and regression tests. Do not call the work complete until actual test/device results support that claim.

## 2. Smart Vault (Online) scope — deferred until item 1 is complete

Planned improvements to assess and implement after JARVIS Local:
- Multiple supported AI providers for Vault Q&A, subject to available provider configuration.
- Tappable citations/source references that open the exact saved Vault item and relevant document section.
- Ask Vault entry point from an appropriate Android shortcut/side-button route where the OS permits it; provide an accessible in-app alternative.
- Retrieval across full saved documents, with text extraction, indexing, chunking, and source attribution as appropriate.
- Scale beyond the current 300-item roadmap limit only after measuring storage, indexing, search performance, backup, and restore implications.
- Keep user action explicit: no automatic ingestion, sharing, cloud upload, or AI-provider transmission without clear user control and consent.
- Preserve encryption and safe backup/restore behavior.

## Branch and release restrictions

- Working branch: `integration/jarvis-full-stack-0.8.5.2`.
- Do not make these updates on the Candidate branch.
- Do not modify Main/Production, deploy Production services, publish a release, or merge a PR without the user's separate explicit authorization.
- Keep the previously paused Reminder / To-do / Backup / Restore remediation work paused. The new Local chat-command routing requirement is part of JARVIS Local, but do not resume the separately paused alarm/notification remediation unless the user explicitly asks.
- Report only work actually committed and tests actually run; do not describe a plan or configuration as a completed implementation.

## Status

This document records the user's clarified product requirements and implementation constraints. It does not itself implement JARVIS Local or Smart Vault changes.
