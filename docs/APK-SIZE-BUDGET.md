# JARVIS APK size budget

**Status:** Approved product constraint  
**Target branch:** `integration/jarvis-full-stack-0.8.5.2`

## Hard distribution limit

- The installable JARVIS APK must not exceed **300 MiB** (314,572,800 bytes).
- Prefer a smaller APK whenever possible. Do not add artificial padding or ship unnecessary assets merely to reach 200 MiB.
- The CI build must print the exact APK byte size and fail if the APK exceeds 300 MiB.
- The CI size check measures the APK file. Installed storage use is a separate measurement and must be reported separately when a real Android 10 device test is available.

## Packaging rules

1. Keep large offline AI model weights out of the base APK. Offer them as optional, user-initiated downloads after installation.
2. Keep inference runtimes and native libraries in optional components where architecture permits; do not move them into the base app without measuring the size impact.
3. Prefer Android resource/code shrinking for release builds only after compatibility and regression tests prove it safe.
4. Remove only verified-unused assets/dependencies. Do not remove Reminder, To-do, Memory, Routine, Smart Vault, Backup/Restore, accessibility, approval, or security behavior to meet the budget.
5. Any separately downloaded model must have a verified source/checksum, storage estimate, cancellation/retry handling, and clear delete/uninstall controls.
6. Report base APK size, optional model download sizes, and installed footprint as distinct values. Never describe the APK size as the installed footprint.

## Current verification status

The budget is now enforced by the GitHub Actions APK build workflow. Actual compliance is **not confirmed until that workflow completes and reports the built APK size**. No model weights are bundled by this decision, and this document alone does not change app packaging behavior.
