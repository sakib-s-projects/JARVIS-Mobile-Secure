# JARVIS Small Offline Model & Vision Model Research

Research date: 2026-12-08
Repository: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure
Branch: `feature/jarvis-local-agent-2026-12-08`
Status: research only — no model/runtime added, no model weights downloaded.

## 1. Device and project constraints

- Target device: Android 10 (API 29), 4 GB RAM, less than 2 GB free storage.
- Core app remains Java-first; current optional Local component already uses MediaPipe GenAI.
- Existing Reminder, To-do, Routine, Memory, Smart Vault, and Accessibility implementations must remain intact.
- No always-listening microphone, mandatory paid API, model in APK/assets, silent network fallback, or automatic tool execution.
- Model downloads, if later approved, must be user-initiated, resumable/cancellable, SHA-256 and size verified, stored outside the APK, and unloadable.
- All model-generated actions remain untrusted proposals and must pass the existing JARVIS policy/preview/explicit approval path.

## 2. Small text model findings

### Candidate A — Qwen3-0.6B (preferred first text-model benchmark)

- Official model card: https://huggingface.co/Qwen/Qwen3-0.6B-GGUF
- License: Apache-2.0.
- Qwen states support for 100+ languages/dialects and multilingual instruction following. This is a useful Bengali candidate, not proof of strong colloquial Bengali or Bengali-English code-switching on this phone.
- Android/LiteRT conversion: https://huggingface.co/litert-community/Qwen3-0.6B
- The current dynamic INT4 artifact is 328 MiB; the INT8 artifact is 586 MB. The current INT4 export requires LiteRT-LM 0.19.0+ for its GPU composite operations. Older 0.18.0/0.18.1 builds have documented external-weight/GPU issues.
- Critical resource warning: the model card reports approximately 1,924–1,929 MiB peak RSS on a Pixel 8a for a 1,355-token prompt, 256 generated tokens and 2,048-token KV cache. The older export reports about 1,495–1,580 MiB under the same test. These are newer phones, not the user's device, but they show that a 328 MiB download does NOT mean 328 MiB runtime memory.
- Google Android's LiteRT-LM Kotlin guide says its Android AAR minSdk is 24, so API 29 is not excluded by that declared minimum. The guide is for a Kotlin Android project and its text-LLM example does not cover image/audio/tool calling. JARVIS is Java-first; dependency/interop and transitive footprint still need a controlled build test.
- Decision: best candidate for a *small text-model benchmark*, but not approved for integration or user download. Start with a short context, low generation cap, CPU fallback, and explicit memory/load/unload measurement. Do not run alongside the existing local model.

### Candidate B — FunctionGemma-270M (specialist, not general chat)

- Intended for function calling and structured action output, not a replacement for the main conversational model.
- Google reports improved task-specific function-call performance after fine-tuning on its Mobile Actions dataset; that result does not establish out-of-box JARVIS performance or Bengali ability.
- Decision: keep as a later action-parser experiment only if Qwen3's constrained JSON/tool-call output fails the test set. Any output is a proposal; JARVIS approval policy remains authoritative.

### Candidate C — LFM2.5-350M

- Small model family with compact quantized/runtime artifacts; useful as a latency/storage comparison.
- The model's language coverage and license terms need separate exact revision review before adoption; do not infer Bengali support from model size or family name.
- Decision: secondary benchmark candidate, not first choice.

## 3. Vision-language model findings

### Candidate A — VisionPsy-Nano-460M-Flash (best research candidate for CPU memory/latency trade-off)

- Model card: https://huggingface.co/qvac/VisionPsy-Nano-460M-Flash
- GGUF pack: https://huggingface.co/qvac/VisionPsy-Nano-460M-Flash-GGUFs
- License: Apache-2.0 for the fine-tuned model; base nanoVLM-460M-8k is MIT. FineVision training data is CC-BY-4.0 and its aggregated subsets may carry source-specific terms.
- English is the declared language. Do not promise Bengali visual Q&A.
- The GGUF pack requires TWO files: a text GGUF plus the SigLIP2 multimodal projector (mmproj). Q4_K_M text weights are 289 MB + 104 MB projector = about 393 MB total; IQ3_M is 240 MB + 104 MB = about 344 MB.
- The GGUF card explicitly says these weights are for a patched llama.cpp fork, not stock upstream. Do not assume the normal upstream Android binding can load this model without adapting/verifying that fork.
- Published 512x512 CPU peak RSS: about 750 MiB on Pixel 9 and 746–763 MiB on Galaxy S23/S25. GPU peak is higher (about 1.0–1.7 GiB on those devices). At 2048x1024, CPU peak is about 960–979 MiB. These are not Android 10 / 4 GB target-device measurements.
- The Flash model uses 64 visual tokens at 512x512, reducing time-to-first-token, but the card's own benchmark notes quality sensitivity in detailed OCR/document tasks compared with the full model.
- Decision: keep as the first VLM architecture to investigate, but do not integrate until the patched Android runtime, Bengali limitations, memory and actual API-29 behavior are resolved.

### Candidate B — SmolVLM2-500M LiteRT-LM

- Model card: https://huggingface.co/litert-community/SmolVLM2-500M
- License: Apache-2.0.
- Model artifact is about 363 MB, supports image+text input and is documented for LiteRT-LM/Android AI Edge Gallery.
- Published Galaxy S26 Android 16 measurements: CPU peak RSS about 0.90 GB; GPU process RSS about 0.43 GB, plus a separately reported GPU allocation increase around 0.83 GB. These are not comparable to the target Android 10 phone.
- It is optimized for single-image VQA: use one image per conversation. It uses 512x512 input and a 2,048-token context.
- Decision: strongest alternative when a more standard LiteRT-LM Android deployment path is preferred, but its memory and Android 10 compatibility need real validation. Keep as a controlled comparison against VisionPsy.

### Candidate C — LFM2.5-VL-450M

- LiteRT-LM model card: https://huggingface.co/litert-community/LFM2.5-VL-450M
- Published comparison reports relatively low CPU peak RSS (about 0.5 GB on Pixel 9 / Galaxy S23 / S25 at 512x512), making it interesting for constrained RAM.
- The card declares the separate `lfm-open-license-v1.0`, not Apache-2.0. Read its exact terms and base-model dependencies before any use.
- Decision: keep as a memory benchmark comparator only; do not choose until license terms are reviewed and Bengali performance is measured.

## 4. Runtime and Android 10 compatibility

- LiteRT-LM Android guide: https://developer.android.com/agents/skills/device-ai/litert/litert-lm/skill
  - Its AAR declares minSdk 24, so API 29 meets the declared minimum.
  - The documented Android sample is Kotlin-first. JARVIS is Java-first; adding Kotlin plugins or another inference dependency is not approved.
  - The guide's text-only integration instructions do not by themselves validate the VLM image path on API 29.
- llama.cpp Android guide: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
  - Upstream Android cross-build documentation uses Android platform 28, so Android 10/API 29 is not excluded at the NDK target level.
  - This does not prove the VisionPsy patched fork builds or runs on API 29.
- No emulator or physical-device benchmark was run for any candidate. No runtime dependency or model file was added to JARVIS.

## 5. Recommended next experiment (not yet executed)

1. Finish a static compatibility review of the current JARVIS Gradle/Java setup before touching dependencies.
2. Build a standalone, non-production benchmark harness or use a separate research app; do not alter the existing Local component.
3. Text test set: Bengali, English, mixed-language reminders, site to-do extraction, ambiguous requests, strict JSON, malformed JSON, hallucinated tool IDs, and prompt injection.
4. Vision test set: everyday objects, screenshots, diagrams, construction-site photos, drawing text, Bengali signs, and low-light/blurry photos. Record whether the answer admits uncertainty.
5. Measure model download size, installed disk footprint, peak RSS/PSS, cold-start time, first-token latency, tokens/sec, image preprocessing memory, thermal throttling and battery.
6. Test with the existing JARVIS app open and with low-memory conditions. Test model unload and recovery after OOM/process death.
7. Require explicit pass thresholds before considering integration; no threshold can be inferred from the published flagship-phone numbers.
8. Only after all gates pass, propose an isolated feature-branch integration. Never bundle weights in APK or auto-download.

## 6. Current recommendation

- Text: Qwen3-0.6B INT4 is the first candidate to benchmark, not an approved drop-in replacement. The published peak RSS is high enough that a 4 GB phone may be memory-constrained.
- Vision: VisionPsy-Nano-460M-Flash is the leading research candidate on CPU memory/latency, but English-only and patched-runtime constraints make it unready. SmolVLM2-500M is the Android/LiteRT comparison candidate. LFM2.5-VL-450M is a RAM benchmark alternative subject to its separate license.
- Do not download, bundle, or add either runtime/model now. Preserve the current MediaPipe local model and Smart Vault.
- The first actual device benchmark is a hard gate. Until then, status is RESEARCH ONLY / DEVICE VALIDATION REQUIRED.

## 7. Sources

- Qwen3-0.6B GGUF/model card: https://huggingface.co/Qwen/Qwen3-0.6B-GGUF
- Qwen3 LiteRT Android conversion and measured memory: https://huggingface.co/litert-community/Qwen3-0.6B
- FunctionGemma overview: https://ai.google.dev/gemma/docs/functiongemma
- VisionPsy model card and device benchmarks: https://huggingface.co/qvac/VisionPsy-Nano-460M-Flash
- VisionPsy GGUF file sizes, projector requirement and patched-runtime note: https://huggingface.co/qvac/VisionPsy-Nano-460M-Flash-GGUFs
- SmolVLM2 LiteRT-LM model card and Android measurements: https://huggingface.co/litert-community/SmolVLM2-500M
- LFM2.5-VL-450M: https://huggingface.co/litert-community/LFM2.5-VL-450M
- LiteRT-LM Android guide: https://developer.android.com/agents/skills/device-ai/litert/litert-lm/skill
- llama.cpp Android build guide: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
