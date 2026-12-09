# Isolated Sherpa-ONNX Android compatibility smoke harness

This is a standalone Android build used only to inspect the Sherpa-ONNX Android library:
- It is not included in the root Gradle project and does not modify `:app` or `:local`.
- It pins Sherpa-ONNX Android AAR **v1.13.8**, the exact version used by the audited `judejulius/jarvis` source.
- The AAR download is checked against SHA-256 `633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96`, the checksum declared by that reference app.
- Harness minSdk is 29 to match the JARVIS Android 10 target; compile SDK 35 and Java 17 are isolated to this project.
- CI reports the AAR size, native library ABI entries, Java API signatures and compiles/dexes a class-presence probe.
- The probe never creates an OnlineRecognizer, initializes JNI, opens the microphone, downloads or loads Bengali model weights, or performs inference.
- CI does not assemble, package, sign, install, or publish an APK.

A successful compile/DEX run proves only that the pinned AAR's Java-facing classes can be resolved and dexed in an API-29-minimum Android app. It does not prove runtime initialization, model compatibility, Bengali recognition quality, RAM/latency, thermal stability, or operation on the user's physical phone.

## Why this version?

The upstream reference app pins v1.13.8 and verifies its AAR SHA-256. Matching that artifact first makes this a controlled compatibility check rather than an unpinned upgrade experiment. Newer Sherpa versions can be evaluated separately after this baseline.

## Next gate

If the AAR passes, add a compile-only Java contract for the exact streaming recognizer construction and stream lifecycle, then run model-free Android instrumentation only if a suitable emulator is available. Bengali model weights remain out of scope until explicit approval.


## CI attempt log

- Run #1: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48217948131 — failed before downloading or inspecting the Sherpa AAR. The isolated Gradle harness incorrectly called `builtBy()` on a file dependency. This is a harness configuration error, not a Sherpa API, checksum, Android, or model failure.
- Fix commit: `30b99dca84e846f9780890d39400976801f8b4b3` — changed the AAR fetch task dependency to run before Android `preBuild`.
- Run #2: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48218126147 — triggered on the fix commit; at the latest check it had completed setup and was still running the AAR inspection/compile step. Do not treat it as passed until GitHub reports completion and the job log is reviewed.
