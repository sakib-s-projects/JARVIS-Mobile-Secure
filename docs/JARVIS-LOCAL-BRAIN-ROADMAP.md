# JARVIS Local Brain — ধাপভিত্তিক বাস্তবায়ন পরিকল্পনা

সর্বশেষ আপডেট: 2026-12-11  
Repository: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure  
Working branch: `feature/jarvis-local-agent-2026-12-08`

## 1. লক্ষ্য ও সীমা

JARVIS-এর Local Brain হবে Chat/Text interface-এ চালিত, local-first conversational intelligence layer। এটি বাংলা-first, English ও Bengali-English code-switching বুঝবে; কথোপকথনের context ধরে রাখবে; প্রয়োজন হলে structured action proposal তৈরি করবে; এবং বিদ্যমান JARVIS policy/approval/action execution পথ ব্যবহার করবে।

Target constraints: Android 10 / API 29, 4 GB RAM, ব্যবহারকারীর ফোনে 2 GB-এর কম free storage, Java-first core app, no mandatory paid API. Local Brain-এর কাজ চলাকালে Chat/Text interface-ই পরীক্ষা ও ব্যবহার পদ্ধতি। Voice Input ও Voice Output Brain completion-এর পরে আলাদা পর্যায়ে হবে।

## 2. অপরিবর্তনীয় নকশা ও নিরাপত্তা নিয়ম

1. বিদ্যমান Android Action System সম্পন্ন; এটি পুনর্লিখন বা parallel action engine/router/tool registry তৈরি করা যাবে না।
2. বিদ্যমান Reminder, To-do, Routine, Memory, Smart Vault, Accessibility ও Backup/Restore implementation অক্ষত রাখতে হবে; প্রয়োজন হলে বিদ্যমান capability-কে সীমিত interface দিয়ে ব্যবহার করতে হবে।
3. Model output untrusted data এবং কেবল proposal/structured candidate; কখনোই সরাসরি device action execute করতে পারবে না।
4. সব action proposal existing JARVIS schema, allowlist, policy, exact preview, explicit approval এবং shared `DeviceActionExecutor`-এর মধ্য দিয়ে যাবে।
5. Missing/ambiguous fields হলে clarification চাইতে হবে; অনুমান করে action তৈরি বা execute করা যাবে না।
6. Recognized local intent ব্যর্থ/অসম্পূর্ণ হলে silent cloud fallback করা যাবে না। Cloud/provider behavior existing explicit routing policy-এর বাইরে বাড়ানো যাবে না।
7. No always-listening microphone, automatic model download, model weights in APK, arbitrary shell/code execution, unrestricted file/network tools, or paid API dependency.
8. User data migration/overwrite/delete বা নতুন persistent memory schema-তে পরিবর্তনের আগে migration, backup/restore ও rollback tests বাধ্যতামূলক।
9. CI success-কে Android 10 handset success বলা যাবে না। Device-only performance/runtime gates আলাদা করে NOT TESTED থাকবে।
10. কোনো APK build/install, merge, PR, release, production deployment বা বাস্তব ফোনে action চালানো হবে না—আলাদা explicit approval ছাড়া।

## 3. বাস্তবায়নের ধাপ ও completion criteria

| # | ধাপ | কাজ | সম্পন্ন হওয়ার প্রমাণ |
|---|---|---|---|
| 1 | Existing Brain source audit | Current branch/HEAD, `:local` MediaPipe component, model interface, app-to-local boundary, chat routing, tests, dependency graph এবং বর্তমান limitations পর্যালোচনা। Duplicate implementation শনাক্ত। | Source map; existing vs missing capability matrix; risks; no unrelated code change. |
| 2 | Runtime/model feasibility benchmark | Existing MediaPipe path-কে baseline ধরে; Qwen2.5 current exports এবং পূর্বে গবেষিত Qwen3-0.6B INT4/LiteRT-LM-সহ candidates কেবল evidence-based comparison। API 29, ARM64, Java interop, license, model size, RAM/PSS, cold start, latency, token speed, unload/OOM recovery যাচাই। | Reproducible benchmark report. কোনো candidate শুধু download size বা flagship benchmark দেখে নির্বাচিত হবে না। Target handset data না থাকলে সেই gate স্পষ্টভাবে pending। |
| 3 | Local inference adapter / Chat engine | Existing supported runtime-এর উপর একটিমাত্র bounded adapter; model lifecycle load/unload/cancel; bounded context/output; error and timeout handling; Chat/Text UI থেকে prompt-response flow। Runtime বদল কেবল benchmark-এ প্রমাণিত প্রয়োজন হলে। | Unit/contract tests; successful actual inference evidence আলাদা করে; local chat path provider/network ছাড়া চলে—এমন test evidence। |
| 4 | Bengali-first conversation quality | Bengali, English, code-switching, colloquial Bengali, spelling/spacing variants, site/construction vocabulary, ambiguity, refusal/uncertainty এবং prompt injection test set। | Versioned evaluation dataset; accuracy/quality report; known limitations; no unsupported language claim। |
| 5 | Context management | Current conversation history selection, token budgeting, truncation/summarization strategy, reset/new conversation behavior, cancellation এবং bounded memory usage। | Long-conversation, context-boundary, reset, cancellation ও memory-budget tests। |
| 6 | Persistent Memory integration | Existing `MemoryStore` ও command router পুনর্ব্যবহার; model-এর memory suggestions সরাসরি persist নয়। User intent/consent, validation, retrieval relevance, deletion/update, backup/restore compatibility এবং privacy boundary যাচাই। | Read/write consent tests, retrieval tests, migration/backup compatibility tests; কোনো duplicate memory store নয়। |
| 7 | Structured Function Calling / intent-to-action proposals | Existing action catalogue/schema-র narrow mapping; strict JSON/schema validation; tool ID allowlist; typed arguments; missing-field clarification; extra/unknown tool rejection; malformed output recovery। | Bengali/English tool-call fixtures; invalid JSON, hallucinated tool IDs, prompt injection, wrong types, out-of-range values ও incomplete arguments regression tests। |
| 8 | Existing Action System integration | Proposal-কে existing routing/policy/preview/approval pipeline-এ handoff; action execution কেবল existing `DeviceActionExecutor` দিয়ে। Approval binding, cancellation, stale/replayed response, multi-action all-or-nothing behavior বজায় রাখা। | End-to-end contract tests; exact preview/approval proof; no direct model-to-executor path; existing Action System regression suite green। |
| 9 | Offline, reliability, privacy & resource hardening | Airplane/offline tests; provider/network call assertions; process death/restart; model load/unload; low-memory/OOM recovery; storage exhaustion; bounded logs; sensitive data redaction; model file integrity/checksum; resumable/cancellable user-initiated download policy (যদি প্রয়োজন হয়)। | Security/reliability test matrix, measured resource report, no silent network fallback, known-risk register। |
| 10 | Local AI acceptance & handover | Local AI helper-এর সব আগের gates, test failures, CI exact SHA, unresolved device-only gaps ও operating instructions একত্রে যাচাই; Cloud AI remains primary brain। | Acceptance checklist fully evidenced; latest required CI green; remaining device-only gates honestly listed; Local AI track marked COMPLETE only if all agreed required gates pass। |

## 4. Test strategy

- প্রতিটি ধাপে আগে source review ও focused regression tests; তারপর full relevant native unit tests এবং Java compilation (no APK)।
- GitHub Actions result অবশ্যই exact commit SHA-র সঙ্গে মিলিয়ে যাচাই করতে হবে। Failed run-এর কারণ সংশোধন ছাড়া test বাদ/skip করে green করা যাবে না।
- Text evaluation-এ Bengali, English, code-switch, multi-turn context, memory recall, ambiguity, site task/reminder extraction, structured action, malformed output এবং adversarial prompt থাকবে।
- Runtime test-এ cold/warm inference, load/unload, response latency, peak RAM/PSS, token throughput, crash/OOM recovery এবং offline network isolation থাকবে।
- Actual model inference, target Android 10 device performance এবং native behavior—এগুলো compile/DEX success দিয়ে প্রমাণিত নয়।
- Test result table-এ PASS / FAIL / NOT RUN / DEVICE VALIDATION REQUIRED আলাদা করে লিখতে হবে।

## 5. Model/runtime decision policy

- Existing optional `:local` component currently uses MediaPipe GenAI 0.10.35 and Qwen 2.5 exports; preserve it as the baseline until measured evidence says otherwise.
- Qwen3-0.6B INT4 + LiteRT-LM is a benchmark candidate only; published peak memory on newer hardware indicates material 4 GB RAM risk.
- FunctionGemma-270M is a specialist function-calling candidate only, not the general chat brain; test only if the selected chat model fails strict structured-output tests.
- LFM2.5-350M is a comparison candidate only; verify exact language coverage and license before use.
- No second inference runtime, model download, dependency or model weight is approved merely by this roadmap.
- Model files, if later approved, stay outside APK/assets, are user-initiated, size/hash verified, resumable/cancellable and unloadable.

## 6. Delivery order — fixed by the user

1. **Usable JARVIS Brain first:** Cloud AI remains the primary reasoning brain; complete the current Chat/Text experience and the supporting Local AI/Hands work, then let the user start using JARVIS.
2. **Voice Input, then Voice Output:** only after the Brain/Chat experience is formally ready for use. Bengali ASR and TTS have their own runtime, language, device and safety tests; no parallel voice work while Local Brain fixes are active.
3. **Smart Vault after Voice:** new/broader Smart Vault secure-memory development starts only after Voice Input and Voice Output are complete. Existing MemoryStore, Backup/Restore and related working features must not be removed or unnecessarily rewritten in the meantime.
4. **Incremental improvement:** after JARVIS is in use, add capabilities gradually based on real usage and verified need.

Sherpa Bengali ASR remains paused until the Brain/Chat stage is complete. Smart Vault is a later product phase, not a blocker for first JARVIS use.

## 7. Current status at plan creation

- Cloud AI: primary reasoning Brain in the agreed three-part architecture; retain existing configured providers and explicit provider-routing policy.
- Local AI / Hands: **IN PROGRESS — source audit completed; P1 fixes and feasibility evidence are next**. Existing MediaPipe local component and benchmark research exist; no actual candidate model inference has been established by the research notes.
- Voice Input: **DEFERRED until Brain/Chat stage is ready for use**.
- Voice Output: **DEFERRED until Brain/Chat stage is ready for use**.
- Smart Vault: **DEFERRED until both Voice Input and Voice Output are complete**; preserve existing Memory and Backup/Restore code.
- This plan records intended work, not completed implementation or test results. The user's delivery goal is to start using a working JARVIS Brain first, then add Voice, then expand Smart Vault, and improve JARVIS incrementally.
