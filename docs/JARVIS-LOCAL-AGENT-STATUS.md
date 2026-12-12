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