# JARVIS Local — কাজের রেকর্ড ও হ্যান্ডঅফ

সর্বশেষ আপডেট: 2026-12-12  
রিপোজিটরি: `sakib-s-projects/JARVIS-Mobile-Secure`  
কাজের ব্রাঞ্চ: `feature/jarvis-local-agent-2026-12-08`

> এই নথি এই ব্রাঞ্চের JARVIS Local / Android Action কাজের ধারাবাহিক রেকর্ড। নতুন কাজ শুরুর আগে এটি পড়তে হবে। কোনো পরীক্ষা বাস্তবে না চালালে তাকে Pending/Not run বলতে হবে। CI success মানে বাস্তব Android ফোনে পরীক্ষা সফল—এমন নয়।

## 0. Privacy & Security Gateway — 2026-12-12

- নতুন নথি: [PRIVACY-SECURITY-GATEWAY.md](PRIVACY-SECURITY-GATEWAY.md)।
- Android provider boundary-তে `PrivacySecurityGateway` যোগ করা হয়েছে।
- Cloud request-এ notification, memory, trusted task এবং kept-context স্বয়ংক্রিয়ভাবে বাদ যায়।
- Screen text ও image কেবল explicit attachment হলে এবং Screen Context অনুমোদিত থাকলে cloud-এ যায়।
- Local/offline provider আগের মতো স্থানীয়ভাবে কাজ করে; cloud privacy filter তার আচরণ বদলায় না।
- Relay client-এর route adapter contract অনুযায়ী `/v1/assistant`; Relay token অনুপস্থিত/৩২ অক্ষরের কম হলে request বন্ধ হয়।
- আগের Screen Read পরিবর্তনের CI: Build run #368 SUCCESS এবং Native Tests run #211 SUCCESS (commit `81b51ec2a3546365b768633bac9ad04fc83b83e6`)।
- নতুন Gateway/Relay পরিবর্তনের CI এখনো PENDING; নতুন Debug APK তৈরি বা ফোনে পরীক্ষা হয়নি।
- Staging adapter-এর existing secret/Service Binding contract ব্যবহার করার লক্ষ্য; Production deploy/secret পরিবর্তন করা হয়নি।
- পরবর্তী gate: Android unit/native tests, APK build CI, adapter contract tests, তারপর অনুমোদিত staging token দিয়ে বাস্তব Android device verification।
- Per-category sharing controls ও visible per-request data preview এখনো বাকি; gateway-কে সম্পূর্ণ privacy dashboard বলা যাবে না।

## 1. বর্তমান অবস্থা

- বর্তমান অগ্রাধিকার: **JARVIS Brain/Chat experience first; Cloud AI is the primary reasoning brain and Local AI is the lightweight Hands/offline helper**।
- Android Action System-এর non-device source/CI scope 9/9 phase সম্পন্ন; Android 10 বাস্তব-ফোন যাচাই আলাদা deferred gate।
- Voice Input (Sherpa Bengali ASR) এবং Voice Output (TTS) **Brain/Chat experience ব্যবহারযোগ্যভাবে প্রস্তুত না হওয়া পর্যন্ত স্থগিত**; parallel-এ শুরু করা হবে না।
- **Smart Vault-এর নতুন/বিস্তৃত কাজ Voice Input ও Voice Output সম্পন্ন হওয়ার পরেই শুরু হবে**; বর্তমান MemoryStore ও Backup/Restore implementation অক্ষত থাকবে।
- Local Brain-এর পূর্ণ ধাপ ও acceptance criteria: [JARVIS-LOCAL-BRAIN-ROADMAP.md](JARVIS-LOCAL-BRAIN-ROADMAP.md)।
- **নির্দিষ্ট Local AI research candidate (source of truth): `LFM2.5-230M QAD Q4_0` — প্রায় 149 MB। `Q4_K_M` (প্রায় 153 MB) এটি নয়; দুটিকে গুলিয়ে ফেলা যাবে না। এখনো download/install অনুমোদিত বা সম্পন্ন নয়; বিস্তারিত `docs/JARVIS-LOCAL-MODEL-DECISION.md`-এ।
- কাজের জন্য নির্ধারিত ব্রাঞ্চ অপরিবর্তিত: `feature/jarvis-local-agent-2026-12-08`।
- নতুন branch/PR তৈরি, Integration-এ merge, APK build বা production deploy করা হয়নি এই কাজের ধারায়।
- Android 10/API 29 বাস্তব ফোনে এই ধারার পরিবর্তনগুলো এখনো যাচাই করা হয়নি।
- সর্বশেষ যাচাইকৃত CI: Run #158, commit `4588032117f0f5242d0bb1170ef77ff54f6a37de`; Native Unit Tests ও Java Compilation (no APK) দুটোই SUCCESS।

## 2. ব্যবহারকারীর অপরিবর্তনীয় শর্ত

1. বিদ্যমান Reminder, To-do, Routine, Memory, Smart Vault, Accessibility, Backup/Restore ও action approval ব্যবস্থা অক্ষত রাখতে হবে।
2. নতুন action engine, router, tool registry বা parallel execution system তৈরি করা যাবে না।

## 3. Bengali Action / Device Control extension — 2026-12-15

- Bengali deterministic command routing was extended for relative brightness/volume, ringer modes, media controls, timers, alarms, app launch, Bluetooth, selected Settings pages, and Home navigation.
- Relative brightness/volume deltas are validated as integers in the range -100..100 (zero is rejected) before reaching the existing executor.
- Bluetooth is a platform-owned handoff on all supported API levels: ON opens `BluetoothAdapter.ACTION_REQUEST_ENABLE` for Android confirmation; OFF opens `Settings.ACTION_BLUETOOTH_SETTINGS` for the user to switch it off. JARVIS does not call `BluetoothAdapter.enable()` or `.disable()` and does not claim the state changed until the user acts.
- The safe Settings allowlist opens common system pages only (display, sound, apps, this app's notifications/info, location, battery, storage, date/time, security, privacy, accessibility, language and keyboard). It does not claim to control every Android/OEM setting.
- App launch uses the existing installed-app resolver. `GO_HOME` returns to the launcher but does not force-stop or kill the previous app; Android does not expose a general third-party force-stop API.
- Offline action execution in v0.8.5.2 uses the existing deterministic Bengali/English `LocalCommandRouter` and existing `DeviceActionExecutor`; supported deterministic commands do not require internet. The pre-existing optional semantic action-model path remains gated by model installation/readiness and strict `LocalActionSchema`; this release adds no new model, Local Brain, ASR, or TTS. Real inference on the phone remains a separate runtime gate.
- Multi-action plans remain capped at three steps, all-or-nothing, reject unrequested steps and repeated targets, and allow at most one foreground handoff as the final step.
- CI verification: Native Tests run #296 (run ID `49538153586`) SUCCESS and APK Build run #459 (run ID `49538153580`) SUCCESS on commit `007f5dd9a2f7a96b61d9a77ca7929adf15ecec3a`. The APK workflow produced artifact `JARVIS-Integration-v0.8.5.2-debug` (15,275,167 bytes). Existing `SettingsActionPlatformTest` covers the Settings allowlist and app-scoped App Info/Notifications intents; `BluetoothActionPlatformTest` covers platform handoff on API 29 and 35. No physical Android device verification is claimed.


## 4. v0.8.5.2 verification boundary — 2026-12-15

- Latest same-commit CI evidence: Native Tests #296 and APK Build #459 both SUCCESS on `007f5dd9a2f7a96b61d9a77ca7929adf15ecec3a`.
- `SettingsActionPlatformTest` already exists and exercises the fixed Settings allowlist, including app-scoped App Info and Notifications, plus unsupported-page rejection without launching an intent. This was present in the tested source; no duplicate test was added.
- `BluetoothActionPlatformTest` verifies Android-owned ON/OFF handoff on API 29 and 35. The user must confirm/operate system UI; this is not a direct adapter toggle.
- Bengali `অ্যাপ বন্ধ করো` is intentionally mapped to `GO_HOME`; execution returns to the launcher and leaves the prior app running. Force-stopping arbitrary third-party apps is not supported by Android's ordinary app API.
- Deterministic commands routed through the existing local router/executor are offline-capable. The optional semantic local action model is pre-existing and remains gated by installation/readiness; no new model/runtime was added for v0.8.5.2.
- Multi-action schema tests cover a three-step limit, four-step rejection, requested-action evidence, repeated-target rejection, and foreground handoff only as the final step. Device-level execution of multi-action scenarios is still pending.
- Bengali text command routing is covered by deterministic routing tests. Bengali speech recognition (ASR) is v0.9 and is not part of v0.8.5.2.
- Remaining gate: review/extend executor tests for app launch where the Robolectric package resolver supports a reliable installed-app fixture; then rerun Native Tests and APK Build. Physical Android validation remains deferred until all repository work and CI are complete.

## 5. Latest CI re-verification — 2026-12-15

- Latest feature-branch HEAD tested: `3407599042da79ebbb0eff39fcb911108e104371`.
- Native Tests #303 (run ID `49587991257`) SUCCESS: full app/local unit-test task and Java compilation completed.
- APK Build #468 (run ID `49587991221`) SUCCESS: unit tests, Debug APK build and artifact upload completed.
- Artifact `JARVIS-Integration-v0.8.5.2-debug`: 15,275,275 bytes; SHA-256 `6017a03fdf009ce51101cd18a39d5223b4e7ff11636eea285e1012f3ee8d524d`.
- The six v0.8.5.2 source/CI work areas (Bengali deterministic routing, Bluetooth handoff, allowlisted Settings pages, app launch/Home return, deterministic offline routing, and bounded multi-action validation) are implemented and covered by the current passing native test suite; this does not mean every feature has been exercised on a physical phone.
- Remaining physical-device gate: Android 10/API 29 validation of supported actions and permission/system UI handoffs; airplane-mode execution of deterministic offline commands; and end-to-end multi-action preview/approval/cancel/stop behavior. Optional semantic model inference remains gated on model installation/readiness and is not claimed as verified.
- Bengali ASR/microphone voice input and TTS are v0.9 scope, not v0.8.5.2 blockers. No force-stop of arbitrary apps is supported; `GO_HOME` only returns to the launcher.
- No merge, release, production deployment, secrets change, or phone action was performed.
