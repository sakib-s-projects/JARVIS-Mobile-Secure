# JARVIS Offline Model Runtime Compatibility Review

Review date: 2026-12-08  
Branch: `feature/jarvis-local-agent-2026-12-08`  
Status: static review only — no runtime/model added; no build or device inference performed.

## 1. Scope and current project facts

Inspected the feature-branch Gradle and Android manifest files:

- Root project includes `:app` and `:local`.
- Android Gradle Plugin: 8.10.1; Gradle wrapper: 8.11.1.
- Both modules use compileSdk 36, targetSdk 36, minSdk 29 and Java source/target compatibility 17.
- `:app` uses namespace/application ID `com.orbit.assistant`; its comments explicitly keep native inference libraries out of the main APK.
- `:local` uses namespace/application ID `com.orbit.assistant.local`, packages only `arm64-v8a`, and currently depends on `com.google.mediapipe:tasks-genai:0.10.35`.
- The existing Local component is a separately installed optional component. This review does not replace it or modify its dependency graph.
- The project is Java-first. No Kotlin Android plugin or LiteRT-LM dependency was found in the inspected module build files.

This is a source/configuration inspection. It does not establish the actual handset ABI, available OpenCL driver, available RAM, runtime loading behavior, or model quality.

## 2. LiteRT-LM compatibility

### Android API level

Google's Android skill for LiteRT-LM documents the 0.18.0 Android AAR with minSdk 24. That declared minimum is below JARVIS's API 29. Google's current Android guide documents the Kotlin API and Maven artifact, but does not state a minimum SDK for every later AAR release on the page.

**Assessment:** API 29 is not an obvious blocker, but the exact pinned AAR version and its transitive/native requirements still need an isolated Gradle/manifest check. Do not infer that every later version is automatically compatible from the 0.18.0 declaration.

### Java-first integration

The official Android API is Kotlin-first. It exposes JVM classes and includes a callback overload for asynchronous message delivery, so a Java adapter may be feasible. However, the documented end-to-end Android sample is Kotlin-based; Java source compatibility, coroutine/Flow avoidance, R8 behavior, and transitive dependency footprint have not been proven in this repository.

**Assessment:** feasible in principle, not verified. Prefer a tiny Java-facing adapter around one long-lived Engine/Conversation, rather than creating an Engine per prompt. Do not add the Kotlin plugin solely on assumption.

### Native backend / ABI

The current `:local` module is ARM64-only. LiteRT-LM's Android GPU path requires optional native-library declarations for `libvndksupport.so` and `libOpenCL.so`; the official guide also describes CPU backend use. The target phone's GPU/OpenCL support is unknown.

**Assessment:** arm64-v8a is directionally aligned, but CPU must be the baseline. GPU is optional and must be capability-checked; do not assume OpenCL exists or works on this Android 10 handset.

### Text artifact: Qwen3-0.6B INT4

- Current recommended dynamic INT4 LiteRT artifact: about 328 MiB; GPU composite path requires LiteRT-LM 0.19.0 or newer.
- Model-card benchmark reports approximately 1.924–1.929 GiB peak RSS on a Pixel 8a for a 1,355-token prompt, 256 generated tokens and a 2,048-token KV cache.
- This is a modern test phone, not the target phone. It is enough to flag material memory risk on a 4 GB handset; download size is not runtime memory.
- A separate Qwen3 INT4 community artifact is about 329 MiB with a 1,280-token KV cache and includes a no-think variant, but no target-device measurements establish it as safe.

**Assessment:** keep as the first text benchmark candidate only. Start with short prompts, short output caps, CPU, and a strict available-RAM gate. It is not approved for installation or integration.

## 3. Vision runtime compatibility

### VisionPsy-Nano-460M-Flash

- Its GGUF distribution requires both a text GGUF and a SigLIP2 `mmproj` file.
- The project explicitly uses a patched llama.cpp fork, not stock upstream.
- The published inference instructions show CPU and CUDA builds, but do not provide an Android NDK/API-29 build recipe for the patched fork.
- The model card declares English; Bengali visual QA is not established.
- Published newer-phone CPU measurements are not evidence for this handset.

**Assessment: NO-GO for JARVIS integration at present.** The missing reproducible Android ARM64 build/runtime path is a blocking compatibility gap. Do not try to substitute stock llama.cpp without proving support for the model's architecture and projector.

### SmolVLM2-500M LiteRT-LM

- Apache-2.0 model artifact, approximately 363 MB; single-image VQA, 512x512 input and 2,048-token context.
- The model card documents use through Google AI Edge Gallery on Android.
- Its cited Android measurements are Galaxy S26 / Android 16: around 0.90 GB CPU process peak; GPU process RSS around 0.43 GB plus a separately reported GPU allocation increase around 0.83 GB.
- The card documents known version-specific external-weight/GPU runtime issues and recommends one image per conversation.

**Assessment:** best current VLM comparison candidate for a standard LiteRT-LM route, but not proven for API 29 or this phone. It is not automatically safer than VisionPsy on RAM.

### LFM2.5-VL-450M

- LiteRT-LM conversion is around 0.41–0.42 GB for current INT4 files.
- The model card reports a distinct `lfm-open-license-v1.0` license rather than Apache-2.0.
- The published notes describe version-specific GPU graph/runtime caveats.

**Assessment:** retain as a secondary benchmark candidate only after license review. Not selected for first implementation.

## 4. Compatibility matrix

| Candidate | API 29 evidence | ARM64 evidence | Java-first fit | Memory evidence | Decision |
|---|---|---|---|---|---|
| LiteRT-LM 0.18.0 AAR | Android skill states minSdk 24 | Android runtime exists; verify exact AAR packaging | Kotlin-first; Java adapter untested | Depends on model/backend | Isolated compatibility test only |
| Qwen3-0.6B INT4 | Model targets Android; exact handset/API not tested | ARM64 Android runtime path documented generally | Adapter untested | ~1.9 GiB RSS in one long-prompt Pixel 8a test | Text benchmark candidate, high RAM risk |
| VisionPsy Flash GGUF | No patched-fork API-29 proof found | No patched-fork Android ARM64 recipe found | Native C/C++ bridge required | Newer-phone CPU data only | NO-GO until Android build proof |
| SmolVLM2-500M | Android Gallery path documented; API 29 not established | Android arm64 test evidence on Android 16 | Kotlin-first LiteRT-LM | ~0.90 GB CPU peak on Galaxy S26 | VLM comparison candidate |
| LFM2.5-VL-450M | Android/LiteRT-LM route documented; API 29 not established | Exact handset not tested | Kotlin-first LiteRT-LM | ~0.5 GB published CPU peak on newer phones | Secondary, license review |

## 5. Recommended safe next step

1. Do not touch `:app` or the existing `:local` runtime yet.
2. If a separate test APK is later authorized, create an isolated throwaway benchmark module/branch that contains no existing JARVIS actions, data stores, or permissions beyond what inference needs.
3. First test the exact LiteRT-LM AAR on API 29 with a tiny known-compatible model, Java callback adapter, CPU backend, and no model auto-download.
4. Only then test the selected Qwen artifact with the benchmark fixtures and strict RAM/load/unload limits.
5. For vision, test SmolVLM2 through the same isolated LiteRT-LM path before attempting the patched VisionPsy fork. Do not use model output to certify construction/structural safety or replace Smart Vault OCR.
6. Any later model output remains untrusted text/proposals. All actions must still pass the existing JARVIS routing, preview, and explicit approval gates.

## 6. Explicit non-actions and limitations

- No dependency, plugin, runtime, native library, model weight, or APK was added.
- No model download or inference was run.
- No emulator or physical Android 10 device test was run.
- No source code in Reminder, To-do, Routine, Memory, Smart Vault, Accessibility, or the existing MediaPipe Local component was changed.
- No APK build/install/release, merge, or production deployment was performed.

## 7. Sources

- Google LiteRT-LM Android guide: https://ai.google.dev/edge/litert-lm/android
- Android Developers LiteRT-LM skill (AAR minSdk 24 for 0.18.0): https://github.com/android/skills/tree/main/device-ai/litert/litert-lm
- Qwen3-0.6B LiteRT model card and memory measurements: https://huggingface.co/litert-community/Qwen3-0.6B
- Qwen3-0.6B INT4 variants: https://huggingface.co/litert-community/Qwen3-0.6B-int4
- VisionPsy patched llama.cpp inference instructions: https://github.com/tether-ai-research/qvac-visionpsy-nano/tree/main/llama-cpp-inference
- VisionPsy Flash GGUF card: https://huggingface.co/qvac/VisionPsy-Nano-460M-Flash-GGUFs
- SmolVLM2-500M LiteRT-LM card and Android 16 measurements: https://huggingface.co/litert-community/SmolVLM2-500M
- LFM2.5-VL-450M LiteRT-LM card: https://huggingface.co/litert-community/LFM2.5-VL-450M


## 8. Verified LiteRT-LM 0.20.1 isolated smoke result — 2026-12-09

This section updates the earlier statement that the exact AAR and Java consumption were unverified. The test remains isolated and does not change the runtime decision for the app.

- GitHub Actions Run #15 succeeded: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48209304609
- The isolated harness completed Java compilation, Android `dexBuilderDebug`, AAR inspection and public API signature inspection.
- Exact AAR manifest declares minSdk 24, below JARVIS's minSdk 29.
- AAR includes ARM64 and x86_64 JNI libraries.
- `javap` confirms Java-visible `Engine`, `EngineConfig`, `Conversation`, and `MessageCallback` signatures. In particular, callback overloads `sendMessageAsync(String, MessageCallback)` and callback methods `onMessage`, `onDone`, and `onError` are present.
- This proves build-time Java/API-surface feasibility in the isolated harness, not successful Engine initialization or model inference.

**Revised assessment:** LiteRT-LM 0.20.1 has passed isolated dependency resolution, Java compile, DEX task, minSdk/ABI inspection, and public Java-callable API inspection. It remains **not approved for app integration** pending a separately authorized runtime test, model-specific compatibility, resource measurements, and target Android 10 device validation. No APK was assembled or installed.
