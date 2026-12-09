# Isolated LiteRT-LM compatibility smoke harness

This standalone Android application build is intentionally outside the root Gradle project:
- It is not included from the repository's root `settings.gradle`.
- It does not modify or depend on the app's `:app` or existing `:local` module.
- It pins `com.google.ai.edge.litertlm:litertlm-android:0.20.1`.
- The AAR's API classes use Java class-file version 69 (Java 25), so this harness alone uses JDK 25, Gradle 9.1.0 and AGP 9.0.0 to test the artifact. JARVIS source/target compatibility remains Java 17.
- The Java probe only references API classes and reports public constructors/methods; it never creates an Engine, loads weights, or runs inference.
- CI resolves the AAR, reports archive size/native ABI entries, prints the packaged Android manifest, runs `javap` against the exact public Java-facing API signatures, compiles the Java probe, and runs the app's `dexBuilderDebug` task to check Android DEX compatibility.
- No APK assemble/package/install task is invoked.

A successful compile/DEX task would prove build-time compatibility only. It would not prove runtime initialization, model execution, Android 10 device compatibility, Bengali quality, memory, thermal behavior, or safety.

- `LiteRtLmJavaCallbackContract.java` is a compile-only contract for the exact Java lifecycle/callback path: construct an Engine from supplied config, create a Conversation, call `sendMessageAsync(String, MessageCallback)`, type-check all three callback methods, and close/cancel resources. The method is never invoked by CI; no native initialization, model load, or inference occurs.


## Verified callback compile-contract run

- GitHub Actions Run #16: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48209878618 (job `147983076805`), successful on commit `d7c4d1d41f5c6b6b8280027562d6090e3b8ced88`.
- The Java callback contract compiled and the isolated Android DEX task completed; Gradle reported `BUILD SUCCESSFUL in 37s`.
- Compile/DEX only: the method was not invoked, and no Engine initialization, model loading, inference, APK packaging, installation, or device test occurred.
