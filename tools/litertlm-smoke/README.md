# Isolated LiteRT-LM compatibility smoke harness

This standalone Android library build is intentionally outside the root Gradle project:
- It is not included from the repository's root `settings.gradle`.
- It does not modify or depend on the app's `:app` or existing `:local` module.
- It pins `com.google.ai.edge.litertlm:litertlm-android:0.20.1`.
- The Java probe only references API classes and reports public constructors/methods; it never creates an Engine, loads weights, or runs inference.
- The CI workflow resolves the AAR, reports archive size/native ABI entries, and compiles Java source only.
- No APK assemble/package/install task is invoked.

A successful CI compile would prove dependency resolution and compile-time Java visibility only. It would not prove runtime initialization, model execution, Android 10 device compatibility, Bengali quality, memory, thermal behavior, or safety.
