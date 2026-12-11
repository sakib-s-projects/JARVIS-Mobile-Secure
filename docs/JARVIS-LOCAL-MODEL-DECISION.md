# JARVIS Local Model Decision — exact candidate record

সর্বশেষ আপডেট: 2026-12-11  
Repository: `sakib-s-projects/JARVIS-Mobile-Secure`  
Working branch: `feature/jarvis-local-agent-2026-12-08`

## নির্বাচিত research candidate — নাম হুবহু এভাবেই ব্যবহার করতে হবে

**LFM2.5-230M QAD Q4_0 — approximately 149 MB**

- Model family: Liquid AI LFM2.5
- Size/variant: 230M, QAD Q4_0 GGUF
- Approximate model file size: 149 MB
- Intended role: optional, lightweight Local Hands semantic helper / offline fallback only.
- It is not JARVIS's primary reasoning Brain and must not replace Gemini, OpenAI, or other configured cloud AI providers.
- Android platform APIs, deterministic command routers, and the existing Action System remain the first-choice Local Hands implementation.

## Do not confuse these variants

| Exact variant | Approx. file size | Decision |
|---|---:|---|
| **LFM2.5-230M QAD Q4_0** | **149 MB** | **The candidate recorded by the user** |
| LFM2.5-230M Q4_K_M | 153 MB | Different quantization variant; not the selected candidate |

Never shorten the decision to “Q4 model” or substitute Q4_K_M when referring to the selected candidate. Always preserve the exact string **QAD Q4_0**.

## Constraints and current status

1. This is a research candidate, not an approved installation.
2. No model weights have been downloaded or installed.
3. No APK build, model bundling, deployment, or phone-side action is authorized by this record.
4. The app's additional storage budget remains a hard maximum of 200–300 MB. The 149 MB model file alone does not prove the complete runtime fits; runtime libraries, buffers, cache, and temporary download space must also be measured.
5. Target device constraints: Android 10 / API 29, 4 GB RAM, and previously reported less than 2 GB free internal storage.
6. Bengali support/quality is not established by the official model language list. Bengali and Bengali-English command quality must be evaluated rather than assumed.
7. No target-phone measurements exist yet for model load time, inference latency, RAM/PSS, thermal behavior, battery impact, or stability.
8. The candidate may be reconsidered only after the model-free Local Hands work is complete and a measured benefit is demonstrated. If the complete runtime cannot meet the storage/RAM/device gates, do not install it.

## Mandatory rule for future sessions

Before making any local-model recommendation or code change, read this file and `docs/JARVIS-LOCAL-AGENT-STATUS.md`. Treat the exact candidate above as the sole current research candidate unless the user explicitly changes the decision. Do not silently replace it with Q4_K_M or another model.

This record documents the user's model choice and guardrails; it does not claim benchmark or device-test success.
