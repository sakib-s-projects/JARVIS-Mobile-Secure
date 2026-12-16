# JARVIS project decisions and proposal register

Last updated: 2026-12-16  
Repository: `sakib-s-projects/JARVIS-Mobile-Secure`  
Active working branch: `feature/jarvis-local-agent-2026-12-08`

This file is the decision register, not a feature-completion claim. It separates user-approved direction, rejected/cancelled proposals, deferred work, research-only candidates, and implementation evidence. When a decision changes, append the new decision and date; do not silently rewrite history.

## 1. Accepted product and AI architecture

### Cloud AI = Brain; Local AI = Hands; Smart Vault = Secure Memory

- Cloud AI providers already available to the project (including Gemini, OpenAI and other configured providers) remain responsible for complex reasoning, analysis, research, and generation.
- Local AI is a lightweight helper for on-device Android control, privacy-sensitive local tasks, and future Smart Vault support. It may reduce cloud API calls and provide an offline fallback, but it must not replace the Cloud AI Brain.
- Android platform APIs, deterministic command routing, and the existing Action System take priority over loading a model for predictable device operations.
- Smart Vault is the secure-memory layer; existing MemoryStore and Backup/Restore functionality must be preserved.
- No mandatory large local chat model is required. Model-free Local Hands work can proceed without waiting for a large model.
- Target handset constraints remain Android 10 / API 29, 4 GB RAM, less than 2 GB previously reported free storage, and an additional model/runtime budget target of about 200–300 MB. Measure the complete runtime, not only the model file.

### Exact Local model research candidate

- The only current named research candidate is **LFM2.5-230M QAD Q4_0 (~149 MB)**.
- **LFM2.5-230M Q4_K_M (~153 MB) is a different quantization and is not the selected candidate.**
- Candidate status is RESEARCH ONLY. No model weights are approved as installed or bundled. Reconsider only after model-free Local Hands work and target-phone benchmarks demonstrate a real benefit.
- Qwen3-0.6B INT4, FunctionGemma-270M, VisionPsy, SmolVLM2, LFM2.5-VL and other explored models remain comparisons/research leads, not approved integrations.

## 2. Accepted Action System direction

- Keep one authoritative Action System and the existing `ActionSchema`, `OrbitActionEngine`, `DeviceActionExecutor`, and approval/permission flow. Do not create a parallel executor, alternate permission system, or second execution engine.
- The deterministic Bengali/English router remains first for commands it can safely understand.
- A lightweight Local semantic interpreter may help with unfamiliar wording when the optional local component is installed, ready, and selected/allowed. No inference is claimed merely because its code path exists.
- A Cloud semantic interpreter may translate a clear device instruction into the existing Action JSON contract when the selected Cloud provider does not return structured device actions, or returns prose without an action. It is a translator/proposal generator only, not an executor.
- The interpreter's output is untrusted. Validate exact envelope keys, known ActionSchema types, parameters, user-intent/target match, action count and ordering before the existing Action Engine sees it. Reject ambiguity, unsupported actions, invented recipients/values, and unrelated actions.
- The existing Action Engine remains solely responsible for preview, mandatory confirmation, cancellation, frozen-plan handling, execution grants, stop-on-failure, and device execution.
- Local-mode requests and their content must remain local. A failed Local action must not silently fall back to Cloud/Relay. A Cloud interpretation is permitted only in a Cloud route selected by the user/provider policy.
- For protected operations (including SMS drafts, calls, copy/share, calendar/reminder writes and destructive/data-changing actions), show the exact action/content and obtain explicit approval. SMS opens a draft only; it must never be described as sent.
- No action is performed merely because the model says it was done. Report success only after the executor/result confirms it.

## 3. Accepted safety and interaction constraints

- Bengali-first with English and mixed Bengali-English phrasing support.
- No always-listening microphone. Voice input is user-initiated (for example, a mic button).
- No financial transactions.
- No deleting, overwriting, or materially changing user data without exact preview and explicit approval.
- Do not weaken or remove existing test assertions merely to obtain a green CI run.
- Preserve existing Reminder, To-do, Routine, Memory, Smart Vault, Accessibility, Backup/Restore and Action approval behavior.
- Product-facing identity target is **JARVIS**. The existing Android application ID/package `com.orbit.assistant` is a compatibility identifier and must not be renamed without a separate explicit decision.

## 4. Rejected / cancelled proposals

Only decisions explicitly rejected by the user are listed here. A rejected proposal must not be reintroduced as an active task without a new user decision.

| Proposal | Decision | Reason / replacement |
|---|---|---|
| Paid Anthropic API key / paid Claude audit workflow (including asking the user to obtain `ANTHROPIC_API_KEY`) | **REJECTED — do not restore** | The user does not want a paid Anthropic subscription/API dependency and explicitly said Claude audit is not required. Use available free/local/static review and repository CI instead; do not add a Claude workflow that requires a paid key. |
| Make a large local chat model mandatory or make Local AI replace Cloud AI | **REJECTED** | It conflicts with the accepted Cloud Brain / lightweight Local Hands architecture and the phone's RAM/storage constraints. Model-free Android APIs and deterministic Action System remain the first implementation. |
| Black/electric-blue Iron Man-style Anaya visual concept | **REJECTED** | The preferred Anaya concept is a pink/purple holographic female avatar; do not revive the rejected Iron Man-style concept as the default design. |

## 5. Deferred / paused — not cancelled

These items remain recorded, but must not be treated as active implementation authorization.

| Work | Status | Resume condition / boundary |
|---|---|---|
| Grok-specific work/testing | **DEFERRED** | User asked to test the remaining areas first and return to Grok later. This is not a permanent provider cancellation. |
| Sherpa Bengali ASR, microphone voice pipeline and TTS/offline voice output | **DEFERRED to v0.9 / later phase** | Start after the core Brain/Chat experience is usable. No always-listening behavior. |
| New/expanded Smart Vault work | **DEFERRED** | Start after the voice input/output milestone; preserve current MemoryStore and Backup/Restore. |
| Installing/downloading the LFM2.5-230M candidate or any other local model | **NOT APPROVED / RESEARCH ONLY** | Requires separate approval after model-free Local Hands work and actual Android 10 target-device memory, storage, latency, thermal and Bengali-quality measurements. |
| Reminder / To-do alarm remediation and Google Drive Backup/Restore practical validation | **PAUSED at user's request** | Do not resume remediation, execute Restore, merge, or deploy until the user explicitly resumes this work. Existing recorded Reminder/To-do alert failures and Restore-preview-only result remain open facts. |
| Production deployment, protected-branch merge, release publication, secret changes, or phone actions performed by an agent | **NOT AUTHORIZED by this work scope** | Require separate explicit authorization. Feature-branch documentation/source changes and CI are not permission to promote or act on the user's phone. |

## 6. Research-only / not selected

- EVA/Cactus: reviewed as a capability reference; no Cactus runtime, binary, model weights, or EVA application source copied. Avoid adding a second native inference stack without a measured need and separate review.
- DroidAgent (MIT), Mika (Apache-2.0), and STAR-BOT (MIT): architecture references only in the recorded review; no source code copied from them.
- Sanna and Naomi: no code copied because repository licensing could not be verified to the required standard.
- VisionPsy Flash, SmolVLM2-500M, Qwen3-0.6B INT4, FunctionGemma-270M and other model candidates: research/benchmark-only; no target-phone integration or successful inference is implied.
- LiteRT-LM isolated smoke harness: separate compatibility experiment only; it is not part of the app runtime and does not authorize changing the main Gradle stack.

## 7. Current Action System natural-language interpreter proposal

### Problem observed

The physical phone test showed that the exact Bengali phrase `ডিসপ্লে সেটিংস খোলো` opened Display Settings, while the mixed phrase `Display Settings খোলো` did not. Requiring users to memorize one exact phrase is not acceptable.

### Proposed flow

1. Deterministic local routing handles commands it confidently recognizes.
2. If a supported device-action request is clearly expressed in unfamiliar wording, the selected/available semantic interpreter translates it into the existing Action JSON schema.
3. The interpreter may not invent missing values. If target, recipient, amount, date/time, or intent is unclear, it returns a clarification/no-action result.
4. The proposed JSON is strictly validated and checked against the user's original target and intent.
5. Only the existing Action Engine displays preview and handles approval/cancel/execution.
6. Unsupported or invalid output fails closed with no device action.

The interpreter is not allowed to issue arbitrary Android intents, shell commands, package names, file paths, scripts, or direct executor calls. It cannot bypass Local-mode privacy, mandatory confirmation, or existing Action System policy.

### Current implementation and verification status — 2026-12-16

- Feature-branch code currently contains `CloudActionIntentRouter.java`, a structured completion adapter for selected Cloud providers that do not supply device actions, plus a retry path when a native action-capable provider returns ordinary prose for a clear action request.
- The adapter uses the existing `AssistantReply` / `ActionSchema` / `OrbitActionEngine` flow; it does not execute Android actions itself.
- Tests were added for Bengali-English mixed phrasing, display Settings, Bluetooth Settings versus Bluetooth toggle, unsupported actions, unrelated targets, and mandatory SMS confirmation.
- **This implementation is not yet accepted as verified.** Native Tests #317 failed on commit `87a4511378e71451b16c83a8bd130d63a3228982`: 10,380 tests completed, 3 failed, 42 skipped. Failures: `CloudActionIntentRouterTest.mandatorySmsConfirmationCannotBeDisabledByInterpreter`, `acceptsOnlySchemaValidDisplaySettingsProposal`, and `acceptsExplicitBluetoothToggle`. Their root causes still need triage; assertions must not be weakened.
- APK Build #484 on the same commit failed because its unit-test step failed; Debug APK build and artifact upload were skipped. No APK from this commit is validated.
- The earlier stable v0.8.5.2 baseline remains Native Tests #303 and APK Build #468 SUCCESS on commit `3407599042da79ebbb0eff39fcb911108e104371`; that success predates the semantic Cloud interpreter and does not validate it.
- No merge, release, production deployment, secret change, or new phone action is recorded for this interpreter proposal.

## 8. Source-of-truth documents

- [Current implementation status and next verification gates](JARVIS-LOCAL-AGENT-STATUS.md)
- [Append-only engineering worklog and CI evidence](JARVIS-LOCAL-AGENT-WORKLOG.md)
- [Exact Local model candidate decision](JARVIS-LOCAL-MODEL-DECISION.md)
- [Local Brain roadmap](JARVIS-LOCAL-BRAIN-ROADMAP.md)
- [Paused Reminder / To-do / Backup / Restore validation](PAUSED-WORK-STATUS-2026-12-08.md)
- [Privacy & Security Gateway](PRIVACY-SECURITY-GATEWAY.md)
