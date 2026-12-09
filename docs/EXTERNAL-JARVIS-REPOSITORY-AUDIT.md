# External Android Jarvis Repository Audit

Review date: 2026-12-09
External repository: https://github.com/judejulius/jarvis
Reviewed branch: `master`
Reviewed commit: `746f3a44fcab7741c462c87966608a196ff6d5b4`
Local repository: `sakib-s-projects/JARVIS-Mobile-Secure`
Local branch: `feature/jarvis-local-agent-2026-12-08`

## Executive decision

**Use as a design/reference source; do not import the application wholesale.** The repository has several strong implementations relevant to JARVIS: a deterministic fast-command router, an interruptible streaming voice pipeline, screen snapshots with numbered accessibility elements, a bounded observe/act agent loop, explicit follow-up context, a task-island progress UI, and local memory for facts and app aliases.

However, most of these capabilities already have counterparts in our project. Replacing or duplicating them would create parallel control paths and risk existing Reminder, To-do, Routine, Memory, Smart Vault and Accessibility behavior. The external repository's shipped wake-word/ASR/TTS models are English-focused, so its voice stack does not meet our Bengali-first requirement. The safest useful adoption is to adapt verified design ideas to the existing JARVIS architecture, not transplant whole modules or its English model assets.

No source code from the external repository was copied in this review.

## Repository and build evidence

- Public, non-archived Android/Kotlin repository; default branch `master`.
- Repository metadata declares MIT License.
- Last reviewed commit: `746f3a44fcab7741c462c87966608a196ff6d5b4` (2026-12-08).
- CI Run #35: https://github.com/judejulius/jarvis/actions/runs/48002707888
  - Job `147261462449`: completed successfully.
  - Debug APK build: success.
  - Unit tests and lint: success.
  - This is the upstream project's CI evidence, not a build/test of our JARVIS code or a physical-device test.
- No GitHub Releases are published for this repository at review time. Its README instructs users to build and sideload from source.
- Gradle configuration: Kotlin, compileSdk 35, minSdk 26, Java/Kotlin target 17. Android 10 (API 29) is above its declared minimum.
- sherpa-onnx Android AAR version 1.13.8 is fetched during the first build; the build script pins SHA-256 `633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96`.

## Feature-by-feature findings

| External capability | Evidence in source | Relevance to our JARVIS | Decision |
|---|---|---|---|
| Offline “Hey Jarvis” wake word | `voice/VoiceInput.kt`, sherpa-onnx keyword spotter | Useful, but requires continuous microphone monitoring while enabled; user preference is manual mic by default | Keep as optional future feature, never enable by default |
| Offline ASR | Streaming Zipformer/Kroko model | The repository's configured ASR is English-only; unsuitable for Bengali-first interaction | Do not import its English model |
| Offline TTS | Kokoro-82M via sherpa-onnx; README offers 11 English voices | Kokoro voice selection here is English; no Bengali voice path is demonstrated | Do not adopt as Bengali TTS; retain existing/system fallback until a Bengali voice is validated |
| Barge-in / interruption | `VoiceInput.listenWhileSpeaking`, `AudioOut`, `JarvisService` | Strong pattern for stopping speech and accepting the next command | Adapt concepts only if existing voice controller lacks equivalent behavior |
| Follow-up context | `PhoneAgent.run(...conversation)`, service conversation deque | Relevant to “ওটা খোলো”, “এবার তাকে মেসেজ দাও” type follow-ups | Reuse existing JARVIS conversation/memory path; do not create a second history store |
| Instant local commands | `agent/FastCommandRouter.kt` | Flashlight, volume, media, navigation, app launch, alarm/timer, memory aliases | Existing JARVIS local routers already cover many of these; compare gaps and add only missing tested intents |
| App control | `JarvisAccessibilityService.kt`, `ScreenReader.kt` | Reads accessible nodes, taps, long-presses, types, scrolls, swipes, Back/Home, screenshots | Our JARVIS already has Accessibility service and action routing; adapt safe ideas, no replacement |
| Screenshot vision | Accessibility screenshot path | External implementation gates screenshots to Android 11+; API 29 handset cannot use this path | Do not plan screenshot control on the target Android 10 device |
| Memory | `memory/MemoryStore.kt`, `MemoryManager.kt` | Facts, preferences, phrase corrections, app aliases, local search and deletion UI | Our MemoryStore already exists; do not duplicate. Review storage protection separately |
| Floating indicator / Dynamic Island | `ui/TaskIsland.kt`, `ui/FloatingBubble.kt` | Good listening/working/speaking/progress/stop UX | Design reference only; map to existing JARVIS UI and requested Anaya branding |
| Routine actions | `ui/RoutinesActivity.kt`, fast router | Demonstrates local multi-step routines | Existing JARVIS Routine system must remain authoritative |

## Important technical limitations for our target device

1. The repository's built-in speech recognizer is explicitly the English Kroko streaming Zipformer. Its wake-word keyword file is also English (“Hey Jarvis”, “Jarvis”, “Stop”). This is not a Bengali speech pipeline.
2. The README lists approximately 17 MB wake-word archive, 57 MB offline ASR archive, and 100 MB Kokoro voice archive; it recommends about 300 MB free space for app plus models. These are upstream estimates, not measured on our handset.
3. Kokoro in this app is used for English voice output. A model with 11 English voices does not solve Bengali offline TTS.
4. The upstream screenshot flow uses Android's newer accessibility screenshot API; the README/source gates it to Android 11/API 30 or later. Our Android 10/API 29 handset must not be assumed to support it.
5. Always-on wake-word listening uses continuous microphone capture and can affect battery. Keep manual push-to-talk as the default.
6. The app requires Accessibility permission and a foreground microphone service. The README itself warns that screen text and, when enabled, screenshots can be sent to the chosen cloud model; prompt rules cannot eliminate prompt-injection/model-error risk.

## Security review notes — reuse with caution

Positive patterns observed:
- The external `ScreenReader` skips password fields and withholds an entire window if it contains a password field.
- The external screen reader bounds traversal and text length, and uses numbered element IDs tied to the latest screen snapshot.
- Accessibility actions require the device to be unlocked.
- `PhoneAgent` has a step budget, explicit `ask_user` tool, per-action confirmation state for sensitive labels, and instructions that on-screen content is untrusted data.
- The sherpa AAR download is pinned by SHA-256.
- Archive extraction checks canonical paths against the staging directory to prevent path traversal.
- The project documents its limitations and private vulnerability reporting.

Risks / gaps that prevent wholesale adoption:
- Sensitive-action detection partly depends on English button-label regexes and model prompt compliance. This is not a complete policy boundary for every app, language, custom UI or indirect action. Our stricter preview + explicit approval path must remain authoritative.
- Voice model archives are downloaded without a pinned archive SHA-256 in `ModelDownloader.kt`; the AAR hash check does not cover model archives.
- The model downloader writes a temporary archive and uses staging extraction, but the inspected path does not implement resumable downloads or a signed model manifest/expected archive hash.
- Cloud task execution can send accessible screen text to the configured provider; screenshots are an additional data exposure when enabled. We must keep our own data minimization and approval gates.
- The external project includes contact/call permissions and cloud-provider SDKs; those are not needed for our restricted no-financial-transactions scope and must not be imported automatically.

## Bengali-first offline voice candidate discovered

The upstream repository's English ASR model should not be copied. A better independent candidate exists in the sherpa-onnx ecosystem:

- Model: `sherpa-onnx-streaming-zipformer-bn-vosk-2026-02-09`.
- Language: Bengali (`bn`); streaming Zipformer.
- Model source: `alphacep/vosk-model-small-streaming-bn`, Apache-2.0.
- Upstream sherpa model directory is listed at about 202,992 KB (roughly 198 MiB) extracted; its encoder is about 87 MB in the sherpa package listing.
- Model card self-reports WER results varying by dataset (for example 16.6 on Respin 2025 and 22.5 on Kathbath Noisy). These are not independent guarantees and do not predict performance on Bangladeshi construction-site speech, code-switching, noise or our handset.
- Links:
  - https://k2-fsa.github.io/sherpa/onnx/pretrained_models/online-transducer/zipformer-transducer-models.html
  - https://huggingface.co/alphacep/vosk-model-small-streaming-bn
  - https://github.com/k2-fsa/sherpa-onnx

**Decision:** this is a candidate for a future isolated Bengali ASR benchmark, not approved for app integration or download yet. Before integration, verify exact archive checksum, ARM64/API-29 runtime compatibility, memory/latency, noisy Bangla and Bangla-English mixed command accuracy, and user-approved storage use. It is an ASR model only; it does not supply Bengali TTS.

## Mapping to our existing JARVIS architecture

- Local commands: preserve the existing routing order and local command routers. Compare intent coverage against the external fast router and add only missing intents to the existing route, not a parallel router.
- Accessibility: retain our existing `AccessibilityCommandRouter`, `JarvisAccessibilityService`, `OrbitActionEngine` and approval policy. External numbered-snapshot and password-window filtering are reference patterns for review, not a replacement.
- Agent loop: do not add a second general-purpose agent loop or tool registry without first mapping the existing `OrbitActionEngine`, `OrbitLocalActionRouter`, `LocalActionSchema` and `RoutineActionCatalog`.
- Memory: retain the existing MemoryStore and add only genuinely missing user-controlled memory operations.
- Voice: evaluate Bengali ASR as a separately gated optional component. Do not add English-only Kokoro/Kroko as the default. Manual microphone interaction remains the default.
- UI: the Task Island's progress/stop states can inform the JARVIS/Anaya interface, but do not replace existing branding or introduce a second overlay service.

## Next work proposal

1. Compare the external fast-command intent list against the existing JARVIS routers and record only actual gaps.
2. Inspect our current Accessibility screen-reading/action policy against the external password-window and numbered-snapshot patterns.
3. Create a Bengali ASR-only benchmark entry for the sherpa Zipformer Bengali model; keep runtime and weights outside `:app` and `:local`.
4. Keep offline TTS as a separate research item; do not claim Kokoro provides Bengali speech.
5. Only after source mapping and isolated benchmark evidence, propose a small PR with the minimum changes. No dependency addition, model download, APK packaging, merge or production deployment is authorized by this audit.

## Explicit non-actions

No external repository source was copied. No sherpa dependency or voice model was added to JARVIS. No model was downloaded. No APK was built or installed. No physical-device test was performed. No existing JARVIS feature was modified. No merge or deployment was made.


## Verified comparison against our current experimental JARVIS source

The following source files were fetched from our feature branch during this review. This is a static source comparison, not a new build or device test.

| Capability | Existing JARVIS source evidence | Result |
|---|---|---|
| Flashlight / torch | `LocalCommandRouter.java`, `OrbitLocalActionRouter.java`, `LocalActionSchema.java` | Already implemented |
| Volume | Same local routers and `RoutineActionCatalog.java` | Already implemented |
| Media play/pause/next/previous | Same local routers and action schema | Already implemented |
| Timer / alarm | `LocalCommandRouter.java`, `LocalReminderTodoRouter.java`, `RoutineActionCatalog.java` | Already implemented; preserve current reminder/todo integration |
| Open app / YouTube-style app launch | `LocalCommandRouter.java`, `OrbitLocalActionRouter.java` | Already implemented |
| Follow-up commands | `LocalCommandRouter.java`, `VoiceInputController.java`, `OrbitActionEngine.java` | Existing recent-action and voice-follow-up paths |
| User memory / preferences | `MemoryStore.java`, `MemoryCommandRouter.java` | Already implemented |
| Accessibility app control | `AccessibilityCommandRouter.java`, `JarvisAccessibilityService.java`, `OrbitActionEngine.java` | Existing implementation; no second service |
| Typed action schema / routine actions | `LocalActionSchema.java`, `RoutineActionCatalog.java`, `OrbitLocalActionRouter.java` | Existing authoritative action catalog |
| Voice interruption | `VoiceInputController.java` | Stop-speaking and voice follow-up behavior exist |
| Offline ASR / offline TTS | `VoiceInputController.java` uses Android `SpeechRecognizer` and `TextToSpeech` | Does not prove a guaranteed offline recognizer or an installed offline Bengali voice |
| Always-on wake word | No sherpa wake-word engine found in the inspected JARVIS voice controller | Not currently adopted; manual mic remains preferred |
| Dedicated Dynamic Island / task overlay | No direct equivalent was verified in this source comparison | Possible future UI-only enhancement; do not add a duplicate agent/service |

### What this means

The external project's instant-command router, memory model, accessibility agent and follow-up concepts are largely already represented in our source. The genuine gap is not a missing flashlight or timer feature; it is a **reliable Bengali offline voice pipeline** and potentially a clearer task-progress overlay.

Do not copy its FastCommandRouter or MemoryStore into our app. Doing so would create duplicate command and memory systems. Do not replace the current Java/Android voice controller with its Kotlin sherpa stack without a separate compatibility review.

### Candidate Bengali ASR: next isolated benchmark, not integration

The sherpa Bengali streaming Zipformer model is more relevant than the external project's English Kroko model. The upstream model card reports Apache-2.0 and self-reported dataset WER values; the full sherpa model directory is approximately 203 MB extracted. Before it can be recommended for the phone, the isolated benchmark must answer:
- Does the pinned sherpa Android AAR expose the required Java API and ARM64 JNI for Android API 29?
- Can the Bengali streaming recognizer load and stay resident within a conservative memory budget on a 4 GB handset?
- How does it perform on Bengali commands, Bangla-English code-switching, local place/person names, construction-site noise and short commands?
- Can model delivery be resumable, cancellable, checksum-verified and safely uninstalled without affecting existing JARVIS data?

No model transfer or native runtime execution is part of this documentation update.
