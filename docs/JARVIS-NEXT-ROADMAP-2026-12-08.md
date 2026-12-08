# JARVIS next development priorities — 2026-12-08

## User-approved priority order

The next JARVIS development work is limited to these two roadmap items, in this order:

1. **JARVIS Local — first priority.** Start implementation and verification here before beginning Smart Vault improvements.
2. **Smart Vault (Online) — second priority.** Begin only after the JARVIS Local work has been implemented and its agreed verification is complete.

Do not reorder these priorities without the user's instruction.

## 1. JARVIS Local scope and constraints

- Goal: run a genuinely on-device AI capability for supported requests, with offline operation where feasible.
- Start by inspecting the existing Android app architecture, current local components, supported Android versions, and available runtime options. Reuse working code; do not duplicate or replace existing functionality without evidence it is needed.
- Target device constraints known at planning time: Android 10, 4 GB RAM, and less than 2 GB free storage. Treat these as strict constraints for the initial device profile.
- Begin with a small, quantized model/runtime only if measured storage, memory, CPU, thermal, and startup requirements are practical. Do not promise that a larger Enhanced model will run on this device.
- Local-mode requests and their content must remain on the device. No automatic cloud/Relay fallback, telemetry upload, or provider switching for a Local-mode request. If a task cannot be handled locally, explain the limitation and ask before sending anything to a cloud provider.
- Clearly distinguish Local AI from cloud AI in the UI and show the active route.
- Preserve existing user data and current app functionality. Any destructive action requires an exact preview and explicit user approval.
- Verify actual offline behavior (including network unavailable), data-routing boundaries, Android 10 compatibility, memory/storage usage, and relevant regression tests before calling the work complete.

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
- Keep the previously paused Reminder / To-do / Backup / Restore remediation work paused. Do not resume it as part of this roadmap unless the user explicitly asks.
- Report only work actually committed and tests actually run; do not describe a plan or configuration as a completed implementation.

## Status

This document records the user's priority decision and implementation constraints. It does not itself implement JARVIS Local or Smart Vault changes.
