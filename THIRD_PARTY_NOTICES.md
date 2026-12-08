# Third-Party Notices

This repository is maintained for the user's personal use. Personal use does not waive copyright or license conditions.

## Jude Julius Jarvis — MIT

The JARVIS Local AccessibilityService implementation is adapted from the AccessibilityService and ScreenReader design in https://github.com/judejulius/jarvis.

The upstream MIT license text is preserved verbatim in [third_party_licenses/JUDE_JULIUS_JARVIS_MIT.txt](third_party_licenses/JUDE_JULIUS_JARVIS_MIT.txt). The copyright and permission notice must remain with this repository and any copy or substantial portion of the adapted work.

JARVIS-specific changes include Java adaptation, bounded element snapshots, local-only screen reading, locked-screen refusal, sensitive-field/window suppression, explicit approval for text entry and consequential controls, and no screenshot upload or provider integration.

## Reviewed but not copied

- https://github.com/sannabotdev/sannabotapp — no verifiable root LICENSE file was present at the inspected revision. No source copied.
- https://github.com/mukeshchandu/Personal-AI-Assistant — no verifiable repository license was present at the inspected revision. No source copied.
- https://github.com/x1watt/eva — custom personal/non-commercial terms and separate model/dependency licenses require further review. No engine, binary, native library, or model weights copied.

## Project-owned code

The local Reminder/To-do router and To-do screen are JARVIS project code. The To-do implementation was brought forward from this project's own Candidate branch. Existing ReminderStore and ReminderScheduler are reused.

## Dependency and model scope

This notice records the four reviewed repositories only. Android/Gradle dependencies and any future model weights have their own licenses and must be reviewed separately before adding, bundling, or redistributing them. No model weights from the reviewed repositories are included by this integration.


## Additional repositories reviewed for JARVIS Local Agent — no code copied
- [DroidAgent](https://github.com/muzhou07/DroidAgent) — MIT. Agent loop, tool policy and tool contract reviewed as architecture references only. No source copied; if future source is copied, retain its MIT copyright and license notice.
- [Mika](https://github.com/wangzan101/Mika) — Apache-2.0. Skills import and encrypted-memory patterns reviewed only. No source copied; if future source is copied, include the Apache-2.0 license and applicable root NOTICE attribution.
- [STAR-BOT](https://github.com/bismarkkoima/STAR-BOT) — MIT. Tool schemas, LLM bridge and dispatcher reviewed only. No source copied; if future source is copied, retain its MIT copyright/license and NOTICE attribution.

The detailed review and the reasons for not importing their full frameworks, scripts, dispatchers, wake-word features or model runtimes are recorded in `docs/JARVIS-LOCAL-AGENT-INTEGRATION-ROADMAP.md`.


- EVA (https://github.com/x1watt/eva) — reviewed only; no source/model copied. Root LICENSE is a Cactus Compute personal / educational / research / non-commercial license, not MIT/Apache. Retain the full license notice if any covered code is ever reused. Model weights and vendored libraries require separate license review. EVA's native usearch subdirectory includes its own Apache-2.0 license; this does not change the root Cactus license.


## Offline model research — reviewed, not included

No model weights, model code, inference runtime, or native library from the following candidates are included in this repository:

- Qwen3-0.6B: Hugging Face model card declares Apache-2.0. https://huggingface.co/Qwen/Qwen3-0.6B-GGUF
- VisionPsy-Nano-460M-Flash: model card declares Apache-2.0; base nanoVLM-460M-8k is MIT; the FineVision training dataset is CC-BY-4.0 and aggregated subsets may retain source-specific terms. https://huggingface.co/qvac/VisionPsy-Nano-460M-Flash
- SmolVLM2-500M LiteRT-LM conversion: model card declares Apache-2.0. https://huggingface.co/litert-community/SmolVLM2-500M
- LFM2.5-VL-450M: model card declares the separate `lfm-open-license-v1.0`; its exact terms must be reviewed before use. https://huggingface.co/litert-community/LFM2.5-VL-450M
- FunctionGemma-270M: Google model terms and any model-card/dependency conditions must be checked against the exact revision before any download or redistribution.

The full research report records artifact sizes, required projector files, runtime constraints, benchmark caveats and the no-integration decision. Model cards and upstream terms can change; re-check the exact revision and hashes before any future adoption.
