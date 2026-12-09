# LiteRT-LM Android Compatibility — Evidence Addendum

Review date: 2026-12-08
Repository: `sakib-s-projects/JARVIS-Mobile-Secure`
Branch: `feature/jarvis-local-agent-2026-12-08`
Scope: compatibility research plus an isolated, non-packaging Gradle smoke harness.

## New findings

### 1. Current LiteRT-LM release and API support

- The official LiteRT-LM repository lists v0.20.1, released 2026-12-03, as the newest release visible during this review.
- The official Android guide describes the Android/JVM API as a **Kotlin API**. It documents `Engine`, `Conversation`, synchronous `sendMessage`, and callback-based `sendMessageAsync`; the Flow overload is Kotlin-coroutine based.
- The project README lists stable language APIs as Kotlin, C++, and Python; Swift and JavaScript are preview/community routes. It does not list a stable Java API.
- Java can often interoperate with JVM bytecode, but that alone does not prove that the Kotlin-first Android AAR can be cleanly consumed from this Java-only Android project without Kotlin runtime/compiler/plugin constraints. A Java API-surface probe is now present in the isolated harness; compilation is pending a verified Actions run.
- The Android Developers sample skill explicitly states that the **0.18.0** Android AAR declares minSdk 24. JARVIS minSdk 29 is above that declared floor. The current 0.20.1 AAR's exact manifest minSdk and transitive dependency requirements have not been independently inspected; do not generalize the 0.18.0 metadata to every later release.
- Do not use `latest.release` in a reproducible JARVIS build. A future isolated test must pin an exact version (initial candidate: 0.20.1), inspect the resolved AAR manifest/POM and native ABIs, and record artifact hashes.

### 2. Backend and runtime constraints

- The official Android guide documents CPU and GPU backends. GPU use requires optional manifest declarations for `libvndksupport.so` and `libOpenCL.so`; their presence/operation on the target Android 10 phone is unknown.
- CPU is the only acceptable baseline for the first isolated compatibility test. GPU must remain optional and capability-gated.
- LiteRT-LM source-build instructions for Android currently call for NDK r28b or newer. This is relevant if building from source; it does not prove that a prebuilt Maven AAR will work on the target handset.
- Model loading may take up to about 10 seconds per Google's guide and must not block the UI thread. Engine and Conversation need explicit lifecycle/close handling.

### 3. SmolVLM2 model/runtime pin

- The current SmolVLM2-500M artifact measured in its model-card notes is 363,085,824 bytes and was benchmarked with LiteRT-LM v0.19.0.
- Its model history says the external-weights artifact needs LiteRT-LM 0.19.0 or later; earlier 0.18.0/0.18.1 Android GPU builds had a known external-weights issue.
- This is a model compatibility floor, not proof that the model works with every later runtime, API 29, or JARVIS's target device.
- The cited handset measurements are on newer Android devices. They must not be presented as Android 10 / 4 GB device results.

### 4. VisionPsy clarification

- The dedicated VisionPsy llama.cpp inference README explicitly documents both a CPU build (`BACKEND=cpu`) and a CUDA build. Therefore, it is inaccurate to say that this specific inference README requires CUDA for all use.
- It still requires a **patched llama.cpp fork**, two separate GGUF files (language model + vision projector), and does not provide a reproducible Android NDK/API-29 build procedure in the reviewed instructions.
- Decision remains **NO-GO for JARVIS integration** until an Android ARM64 build, image-projector path, Java/native bridge, and target-device memory/thermal tests are demonstrated.

## Updated decision

| Item | Current decision |
|---|---|
| LiteRT-LM 0.20.1 Android AAR | Candidate for isolated dependency/ABI inspection only; exact AAR metadata and Java consumption unverified |
| Java adapter | Must compile in an isolated smoke-test module before any integration decision |
| CPU backend | First test baseline |
| GPU backend | Optional only; device capability unknown |
| Qwen3-0.6B INT4 | Benchmark candidate only; high RAM risk |
| SmolVLM2-500M | VLM comparison candidate; runtime floor 0.19.0, target device unverified |
| VisionPsy Flash | No-go pending Android ARM64/NDK proof |

## Next safe engineering step

The isolated compatibility-only Gradle smoke-test module has been prepared on the experimental branch. It is configured to:
1. Keep the dependency out of `:app` and the existing `:local` component.
2. Pin LiteRT-LM 0.20.1 (never `latest.release`).
3. Inspect the resolved AAR manifest, POM/transitives, native library ABI list, and minimum SDK.
4. Compile a minimal Java-facing adapter against the documented callback API, without adding model weights.
5. Run dependency resolution and Java compilation only; do not assemble/package an APK, install anything, or alter existing JARVIS features.
6. Stop and report any Kotlin metadata/runtime conflict rather than adding plugins or upgrading project-wide Kotlin/AGP versions without review.

The harness and pinned dependency declaration have been added only under tools/litertlm-smoke; they are not included in the root project and do not affect :app or :local. The workflow has not yet produced a verifiable run. Dependency resolution, AAR inspection, and Java compilation remain PENDING, not PASS.

## Sources

- LiteRT-LM Android guide: https://ai.google.dev/edge/litert-lm/android
- LiteRT-LM releases: https://github.com/google-ai-edge/LiteRT-LM/releases
- LiteRT-LM README / supported API status: https://github.com/google-ai-edge/LiteRT-LM
- Android Developers LiteRT-LM skill (0.18.0 AAR minSdk 24): https://github.com/android/skills/tree/main/device-ai/litert/litert-lm
- SmolVLM2 model card: https://huggingface.co/litert-community/SmolVLM2-500M
- SmolVLM2 measurements: https://huggingface.co/litert-community/SmolVLM2-500M/blob/main/MEASUREMENTS.md
- VisionPsy patched llama.cpp inference README: https://github.com/tether-ai-research/qvac-visionpsy-nano/tree/main/llama-cpp-inference

## Explicit non-actions

- No Gradle dependency, Kotlin plugin, runtime, native library, or model was added.
- No app source, Reminder, To-do, Routine, Memory, Smart Vault, Accessibility, or MediaPipe Local implementation was changed.
- No APK was built or installed; no emulator/handset inference test was run.
- No merge, release, or production deployment was performed.


## Harness implementation record

- Isolated project: `tools/litertlm-smoke/`; not included by root settings.
- Pinned dependency: `com.google.ai.edge.litertlm:litertlm-android:0.20.1`.
- Java API surface probe: `LiteRtLmJavaApiProbe.java`; compile-only, reflection-based report, no model load.
- Workflow: `.github/workflows/litertlm-android-smoke.yml`; compile task and AAR inspection only, no APK packaging.
- Workflow commit: `969a316023c52ed1af49ce237fd3b8b46fb060da`.
- Last checked: no associated push workflow run or commit status returned. All test outcomes are pending.


## CI attempt and correction

- Run #1 failed before Gradle execution because the Android SDK setup action attempted to install obsolete package `tools`: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48116571751
- Workflow corrected in commit `98f77cc20119e64d54af9664f4bd852884cecf59` to use the runner's preinstalled SDK, accept licenses, and install only Android 36 platform/build-tools.
- Harness README added in `tools/litertlm-smoke/README.md`.
- The failure was CI environment setup only. Dependency resolution, AAR manifest/transitive/ABI inspection, and Java compilation remain unverified. A corrected run has not yet appeared; no PASS is claimed.


## Verified CI update — 2026-12-09

The earlier statements above that the smoke run was pending are superseded by the verified result below.

- Successful run #10: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48208407652
- The job log contains `compileDebugJavaWithJavac`, `dexBuilderDebug`, and `BUILD SUCCESSFUL`.
- Resolved AAR: `litertlm-android-0.20.1.aar`, 10,069,733 bytes.
- Native libraries present: `jni/arm64-v8a/liblitertlm_jni.so` and `jni/x86_64/liblitertlm_jni.so`.
- This proves the isolated harness's Java compile and Android DEX build tasks completed. It does not prove Engine initialization, inference, Android 10 runtime behavior, or target-phone resource use.
- No APK assemble/package/install task or physical-device test was performed.

## Next inspection increment

A further isolated CI-only inspection has now been added:
- `inspectLiteRtLmApi` prints the AAR's packaged Android manifest and uses JDK 25 `javap` to inspect public signatures for Engine, EngineConfig, Conversation, Message, and MessageCallback directly from the pinned AAR's `classes.jar`.
- The smoke workflow now invokes that task in addition to the existing compile/DEX/AAR checks.
- These new checks are **PENDING** until a new GitHub Actions run completes and its logs are inspected.
- This remains outside the root Gradle project; no JARVIS app or Local module dependency has been changed.


## CI failure diagnosis and correction — 2026-12-09

- Run #12 completed successfully on commit `f87fd644055144c90af03a0c1059f8e940330c35`; it validated the preceding isolated harness changes.
- Runs #13 (`0298d0b03796d2d61b21c5246002810741ac7d43`) and #14 (`e927921af7cb395c20622fc8510b2f50632964ac`) both failed in the new `inspectLiteRtLmApi` task, not during dependency resolution, Java compilation, AAR inspection, or Android DEX.
- Exact failure: Gradle 9.1 task closure could not resolve the legacy `exec()` method used to launch `javap`.
- Useful evidence was still emitted before failure: the pinned AAR manifest declares `minSdkVersion=24`; the AAR contains `arm64-v8a` and `x86_64` JNI libraries; Java compile completed.
- Corrected the inspection task to launch `javap` using JDK `ProcessBuilder`, capture its output, and fail on a non-zero exit code. This avoids the unsupported task-level `exec()` call.
- Fix commit: `4e32cafebe79a1e8b3d7c485a492be0447fa6e8a`.
- The post-fix workflow result is pending; no API-signature inspection success is claimed yet.


## Post-fix verified API inspection — Run #15 — 2026-12-09

This section supersedes the pending status in the earlier harness and CI notes above.

- Run #15: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48209304609
- Job `147981154271`: `completed / success`; all job steps completed successfully.
- The log confirms `:compileDebugJavaWithJavac`, `:dexBuilderDebug`, AAR inspection, manifest inspection, and `inspectLiteRtLmApi`; final Gradle output: `BUILD SUCCESSFUL in 36s`.
- Pinned artifact: `com.google.ai.edge.litertlm:litertlm-android:0.20.1`; AAR size 10,069,733 bytes.
- Packaged AAR manifest explicitly declares `minSdkVersion=24`; JARVIS minSdk 29 is above this library floor.
- Native payload contains `jni/arm64-v8a/liblitertlm_jni.so` and `jni/x86_64/liblitertlm_jni.so`.

### Public Java/JVM API evidence from the exact AAR

The JDK 25 `javap -public -s` output confirms these public signatures in the pinned artifact:

- `Engine(EngineConfig)`, `initialize()`, `isInitialized()`, `createConversation(ConversationConfig)`, and `close()`.
- `EngineConfig` has public Java-visible constructors, including shorter overloads ending with `String`, `Backend`, and nullable boxed parameters.
- `Conversation` exposes synchronous `sendMessage(String)` and overloads, plus callback-based `sendMessageAsync(String, MessageCallback)` and overloads.
- The callback interface is Java-visible with `onMessage(Message)`, `onDone()`, and `onError(Throwable)`.
- Conversation exposes `close()` and `cancelProcess()`.
- Flow-returning overloads also exist, but a Java adapter can avoid those and use the callback overload.

**Interpretation:** a Java source file can compile against the pinned AAR, and the inspected public surface contains a callback-based Java-callable route. This resolves the earlier uncertainty about whether a Java-first adapter is feasible at the compile/API-surface level. It does not establish a complete production adapter or runtime success.

### Updated decision

| Check | Result |
|---|---|
| Exact AAR dependency resolution | PASS in isolated harness |
| AAR manifest minSdk inspection | PASS — 24 |
| ARM64 JNI presence | PASS |
| Java compile against pinned AAR | PASS |
| Android DEX build task for isolated harness | PASS |
| Public Engine / Conversation / callback signatures | PASS |
| Engine initialization without model weights | NOT TESTED |
| Model inference / streaming behavior on device | NOT TESTED |
| Android 10 physical handset compatibility | NOT TESTED |
| RAM, latency, thermal, lifecycle and unload behavior | NOT TESTED |

### Next safe step

Keep the dependency isolated. The next increment may be a compile-only Java adapter contract test that exercises the public type signatures and callback wiring without initializing Engine, loading weights, packaging an APK, or changing the main app. Any runtime test must remain separately gated and must not add the dependency to `:app` or `:local` without a new review and explicit approval.

### Explicit non-actions

No model weights were downloaded; no Engine was initialized; no inference was run; no APK was assembled, packaged, installed, or released; no physical device or emulator test was performed. No root app, `:local`, Reminder, To-do, Routine, Memory, Smart Vault, Accessibility, or existing MediaPipe component was changed. No merge or production deployment was performed.


## Java callback compile-contract increment — 2026-12-09

- Added `tools/litertlm-smoke/src/main/java/com/jarvis/smoke/litertlm/LiteRtLmJavaCallbackContract.java`.
- The compile-only method type-checks the Java-facing Engine constructor, Conversation creation, `sendMessageAsync(String, MessageCallback)`, callback methods `onMessage` / `onDone` / `onError`, cancellation, and resource close calls.
- The method is not called by CI. The smoke workflow still runs compile and DEX tasks only; it does not initialize native Engine code, load weights, run inference, assemble/package an APK, or install anything.
- Verified GitHub Actions Run #16: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48209878618 (job `147983076805`), completed successfully on commit `d7c4d1d41f5c6b6b8280027562d6090e3b8ced88`.
- The job log confirms the callback contract was included in `:compileDebugJavaWithJavac`, the isolated app DEX task `:dexBuilderDebug` completed, and Gradle ended with `BUILD SUCCESSFUL in 37s`.
- This is compile/DEX evidence only. The contract method was not invoked: no Engine initialization, native runtime execution, model load, inference, APK packaging, installation, emulator, or physical-device test occurred.
- No main app or `:local` source was changed; no merge or deployment occurred.
