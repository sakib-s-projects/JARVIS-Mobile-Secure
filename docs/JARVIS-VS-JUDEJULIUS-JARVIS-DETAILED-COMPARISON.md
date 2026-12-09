# Detailed comparison: JARVIS-Mobile-Secure vs judejulius/jarvis

Review date: 2026-12-09

Repositories:
- Our project: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure
- Reference project: https://github.com/judejulius/jarvis

Evidence reviewed:
- Reference app Gradle file blob: `3ecf8d05255c49efb7eff880dbf36cd926c8959d`
- Reference VoiceInput.kt blob: `76ac3f9b72324e51b8374abbf7f46d00d54d7cdf`
- Reference ModelDownloader.kt blob: `32056edc365ae64b742cb7e5766b99b668bb0748`
- Our app Gradle file blob: `b245e2c0596eb5538208d32a349cd5f9a68061d7`
- Our LocalCommandRouter.java: `51439c1eb56200c8bca5fd42f3b154b6cde7cc16`
- Our LocalReminderTodoRouter.java: `0acab70eb67eae9308f4cf15cdb89878c25b1ba0`
- Our MemoryStore.java: `42f8ac6ade875fba5202dbc743d737cc3fd1a98c`
- Our MemoryCommandRouter.java: `2be1648d1cd273bd223d4fdeee9f20c1484a0e8b`
- Our AccessibilityCommandRouter.java: `60830552f8b886b665eb68fc87470317891fd7ee`
- Our VoiceInputController.java: `82b6581fc98cefe8cd42ef3af6914adac822a1bc`
- Our OrbitActionEngine.java: `c1e992f0cdc829bec3434783372a6b3aee6fcb4c`
- Our OrbitLocalActionRouter.java: `7940098aaf0a59004264a986e9109ef8550b542d`
- Our LocalActionSchema.java: `a36987007ebd2275f732dcc72e51c47cccd1d786`
- Our RoutineActionCatalog.java: `66d02043ed9a8f149d807338ea41ceff68935029`

This is a source/configuration comparison, not a claim that either app has been independently installed or benchmarked on the user's phone.

## Executive conclusion

The two apps are aimed at overlapping goals but have different strengths.

- **Our JARVIS is ahead in personal-assistant workflows and safety boundaries**: dedicated reminders and To-do, routines, memory, local command routing, Smart Vault, backup/restore, and the existing action approval/policy architecture.
- **judejulius/jarvis is ahead in its integrated offline voice pipeline and general-purpose agent loop**: Sherpa-ONNX streaming ASR, wake-word detection, Kokoro on-device TTS, interruption/barge-in, a phone-agent loop, and a task-progress island.
- The reference app's offline ASR is **English Kroko**, not Bengali. Its configured Kokoro voice is not Bengali. It therefore does not solve our Bengali-first voice requirement.
- The best strategy is selective adaptation: benchmark Bengali Sherpa ASR in isolation; borrow UI/voice design patterns where they fit; do not import duplicate stores, routers, accessibility services, or an unreviewed agent loop.

## Detailed feature matrix

| Area | Our JARVIS-Mobile-Secure | judejulius/jarvis | Assessment |
|---|---|---|---|
| Platform / language | Native Android, Java-first; app minSdk 29, compileSdk 36; optional `:local` component | Native Android, Kotlin-first; minSdk 26, compileSdk 35, Java/Kotlin target 17 | Both are Android-native. Our minimum matches Android 10/API 29 exactly; reference supports older versions but its Kotlin-first architecture is not a drop-in fit for our Java-first code. |
| App identity | Existing application/package identity remains `com.orbit.assistant` for compatibility; JARVIS branding is the intended product identity | `com.jarvis.assistant` | Do not rename our package merely to match the reference; it risks upgrades, data and component compatibility. Branding can be changed separately. |
| Local command routing | Existing ordered local routing chain and deterministic command routers | FastCommandRouter for flashlight, volume, media, app launch, alarm/timer and memory aliases | Both have local fast paths. Our routing is broader and tied to existing permission/policy contracts; do not duplicate the reference router. |
| Reminders | Dedicated Reminder parser/store/router and notification/alarm behavior | Basic alarm/timer commands are present; no equivalent dedicated personal reminder workflow was identified in the reviewed implementation | Our implementation is materially stronger for the user's site-task/reminder needs. Preserve it. |
| To-do manager | Dedicated To-do store/router and TodoActivity | No comparable full To-do manager found in the reviewed source | Our advantage. Do not replace it. |
| Routines | Existing RoutineStore and RoutineActionCatalog with branch/validation work | General agent can sequence actions, but no equivalent dedicated routine store/catalog was identified | Our persistent routine model is more appropriate for recurring personal workflows. |
| Memory | Dedicated MemoryStore and MemoryCommandRouter | Agent memory for user facts and app aliases | Both have memory, but they are not equivalent. Keep our typed/persistent memory and its privacy controls; compare retention and encryption separately. |
| Voice input | Android SpeechRecognizer through VoiceInputController; offline behavior depends on Android/device recognition service and is not guaranteed by this source alone | Sherpa-ONNX streaming English Kroko ASR; Google recognizer fallback | Reference is stronger for a bundled local ASR engine, but only English in its configured model. Our current voice path does not prove offline Bengali recognition. |
| Bengali ASR | No proven integrated Bengali offline ASR yet | Reference's built-in Kroko ASR is English; upstream Sherpa publishes a separate Bengali streaming Zipformer model | Neither current integrated implementation establishes Bengali offline ASR. The separate Sherpa Bengali model is a promising candidate for our isolated benchmark. |
| Text-to-speech | Android TextToSpeech via VoiceInputController; installed voice/language and offline availability depend on handset configuration | On-device Kokoro-82M voice plus optional cloud voice providers; configured reference voice is English | Reference has a more controlled neural voice pipeline, but not a verified Bengali voice. Test the phone's offline Bengali system voice separately before choosing another model. |
| Wake word / always-on | Manual mic is the preferred default; no always-listening requirement | Wake-word detection with foreground service and continuously open microphone when enabled; `wakeEnabled` defaults true in reviewed VoiceInput source | Reference's hands-free mode conflicts with our battery/privacy default. If ever added, it must be explicit opt-in, visible, stoppable and disabled by default. |
| Speech interruption | Existing voice controller supports stopping speech and follow-up; not equivalent to a complete always-open barge-in pipeline | Shared AudioOut, stop keyword, speech interruption/barge-in and phrase-aware echo handling | Reference has a stronger integrated interruption design. Borrow the state-machine concepts, not its always-on microphone policy. |
| General agent loop | Existing OrbitActionEngine / OrbitLocalActionRouter / LocalActionSchema / RoutineActionCatalog; no standalone general AgentLoop/ToolRegistry was found in the last architecture map | PhoneAgent with LLM-driven tool loop and app/device actions | Reference is ahead in a general agent loop. Any future agent loop must call our existing action schema and approval gateway rather than create a parallel execution path. |
| Accessibility / screen control | Existing JarvisAccessibilityService and AccessibilityCommandRouter; existing policy/security tests | ScreenReader and PhoneAgent can tap, type, scroll, swipe, Back/Home and use numbered screen elements; screenshot path requires Android 11/API 30+ | Both have accessibility automation. The reference screenshot capability cannot be assumed on our Android 10 target. Retain our stricter approval and data-handling checks. |
| Sensitive-action approval | Existing JARVIS policy requires exact preview and explicit user approval before consequential data/device actions | Reference has device-unlocked checks, `ask_user`, sensitive-action regex/confirmation and prompt instructions | Our policy is deliberately stricter and should remain authoritative. Regex and LLM prompts alone are not a security boundary. |
| Screen privacy | Existing security architecture and accessibility tests; do not expose private site/customer data to models without consent | ScreenReader avoids password fields and can withhold windows containing password fields; cloud agent paths can transmit screen text to configured providers | Reference has useful defensive patterns. We should preserve password-field exclusion and minimize screen data, while applying our explicit cloud-consent rules. |
| Smart Vault / document privacy | Existing Smart Vault and image/text recognition path | No equivalent encrypted personal document vault found in reviewed source | Our advantage. Keep OCR/search separate from conversational VLM inference. |
| Backup / restore | Existing backup/restore security work and Drive-related plans | No comparable user backup/restore system found in reviewed source | Our advantage; continue security and restore-integrity testing. |
| Cloud / providers | Cloudflare Relay integration and provider fallback architecture; local commands should run before provider calls | OpenAI-compatible provider session, Gemini, Groq, OpenRouter, LM Studio/Ollama and Anthropic SDK path; optional cloud voice services | Reference has a broad provider menu. Our Relay is a more centralized policy boundary; do not add paid provider dependencies as a requirement. |
| Model download integrity | Our optional local component is separated from the main APK; future model delivery must use verified hashes and user consent | Sherpa AAR SHA-256 is pinned; model archives are downloaded separately. Reviewed ModelDownloader validates archive path traversal and stages extraction, but does not show a per-model SHA-256 verification or resumable download | Reference provides a good AAR pinning pattern and safe staged extraction. Our model manager should require signed/known hashes, resumable/cancellable downloads and explicit user action. |
| Model/storage footprint | No Sherpa model bundled in our app; no offline Bengali model currently integrated | README/model setup describes wake model ~17 MB, English ASR ~57 MB and Kokoro ~100 MB; model assets downloaded after install | Our base app stays lighter. The reference's storage footprint may fit under 2 GB free, but RAM/thermal/latency still need target-device tests. |
| UI / progress feedback | Existing assistant UI and task screens; user wants JARVIS/Anaya identity | Dedicated task island/floating progress surface with listening/working/speaking state and interruption | Reference's task-island interaction is a useful design reference. Adapt visual language to JARVIS/Anaya, not Iron Man styling. |
| Test / release evidence | Our native unit test + Java compile Run #14 passed on app-source commit `cad21df3911a99b8e16c0d04ef4209e4dc331b96`; LiteRT isolated smoke Run #16 passed; neither proves device inference | Reference CI Run #35 passed its upstream debug build, unit tests and lint; not a test of our app or our handset | CI evidence exists on both sides, but neither proves behavior on our physical Android 10 phone. |
| License / reuse | Our project has its own licensing and compatibility history | Reference repo MIT; Sherpa-ONNX Apache-2.0 | License permits review/reuse subject to notices and dependency/model licenses, but code is not copied in this audit. |

## What we should adopt, adapt, or avoid

### Adopt as a benchmark/design reference
1. **Sherpa streaming ASR lifecycle**: create recognizer once, stream microphone frames, decode incrementally, stop/release cleanly. First test the Bengali model separately.
2. **Speech interruption state machine**: stop playback immediately, cancel the current utterance safely, and allow a new user command without overlapping audio threads.
3. **Task island / progress UI**: listening, processing, speaking, waiting for approval, completed, failed and stop states. Keep our JARVIS/Anaya visual identity.
4. **Model integrity ideas**: exact dependency pin, SHA-256 verification, staging directory, canonical path validation, cleanup on failure.
5. **ScreenReader privacy patterns**: skip password fields and bound the amount of extracted screen text.

### Do not copy into our main app
1. Do not replace Reminder, To-do, Routine, Memory, Smart Vault, Accessibility or our local routers.
2. Do not add the reference app's always-listening microphone default. Manual mic remains the default.
3. Do not copy its English Kroko ASR or assume Kokoro provides Bengali.
4. Do not give an LLM direct shell, unrestricted web, arbitrary app control or a second action executor.
5. Do not weaken exact preview + explicit approval or send screen/site/customer data to a provider without permission.
6. Do not add Sherpa AAR/model weights to `:app` or `:local` until the isolated smoke, Bengali quality, memory, storage and Android 10 tests pass.

## Sherpa Bengali model: candidate facts and limits

Official Sherpa documentation lists `sherpa-onnx-streaming-zipformer-bn-vosk-2026-02-09` as Bengali and documents microphone streaming. Its unpacked model directory is about 203 MB (the encoder is about 87 MB); a Hugging Face mirror reports the encoder file as 91 MB and provides a SHA-256 for that file. The full archive SHA-256 still needs to be obtained and verified before any model download or integration.

- Official model instructions: https://k2-fsa.github.io/sherpa/onnx/pretrained_models/online-transducer/zipformer-transducer-models.html
- Official Android Java demo: https://k2-fsa.github.io/sherpa/onnx/java-api/android.html
- Official Android build guide: https://k2-fsa.github.io/sherpa/onnx/android/build-sherpa-onnx.html
- Model mirror: https://huggingface.co/csukuangfj2/sherpa-onnx-streaming-zipformer-bn-vosk-2026-02-09

The model is Bengali ASR, not bilingual Bangla-English recognition by guarantee. Its performance on Bangladeshi site noise, names, measurements, English technical terms and mixed-language commands must be measured with a local benchmark. No private site recordings should be committed.

## Verification state of the isolated Sherpa smoke harness

Created separately under `tools/sherpa-android-smoke/` with workflow `.github/workflows/sherpa-android-smoke.yml`.
- Standalone Gradle project, not included in root settings.
- Uses Sherpa AAR v1.13.8, matching the version pinned by the reference app.
- Verifies the AAR SHA-256 declared by the reference app.
- Targets minSdk 29 for compile compatibility and inspects native ABIs / Java API signatures.
- Compiles and DEXes only; no APK package/install, native initialization, microphone, model weights or inference.
- GitHub Actions run #1: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48217948131
- Run #1 failed before AAR download because of a Gradle file-dependency task-wiring error (not a Sherpa failure). The harness fix is commit `30b99dca84e846f9780890d39400976801f8b4b3`. Run #2 (`48218126147`) was still in progress at the latest check; it is not yet a pass.

## Final recommendation

Our JARVIS should remain the main product. The reference project is a strong voice/agent engineering reference, not a replacement. The next meaningful gap to close is **Bengali offline speech recognition**, and the Sherpa Bengali model should proceed only through isolated compile/runtime and target-device benchmarks. The main app architecture and user-data protections remain unchanged.


## Additional findings from the current README and agent implementation

The reference README describes more than the initial voice/phone-control comparison:
- **Three AI modes**: Auto, Online and Offline. Offline mode uses an installed on-device model; Auto routes short/simple tasks locally and harder/current tasks to cloud models.
- **Backup model failover**: it can move to another configured model mid-task and passes an action log so the next model can continue without repeating actions.
- **User-editable routines**: users can create routines with up to five actions, preview/save them, pause on failure and continue or cancel.
- **Share to Jarvis**: Android Sharesheet can send selected text for read-aloud, summary or reply drafting; its offline mode uses local model/voice assets.
- **Dynamic Island and floating bubble**: progress, stop and open-app affordances are explicitly documented.
- **Local model**: README says Offline mode uses an installed on-device model. This is a capability claim in the reference documentation; this audit did not run its local model on our target handset.

Our own local module was rechecked in `local/build.gradle` (blob `49d2b4a492a737fec5a12421ce7efa50a0b66177`): it is a separate Android application component with minSdk 29, arm64-v8a only, and `com.google.mediapipe:tasks-genai:0.10.35`. The main app intentionally does not carry this native inference runtime. So both projects have an on-device LLM path, but the packaging/integration approach differs: our runtime is isolated in a companion component; the reference exposes Offline mode inside its assistant setup. Neither README nor CI alone proves acceptable latency/RAM on this specific 4 GB Android 10 handset.

### Updated comparison points

| Additional area | Our JARVIS | judejulius/jarvis | Assessment |
|---|---|---|---|
| On-device LLM | Separate optional `:local` companion APK; MediaPipe Tasks GenAI 0.10.35; ARM64 only | README documents Offline mode with an installed on-device model | Both have a local-model direction. Ours isolates native inference from the main APK; reference has a more integrated user-facing Offline mode. Need same-device tests before judging quality/speed. |
| Online / offline routing | Cloudflare Relay/provider fallback plus local-first command routers; optional local component | Auto / Online / Offline modes and configured model failover with action handover | Reference exposes a clearer user-facing mode selector and task handover. Our Relay and local action boundaries are more central to our existing architecture. |
| Routine editor | Existing RoutineStore and RoutineActionCatalog; validation work is already present | User-editable routine builder up to five steps, preview/save, continue/cancel | Both support routines. Do not assume the reference's routine builder should replace ours; compare supported action catalog, persistence, alarms and safety tests before any UI borrowing. |
| Share-sheet workflows | No equivalent end-to-end Share-to-JARVIS flow was established in the source map used for this review | Shares selected text for read-aloud, summary or reply drafting; can work without mic/phone-control permissions | A possible future feature gap, but lower priority than reliable Reminder/To-do and Bengali voice. |
| UI language / voice language | Bengali-first product requirement; Android TTS/recognizer language depends on device setup | README documents English and Hindi interface; configured ASR is English | Neither source establishes full Bengali offline voice UX. Our product language goal is Bengali-first; Bengali ASR remains a key gap. |

The current README states the voice assets total about 175 MB (wake-word 17 MB, ASR 57 MB, Kokoro 100 MB) and describes a device-specific Kokoro pacing check. These are the reference project's published setup figures, not a benchmark on our handset. Source: https://github.com/judejulius/jarvis
