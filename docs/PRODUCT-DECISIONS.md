# JARVIS Product Decisions

## Floating Assistant Bubble replaces Side Button quick launch

**Status:** Approved product direction; implementation pending  
**Tracking:** [Issue #25](https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/issues/25)  
**Target branch:** `integration/jarvis-full-stack-0.8.5.2`

### Decision

The persistent, draggable **JARVIS Floating Assistant Bubble** will replace the Side Button as the primary quick-entry method for opening the JARVIS Assistant Panel.

Do not build or retain Side Button launch as the user-facing quick-launch path for this feature. The existing Voice Interaction Panel/session may remain as the panel implementation and must be reused where appropriate; this decision is about how the user launches it.

### Required user experience

- A small JARVIS bubble stays visible above other apps while enabled.
- The user can drag and reposition the bubble.
- Tapping the bubble opens the existing JARVIS Assistant Panel/session.
- The feature is optional, off by default, and has clear enable/disable and dismiss controls.
- Explain and request Android overlay permission only when the user enables the feature.
- Handle permission denial/revocation and Android lifecycle changes safely.
- Preserve Android 10 (API 29) compatibility and the existing application identity.

### Architecture and safety constraints

- Reuse existing JARVIS panel/session, Memory, Reminder, To-do, Routine, Smart Vault, Backup/Restore, and action-approval systems.
- Do not introduce a parallel assistant, action router, memory store, or permission bypass.
- Consequential actions must continue to show an exact preview and require explicit user approval.
- Do not add always-listening microphone capture.
- Request no permissions beyond those necessary for the overlay.
- Map existing VoiceInteractionService/session dependencies before changing or removing any related code.

### Acceptance criteria

1. User can enable/disable the bubble in JARVIS settings.
2. Once overlay permission is granted, the bubble appears above other apps and can be dragged.
3. Tapping it reliably opens the existing Assistant Panel.
4. Position and lifecycle handling are safe across app switches, screen recreation/rotation, process restart where supported, and permission revocation.
5. Existing Reminder, To-do, Memory, Routine, Smart Vault, Backup/Restore, and approval behavior remains unchanged.
6. CI/static/unit tests are run; physical-device validation is reported separately and only claimed when actually performed.

### Scope note

This is a product decision and implementation requirement only. Recording it on the Integration branch does not itself change app behavior. Implementation will be scheduled as a separate task tracked by Issue #25.
