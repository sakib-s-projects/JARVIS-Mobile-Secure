# JARVIS Local Brain — সম্পূর্ণ Source Audit রিপোর্ট

Audit date: 2026-12-10  
Repository: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure  
Branch: `feature/jarvis-local-agent-2026-12-08`  
Audited HEAD: `f244576b0a61d5223c76e2e3359b9eb32f846162`  
Audit type: source/configuration/test-inventory review; no code modification, model inference, APK build, or device test.

## 1. Executive summary

**Finding: Local Brain শূন্য থেকে শুরু করতে হবে না।** Repository-তে একটি substantial on-device AI subsystem আগে থেকেই আছে: optional `:local` Android component, MediaPipe GenAI inference, Qwen 2.5 chat model, separate action model, Binder IPC, resumable verified model downloads, local provider, context assembly, local Memory, এবং constrained action proposal/validation pipeline।

তবে এটিকে এখনই “সম্পূর্ণ Local Brain” বলা যাবে না। Source code আছে, কিন্তু target Android 10 / 4 GB phone-এ actual model inference, Bengali-first conversation quality, real resource usage, and end-to-end offline behavior-এর প্রমাণ নেই। কিছু source-level policy/resource issues-ও পরবর্তী ধাপে সমাধান/সিদ্ধান্ত দরকার।

**সবচেয়ে গুরুত্বপূর্ণ:** existing Local Brain code-কে replace বা নতুন runtime দিয়ে duplicate করার প্রয়োজন এখনো প্রমাণিত হয়নি। প্রথমে বর্তমান MediaPipe implementation-কে বাস্তবে benchmark করা উচিত।

## 2. Audited source map — ইতিমধ্যে যা আছে

### A. Optional inference component

- Root Gradle project-এ `:app` ও `:local` আলাদা module।
- Main app-এর dependency graph-এ MediaPipe GenAI নেই; inference runtime কেবল optional `:local` component-এ: `com.google.mediapipe:tasks-genai:0.10.35`।
- `:local` package/application ID `com.orbit.assistant.local`, minSdk 29, target/compile SDK 36, Java 17, ARM64-only।
- Component-এ launcher Activity নেই; এটি আলাদা assistant নয়, মূল app-এর optional inference service।
- `LocalLlmEngine` MediaPipe `LlmInference` ও `LlmInferenceSession` দিয়ে streamed generation করে; একটি single-thread executor-এ generation serial করে।
- Chat ও Action model-এর আলাদা engine slot, model path, cancel flag এবং unload path আছে।

### B. বর্তমানে নির্ধারিত Model

| Role | Model | Exact size | Context | License | Source status |
|---|---|---:|---:|---|---|
| Chat | Qwen 2.5 1.5B Instruct, Q8 .task | 1,598,556,720 bytes (~1.60 GB) | 4096 | Apache-2.0 | Source-pinned; inference not verified on target phone |
| Action | Qwen 2.5 0.5B Instruct, Q8 .task | 546,660,344 bytes (~547 MB) | 1280 | Apache-2.0 | Source-pinned; inference not verified on target phone |

Model files repository-তে bundled নয়; component নিজে download/import করে। Download URL, expected size ও SHA-256 pin করা আছে।

### C. Model lifecycle / installation

- User-triggered WorkManager download; network-connected constraint।
- Partial `.part` file রেখে resumable download।
- Size এবং SHA-256 verify না হলে model READY হয় না; invalid candidate delete হয়।
- Chat ও Action model-এর download state, work name, file, checksum ও deletion আলাদা।
- Chat model-এর legacy import path আছে; Action model-এর legacy import নেই।
- Component uninstall/replace এবং model status মূল app থেকে IPC-তে যাচাই হয়।

### D. App ↔ component security boundary

- AIDL interface protocol version 3।
- Component service exported হলেও signature-level bind permission আছে।
- Service প্রতিটি Binder transaction-এ caller UID/package ও pinned release certificate SHA-256 যাচাই করে।
- Main app bind করার আগে component identity/version যাচাই করে; protocol mismatch হলে inference call refuse করে।
- Prompt ও streamed output IPC-তে যায়; model byte array হিসেবে Binder-এ পাঠানো হয় না, import-এ file descriptor ব্যবহৃত হয়।
- Component-এর Android manifest-এ INTERNET ও ACCESS_NETWORK_STATE permission আছে download lifecycle-এর জন্য; inference code নিজে model/provider network call করে না।

### E. Local chat/provider

- `OrbitLocalProvider` একটি offline provider হিসেবে নিবন্ধিত; credential লাগে না।
- Capability declaration-এ streaming ও offline true; images, multiple images, hosted web search, device actions, routine planning ও reasoning summary false।
- Chat model-কে image pixels দেওয়া হয় না। Attached image-এর OCR/extracted text থাকলে সেই text ব্যবহার হতে পারে; image-only turn-এ সৎভাবে জানায় যে ছবি দেখা যায় না।
- Local provider error হলে provider callback-এ error দেয়; নিজে cloud provider-এ prompt পাঠায় না।
- Provider prompt-এ Memory, recent history, screen text, attachments, Ask Vault passages, notifications এবং quote context সীমাবদ্ধভাবে যোগ হয়।

### F. Context management

`LocalContextBudget` ইতিমধ্যে আছে:
- Chat model context target: 4096 tokens; answer headroom: 1024 tokens।
- সর্বোচ্চ 3 Vault items, সর্বোচ্চ 6 history turns, প্রতি history turn সর্বোচ্চ 600 characters।
- Evidence, Memory ও history আলাদা budget পায়।
- Screen, notification, attachment, quote ও saved item content untrusted block-এ যায়; delimiter/role-like text neutralize করা হয়।
- Long attachment থেকে question-relevant excerpts বাছাইয়ের ব্যবস্থা আছে।
- Context fitting pure Java এবং unit-testable।

### G. Memory

- `MemoryStore` ও `MemoryCommandRouter` ইতিমধ্যে আছে; list/search/save/update/delete, duplicate detection, pinned/enabled এবং relevance selection আছে।
- Memory cap 150 entries; selected context cap 8 entries এবং context budget আরও ছোট করে।
- Explicit Memory commands deterministic local path-এ handle হয়।
- Memory local app-private SharedPreferences JSON-এ থাকে; backup/restore JSON hooks আছে।
- Model নিজে সরাসরি MemoryStore লেখে না; explicit command/suggestion pathways আলাদা।

### H. Action/function pipeline

দুটি আলাদা layer আছে, এগুলো গুলিয়ে ফেলা যাবে না:

1. **Android Action System** — আগের কাজের 9/9 non-device source/CI phases complete; shared Action Engine, schema, preview/approval ও DeviceActionExecutor।
2. **Local semantic Action model** — Qwen 0.5B model একটি ছোট device instruction-কে JSON action proposal-এ রূপ দেয়।

বর্তমান semantic Action model:
- deterministic routers আগে চলে; model fallback হিসেবে পরে।
- এক request-এ সর্বোচ্চ 3 action বা `UNDO_LAST` proposal।
- Action allowlist সীমিত: flashlight, brightness, volume, DND, ringer, media control, timer, alarm, open app, open settings।
- Conversation history, screen content, Memory বা attachment Action model prompt-এ দেওয়া হয় না।
- `LocalActionSchema` strict JSON, action allowlist, field allowlist, type/range validation, unknown/forbidden key rejection এবং all-or-nothing plan validation করে।
- Model-generated package/component/URL/path/shell values সরাসরি executor-এ যাওয়ার সুযোগ নেই; app label installed launcher list থেকে resolve হয়।
- Validated action existing JARVIS action/executor pipeline-এ যায়; নতুন parallel executor নেই।
- Reminder/To-do deterministic `LocalReminderTodoRouter`-এ আগে handle হয়; semantic Action model-এর allowlist-এ Reminder/To-do নেই।

## 3. Test inventory — কী পরীক্ষা আছে

### App-side tests already present
- `OrbitLocal2Test`
- `OrbitLocalActionRouterTest`
- `OrbitLocalCapabilitiesTest`
- `OrbitLocalStateTest`
- `OrbitLocalTrustTest`
- `OrbitLocalVisibilityTest`
- `OrbitLocalCacheTest`
- `OrbitLocalProgressTest`, `OrbitLocalLiveProgressTest`, `OrbitLocalRemovalTest`
- `LocalContextBudgetTest`
- `LocalActionSchemaTest`, `LocalActionRoutingTest`, `LocalActions2Test`
- `MemoryLanguageTest`, `ConversationContextTest`, `LocalReminderTodoRouterTest`

### Component tests already present
- `ComponentModelStoreTest`
- `ComponentActionModelTest`
- `ComponentDownloadStateTest`
- `ComponentWorkQueryTest`

Component state/download tests include Robolectric API 29 and API 35 configurations. They test model identity, separate slots, file size/checksum state, resume/pause/interruption, deletion isolation, storage accounting and WorkManager state reconciliation.

### CI facts and limits
- `.github/workflows/jarvis-local-native-tests.yml` runs app and local unit tests plus Java compilation; no APK packaging.
- Previously recorded Run #158 passed at exact code/test SHA `4588032117f0f5242d0bb1170ef77ff54f6a37de`; that validates its unit tests and Java compilation, not model inference.
- `tools/litertlm-smoke` Run #16 only compiled a Java API callback contract and DEXed it. It does not run LiteRT-LM Engine, load weights, or infer.
- I found no `LocalLlmEngine` runtime/inference test class in the current tree. Existing tests verify management/state/schema/prompt assembly, not successful native model generation.

## 4. Gaps and risks found

### P1 — Must resolve before calling Local Brain complete

1. **No target-device inference evidence.** No source/CI evidence proves the MediaPipe runtime can load either pinned model and generate a response on the actual Android 10 / 4 GB phone. Compile and model-file checksum are not inference.
2. **Memory pressure risk from two resident engines.** `LocalLlmEngine` explicitly keeps CHAT and ACTION engines independently and does not evict the other slot when loading one. Both can remain resident. Their raw model files total 2,145,217,064 bytes (~2.15 GB decimal) before runtime/KV cache/app memory. This is a serious risk on a 4 GB device.
3. **Storage budget conflict.** User-reported free storage is below 2 GB, while the chat model alone is ~1.60 GB and both models together ~2.15 GB. The storage gate checks the requested slot's remaining bytes plus a margin, not a combined chat+action future-install budget. Do not assume both models fit.
4. **Bengali-first quality is not established.** Local chat system prompt is English. The action prompt and examples are English; Bengali command detection regex exists, but there is no evidence that the action model reliably maps Bengali/code-switch instructions. The 20-case Bengali/English benchmark is a fixture only; no model result file has been populated.
5. **Generation deadline handling can misreport a partial answer.** In `LocalLlmEngine.generate`, the wait loop has a 10-minute deadline. When it expires without the model's done callback, code sets `finished=true` and calls `onDone(text)` with whatever partial output exists. That can be presented as a completed answer rather than a timeout/error. It needs an explicit timeout/cancel terminal state and regression test.
6. **Local semantic action fallback policy needs a decision.** `OrbitLocalActionRouter.handle` calls its provider fallback for refusal, malformed JSON, component failure, or 6-second timeout. `AssistantClient` supplies `sendToProvider` as that fallback. If the selected provider is cloud, an instruction the local action model failed to handle may then be sent to that cloud provider. The ordinary Local chat provider itself does not cloud-fallback, but this separate semantic-action path can. This differs from the Local Brain roadmap's no-silent-cloud-fallback invariant and should be made explicit/consistent.
7. **Selected Local provider can resolve to ChatGPT when unavailable for new chats.** `AiProviders.active` and `AiSelections.globalDefault` choose ChatGPT when the stored provider is no longer selectable (e.g. component/model removed). Existing chat selections report an error, and new chats show the selected model; nevertheless the policy is not a strict “never change provider” behavior. Decide whether to require an explicit user switch/visible confirmation instead.

### P2 — Important design/quality work

8. **Memory at-rest protection needs review.** `MemoryStore` writes JSON text to app-private SharedPreferences and exposes backup/restore JSON. This class does not encrypt that payload itself. Android app sandbox provides app-level isolation, but this is not equivalent to application-layer encrypted memory. Review compatibility with the existing encrypted backup path before changing it.
9. **Token count is heuristic, not the model tokenizer.** `LocalContextBudget.estimateTokens` uses character weights (ASCII 0.3, non-ASCII 1.0). It is deliberately conservative for Bengali and other scripts but can waste context or misestimate unusual tokenization. Compare against the exact model tokenizer or retain safety headroom and validate actual prompt acceptance.
10. **Function Calling is narrow, not general.** Current action model only proposes the small fixed device-action allowlist. It does not provide a general tool/skill system, and it is not the conversational brain. This is acceptable for current scope; do not duplicate Action System to broaden it.
11. **No vision capability in Local Brain.** Current provider truthfully declares images unsupported; OCR text is not visual understanding. Keep vision out of completion criteria unless separately approved.
12. **Device/performance diagnostics are not benchmark results.** Status and diagnostics can report download state, free storage, request timing and outcome categories, but no measured target-device PSS, tokens/sec, battery, thermal or sustained stability report exists.

## 5. Positive findings — preserve these

- The inference runtime is isolated from the core app; no MediaPipe native runtime in `:app`.
- Models are not bundled into the APK; separate optional component, user-triggered download/import.
- Exact size/SHA-256 verification before READY.
- Component Binder trust boundary is substantially hardened with signature permission, certificate pin and protocol version.
- Chat and action roles are separated; chat model has no device-action capability.
- Action output is treated as untrusted and strictly rebuilt/validated before reaching the existing Action System.
- Context content is bounded and marked untrusted.
- Existing deterministic Reminder/To-do/Memory/Routine/Accessibility/Smart Vault capabilities can be reused; no replacement is needed.
- Local provider itself reports errors rather than silently resending a local chat prompt to a cloud provider.

## 6. Recommended next implementation order

1. Fix/decide the P1 generation timeout semantics and add deterministic tests.
2. Define a **single-model memory policy** for the target phone: unload/evict CHAT before ACTION and vice versa, or keep the action model disabled/optional when RAM/storage gates fail. Measure before choosing.
3. Resolve strict local-only fallback behavior for action-model failure and unavailable Local provider.
4. Run the existing MediaPipe/Qwen2.5 chat model on the target Android 10 phone (or a truthful supported equivalent) and record cold load, first-token latency, tokens/sec, peak PSS, available RAM, thermal and crash/OOM recovery. Do not download both models before storage/RAM plan is proven.
5. Execute the 20 text benchmark cases, with separate Bengali, English and code-switch scores; include site/construction vocabulary and memory/context cases.
6. Decide whether the 0.5B Action model can safely fit. If not, preserve deterministic local commands and do not add a second runtime just to get semantic actions.
7. Complete Memory encryption/backup review and context-tokenizer validation.
8. Only after these gates pass, connect/expand structured proposals and mark Brain complete. Voice remains deferred.

## 7. Audit conclusion

**Current classification: PARTIALLY IMPLEMENTED / NOT ACCEPTED AS COMPLETE.**

The repository contains a real Local AI foundation, not an empty placeholder. The existing MediaPipe component and Qwen2.5 models should remain the baseline. The highest-risk blockers are actual Android 10/4 GB inference proof, dual-model memory/storage pressure, timeout completion semantics, Bengali quality evidence, and the two cloud-fallback policy paths.

This audit did not modify app source, download models, execute inference, run tests, build an APK, or test a physical device. It is a source-level audit at the exact HEAD listed above. All runtime/device claims remain unverified until measured.
