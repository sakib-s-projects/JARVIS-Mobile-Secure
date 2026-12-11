# JARVIS Local — কাজের রেকর্ড ও হ্যান্ডঅফ

সর্বশেষ আপডেট: 2026-12-11  
রিপোজিটরি: `sakib-s-projects/JARVIS-Mobile-Secure`  
কাজের ব্রাঞ্চ: `feature/jarvis-local-agent-2026-12-08`

> এই নথি এই ব্রাঞ্চের JARVIS Local / Android Action কাজের ধারাবাহিক রেকর্ড। নতুন কাজ শুরুর আগে এটি পড়তে হবে। কোনো পরীক্ষা বাস্তবে না চালালে তাকে Pending/Not run বলতে হবে। CI success মানে বাস্তব Android ফোনে পরীক্ষা সফল—এমন নয়।

## 1. বর্তমান অবস্থা

- বর্তমান অগ্রাধিকার: **JARVIS Brain/Chat experience first; Cloud AI is the primary reasoning brain and Local AI is the lightweight Hands/offline helper**।
- Android Action System-এর non-device source/CI scope 9/9 phase সম্পন্ন; Android 10 বাস্তব-ফোন যাচাই আলাদা deferred gate।
- Voice Input (Sherpa Bengali ASR) এবং Voice Output (TTS) **Brain/Chat experience ব্যবহারযোগ্যভাবে প্রস্তুত না হওয়া পর্যন্ত স্থগিত**; parallel-এ শুরু করা হবে না।
- **Smart Vault-এর নতুন/বিস্তৃত কাজ Voice Input ও Voice Output সম্পন্ন হওয়ার পরেই শুরু হবে**; বর্তমান MemoryStore ও Backup/Restore implementation অক্ষত থাকবে।
- Local Brain-এর পূর্ণ ধাপ ও acceptance criteria: [JARVIS-LOCAL-BRAIN-ROADMAP.md](JARVIS-LOCAL-BRAIN-ROADMAP.md)।
- কাজের জন্য নির্ধারিত ব্রাঞ্চ অপরিবর্তিত: `feature/jarvis-local-agent-2026-12-08`।
- নতুন branch/PR তৈরি, Integration-এ merge, APK build বা production deploy করা হয়নি এই কাজের ধারায়।
- Android 10/API 29 বাস্তব ফোনে এই ধারার পরিবর্তনগুলো এখনো যাচাই করা হয়নি।
- সর্বশেষ যাচাইকৃত CI: Run #158, commit `4588032117f0f5242d0bb1170ef77ff54f6a37de`; Native Unit Tests ও Java Compilation (no APK) দুটোই SUCCESS।

## 2. ব্যবহারকারীর অপরিবর্তনীয় শর্ত

1. বিদ্যমান Reminder, To-do, Routine, Memory, Smart Vault, Accessibility, Backup/Restore ও action approval ব্যবস্থা অক্ষত রাখতে হবে।
2. নতুন action engine, router, tool registry বা parallel execution system তৈরি করা যাবে না।
3. Local action model-এর output কেবল প্রস্তাব; সেটি সরাসরি execute করতে পারবে না।
4. All-or-nothing plan validation, allowlist, typed parameters এবং shared `DeviceActionExecutor` বজায় রাখতে হবে।
5. Confirmation দরকার হলে সঠিক action ও parameters দেখিয়ে explicit user approval নিতে হবে। Handler/UI অনুপস্থিত, বাতিল বা ব্যর্থ হলে protected action execute করা যাবে না।
6. একাধিক action-এর মধ্যে model অতিরিক্ত action প্রস্তাব করলে পুরো plan reject করতে হবে; যেমন শুধু flashlight চাওয়া হলে flashlight+volume প্রস্তাব reject।
7. Bengali-first এবং Bengali-English mixed command routing উন্নত করতে হবে; সাধারণ কথাকে action হিসেবে ভুল শনাক্ত করা যাবে না।
8. ব্যবহারকারীর ডেটা delete/overwrite/পরিবর্তন বা ঝুঁকিপূর্ণ action preview ও অনুমতি ছাড়া করা যাবে না।
9. User-এর অনুমতি ছাড়া APK build, merge, deploy বা বাস্তব ডিভাইসে কোনো action চালানো যাবে না।

## 3. সম্পন্ন কাজ — Android Action routing

প্রাসঙ্গিক ফাইল:
- `app/src/main/java/com/orbit/assistant/LocalActionSchema.java`
- `app/src/main/java/com/orbit/assistant/OrbitLocalActionRouter.java`
- `app/src/test/java/com/orbit/assistant/LocalActionSchemaTest.java`
- `app/src/test/java/com/orbit/assistant/OrbitLocalActionRouterTest.java`

### Commits

| Commit | পরিবর্তন |
|---|---|
| `0e9d9a9d1929d89e8f3794135d10736d22124257` | Bengali suffix-সহ mixed English action verb সমর্থন: turn on/off, on/off, up/down, increase/decrease, lower/raise, dim/brighten, mute/unmute, pause/play/stop, next/previous, open/launch/start/set। English verb-এর সঙ্গে Bengali action suffix বাধ্যতামূলক রাখা হয়েছে। |
| `3f440d6c976fb40933726e9659c390772e68d466` | FLASHLIGHT evidence terms-এ Bengali `লাইট` যোগ। |
| `8a4573a607afc884d64b49f4222b1976a525ab78` | Mixed-language positive routing এবং negative/non-action phrase tests যোগ। |
| `963415672b6c4eaf7fdcee2d99b109372c0ea554` | Mixed multi-action schema এবং `REJECT_UNREQUESTED` আচরণের tests যোগ। |

সমর্থনযোগ্য command উদাহরণ:
- `টর্চ জ্বালাও`
- `ভলিউমটা কমাও`
- `স্ক্রিনের আলো কমাও`
- `ব্লুটুথ চালু করো`
- `টর্চ on করো`, `volume কমাও`, `Bluetooth off করে দাও`, `ব্রাইটনেস lower করো`, `screen dim করো`

Non-action হিসেবে থাকতে হবে:
- `কেন ভলিউম কমে যাচ্ছে`
- `কীভাবে টর্চ কাজ করে`
- `আজ আবহাওয়া ভালো`
- `আমাকে একটা গল্প বলো`
- `আজ ভলিউম down`
- `Bluetooth off আছে`

পূর্ববর্তী CI evidence:
- Run #22 ID `48237575144`, job `148076397561`: success (unit tests + Java compilation)।
- Run #23: ব্যবহারকারী পরীক্ষাকে সফল বলেছেন; এই নথি তৈরির সময় আলাদা করে raw job result পুনরায় যাচাই করা হয়নি। তাই এটিকে user-reported success হিসেবে ধরতে হবে, independently reverified নয়।

## 4. সম্পন্ন কাজ — Confirmation fail-closed security

প্রাসঙ্গিক ফাইল:
- `app/src/main/java/com/orbit/assistant/OrbitActionEngine.java`
- `app/src/test/java/com/orbit/assistant/RoutineBranchExecutionTest.java`
- `app/src/test/java/com/orbit/assistant/RoutineBranchHeadlessTest.java`

### Security finding ও সংশোধন

- Confirmation-required action-এর জন্য `ConfirmationHandler` অনুপস্থিত থাকলে action সরাসরি execute হয়ে যাওয়ার fail-open ঝুঁকি শনাক্ত হয়।
- Commit `1bea57256cb05a6217810c62ad3b24503a7e11a3`: handler না থাকলে protected action fail-closed করার guard।
- Commit `10cff9e770015dff7fadd5ccf5a082f25261b1b9`: missing confirmation handler regression test।
- Run #28 ID `48242650481`: **Failed**। 10,173 tests-এর মধ্যে একই `RoutineBranchHeadlessTest.aConfirmationOnTheUntakenPathIsNeverAskedFor` test-এর 3 failure দেখা যায়। কারণ: Routine-এর untaken IF/ELSE branch-এ থাকা protected action-ও preflight-এ পরীক্ষা হচ্ছিল।
- Commit `237706fea3fe581aebcb2005ba6132aba46a59b3`: branch-aware preflight সংশোধন। `RoutineBranch.skippedSteps(...)` এবং `RoutineConditionEvaluator.evaluate(...)` দিয়ে reachable step নির্ণয়; condition evaluate করা না গেলে fail-closed; execution-এর সময় condition বদলে গেলে point-of-use guard।
- Run #29 ID `48244448329`, job `148099323883`: **Success**। Unit tests এবং Java compilation (no APK) সফল। ব্যবহারকারীও Run #29 সফল নিশ্চিত করেছেন।
- Run #29 link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48244448329

## 5. বর্তমানে চলমান পরীক্ষা

### Run #30 — নতুন confirmation preflight regression tests

- Commit: `fa8c68f1b12b2bfbe2ac0562235a9396bea429c1`
- Job: `148106606587`
- Run: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48246625832
- Workflow: `.github/workflows/jarvis-local-native-tests.yml`
- CI steps: Android SDK setup, Gradle setup, `:app:testDebugUnitTest :local:testDebugUnitTest`, তারপর `:app:compileDebugJavaWithJavac :local:compileDebugJavaWithJavac`।
- নতুন test:
  1. `missingConfirmationHandlerBlocksAReachableProtectedStep`: reachable protected step confirmation UI ছাড়া execute হবে না; routine থামবে এবং “Confirmation unavailable” ব্যাখ্যা দেবে।
  2. `missingConfirmationHandlerDoesNotBlockAnUntakenProtectedBranch`: untaken protected branch selected ELSE path-কে অকারণে block করবে না।
- এই নথি লেখার সময় Run #30 **In progress** ছিল। শেষ ফলাফল GitHub Actions-এ যাচাই করে এখানে status ও date লিখতে হবে। Success ধরে নেওয়া যাবে না।

## 6. এখনো করা হয়নি / পরবর্তী কাজের তালিকা

নিচের কাজগুলো completion claim করার আগে code evidence এবং প্রয়োজনীয় test evidence দিতে হবে।

### P0 — Run #30 বন্ধ করা
- [ ] Run #30-এর final conclusion ও job steps যাচাই।
- [ ] Failure হলে exact failing test/log দেখে fix; একই branch-এ commit; CI পুনরায় চালানো।
- [ ] Success হলে এই নথির Run #30 status update করা।

### P1 — Android Action confirmation ও execution path static review
- [ ] User request → `OrbitLocalActionRouter` → `LocalActionSchema` → `OrbitActionEngine` → shared `DeviceActionExecutor` পথ ধরে review।
- [ ] Confirmation UI-তে exact action name, exact parameters/target/amount দেখানো হয় কি না যাচাই।
- [ ] Approve করলে কেবল preview-তে থাকা action-ই execute হয় কি না যাচাই।
- [ ] Cancel/reject/dismiss/back/timeout/error হলে action ও পরবর্তী plan step থামে কি না যাচাই।
- [ ] Missing handler/UI, activity lifecycle change, duplicate callback এবং stale confirmation callback fail-closed কি না যাচাই।
- [ ] Multi-action plan-এ এক action reject/invalid হলে কোনো partial execution হয় কি না যাচাই।
- [ ] Routine-এর reachable/untaken/unknown condition branch behavior যাচাই; unknown condition fail-closed।
- [ ] Existing allowlist ও typed parameter validation bypass করা যায় কি না যাচাই।
- [ ] প্রতিটি finding-এর regression test যোগ; unrelated feature পরিবর্তন নয়।

### P2 — Bengali routing regression closure
- [ ] Bengali suffix/word-boundary matching এবং spelling/spacing variants যাচাই।
- [ ] Bengali-English code-switching positive cases যাচাই।
- [ ] Explanatory, past-tense, status-only এবং সাধারণ কথার negative cases যাচাই।
- [ ] Multi-action completeness ও unrequested action rejection যাচাই।
- [ ] Existing local routing precedence অক্ষত আছে কি না যাচাই।
- [ ] Full targeted routing/schema tests এবং native unit tests চালানো।

### P3 — Device verification (পরবর্তী অনুমোদিত ধাপ)
- [ ] Android 10/API 29 ফোনে runtime permission এবং feature availability যাচাই।
- [ ] Flashlight, volume, brightness, Bluetooth-এর বাস্তব execution ও unsupported-device behavior যাচাই।
- [ ] Confirmation approve/cancel, screen rotation/lifecycle এবং interruption যাচাই।
- [ ] বাস্তব ফোনে কোনো test action চালানোর আগে ব্যবহারকারীর explicit approval নিতে হবে।
- [ ] CI success-কে device success হিসেবে লেখা যাবে না।

### P4 — পরে: Bengali offline voice / local model (Android Action closure-এর পর)
- [ ] Sherpa Bengali ASR smoke harness-এর compile/API check আছে; runtime JNI/model inference এখনো প্রমাণিত নয়।
- [ ] Bengali ASR candidate archive checksum/license/API29 ARM64/runtime/RAM/latency এবং Bangla-English noisy speech accuracy যাচাই।
- [ ] Offline text model candidate benchmark fixture প্রস্তুত; actual model inference চালানো হয়নি।
- [ ] Function calling model থাকলেও তা শুধু structured proposal দেবে; বিদ্যমান action engine ও confirmation policy-ই authoritative।
- [ ] TTS Bengali offline voice যাচাই।
- [ ] Vision model ঐচ্ছিক; Smart Vault OCR/search থেকে আলাদা থাকবে।
- [ ] Model size/RAM/heat/battery/storage acceptance gates বাস্তব ফোনে যাচাই।
- [ ] কোনো model weight main APK-তে bundle নয়; selective download এবং user consent।

## 7. পৃথক research harness-এর প্রমাণ — runtime inference নয়

- Sherpa Android smoke Run #5 ID `48235351074`, job `148068945559`: compile + DEX success। Java API contract যাচাই; JNI init, model load, microphone বা ASR inference চালানো হয়নি।
- LiteRT-LM smoke Run #16 ID `48209878618`, job `147983076805`: compile + DEX success। API callback contract যাচাই; model inference চালানো হয়নি।
- `docs/benchmarks/README.md`: text/vision benchmark fixtures প্রস্তুত; no model inference run।
- Candidate models এবং তাদের সীমাবদ্ধতা/সতর্কতা এই benchmark README ও external audit-এ আছে।

## 8. External reference review

- `docs/EXTERNAL-JARVIS-REPOSITORY-AUDIT.md`: judejulius/jarvis audit, Bengali-first fit, API29, security and adoption decision।
- `docs/JARVIS-VS-JUDEJULIUS-JARVIS-DETAILED-COMPARISON.md`: feature-by-feature comparison।
- সিদ্ধান্ত: reference থেকে ধারণা নেয়া যাবে; duplicate router/store/accessibility/action engine, always-on mic default বা English model wholesale import করা যাবে না।

## 9. কাজের নিয়ম / handoff protocol

প্রতিটি নতুন session বা task শুরুর আগে:
1. এই ফাইল এবং সংশ্লিষ্ট source/test files পড়তে হবে।
2. Current branch ও HEAD SHA যাচাই করতে হবে।
3. সর্বশেষ Actions run-এর status/job/log যাচাই করতে হবে; আগের run-এর status অনুমান করা যাবে না।
4. Completed তালিকায় কেবল merged নয়, এই branch-এ বাস্তবে commit হওয়া কাজ লিখতে হবে; test status আলাদা রাখতে হবে।
5. প্রতিটি commit-এর SHA, file, উদ্দেশ্য, test এবং run link লিখতে হবে।
6. Failed test মুছে/skip করে green করা যাবে না; কারণ বুঝে regression fix করতে হবে।
7. কোনো test চালানো না হলে Not run; CI pending হলে In progress; device unavailable হলে Device test pending লিখতে হবে।
8. পরবর্তী কাজের তালিকা থেকে কাজ শেষ হলে evidence-সহ checkbox update করতে হবে।
9. Reminder/To-do/Routine/Memory/Smart Vault/Accessibility/Backup/Restore-এ অপ্রাসঙ্গিক পরিবর্তন করা যাবে না।
10. User approval ছাড়া branch পরিবর্তন, merge, APK build, release বা deploy নয়।

## 10. Scope exclusions — পুনরায় কাজ শুরু করে ফেলবে না

- Sherpa ASR এখন paused।
- Offline model benchmark pack তৈরি আছে; fixture প্রস্তুতিকে inference হিসেবে গণ্য করবে না।
- External repository audit ও comparison নথিভুক্ত; পুনরায় audit না করে শুধু ওই কাজ আবার শুরু করবে না।
- Floating Bubble সিদ্ধান্ত Issue #25 ও `docs/PRODUCT-DECISIONS.md`-এ আলাদা নথিভুক্ত; এটি বর্তমান Android Action task নয়।
- APK size budget এবং Integration branch-এর কাজ আলাদা; এই feature branch-এ অকারণে port/merge করবে না।

---
এই নথি একটি জীবন্ত engineering log। নতুন verified কাজ ও CI ফলাফল হলে একই ফাইল আপডেট করতে হবে; নতুন duplicate status document তৈরি করা যাবে না।


## 11. Latest continuation — confirmation cancellation hardening (2026-12-09)

- Review found that the confirmation UI's Cancel callback advanced to the next routine step. That could allow later actions from the same proposed chain to execute after the user declined approval.
- Fixed in `OrbitActionEngine.java`: declining a confirmation now records the cancelled step and immediately finishes the chain as incomplete; no later IF/ELSE or trailing steps are executed.
- Regression test in `RoutineBranchExecutionTest.java`: `cancellingAConfirmationStopsTheEntireChain` asserts that the protected action, ELSE path, and trailing action all remain unexecuted and the chain finishes incomplete.
- Engine commit: `83b56e6016921e7540928331f1ea3e367faaecae`.
- Test commit: `bed97612f2fb65611416595249feb4bc51cf543f`.
- Run #30 (`48246625832`, SHA `fa8c68f1b12b2bfbe2ac0562235a9396bea429c1`) was still in progress at last check; its unit-test step had not completed. It does not include the cancellation fix.
- Run #31 (`48247280164`, SHA `83b56e6016921e7540928331f1ea3e367faaecae`) was cancelled after the follow-up test commit superseded it; it is not test evidence.
- Current branch HEAD: `bed97612f2fb65611416595249feb4bc51cf543f`. A complete native test + compile run for this HEAD is still required. No APK build, merge, deployment, or device test was performed.


## 12. Confirmation preview completeness (2026-12-09)

- Static review found the main ChatActivity confirmation dialog showed only the action type, hiding target values and message bodies. The VoiceInteractionSession dialog showed a short action title but could also omit parameters.
- Added display-only `ActionConfirmationPreview`: renders every action parameter in stable key order without silently clipping values. It does not mutate or authorize actions.
- Both ChatActivity and OrbitSession now show parameter details in their confirmation UI; Calendar's existing specialized preview remains unchanged.
- Added `ActionConfirmationPreviewTest`: checks SMS target + body, deterministic ordering, full long value display, and explicit empty-parameter text.
- Commits: helper `4563701bfe2993557be73b0f768cc75582e80b52`; tests `9533d24bea192b4a984256bcae5e5a0e8fe84d73`; ChatActivity `0f1aa5538b45b8c4832776ab975820c046d568e4`; OrbitSession `3da0dc6df0aed39b0f9bf8e2e6a7349f0c5df182`.
- CI runs #32 (`48247284781`), #33 (`48247516147`), #34 (`48247522874`), and #35 (`48247542986`) are not yet evidence for the final branch HEAD; #33 and #34 were cancelled as newer commits superseded them, #32 remained in progress at last poll, and #35 was pending on an earlier SHA.
- Current branch HEAD is `3da0dc6df0aed39b0f9bf8e2e6a7349f0c5df182`. A complete CI run against this exact HEAD is required before these changes can be marked verified.


## 13. CI handoff after confirmation changes

- Updated the stale `OrbitActionEngine.advance` comment so it no longer claims cancelled confirmations continue through ordinary advancement. Commit: `8996b878d77806f543f95db96261e78624806e40`.
- Current branch HEAD: `8996b878d77806f543f95db96261e78624806e40`.
- Run #37 ID `48247657194` is pending for this exact HEAD. This is the required verification run for cancellation-stop behavior, complete confirmation parameter preview, regression tests, and Java compilation.
- Run #36 ID `48247549258` was still in progress on earlier SHA `3da0dc6df0aed39b0f9bf8e2e6a7349f0c5df182` at last poll; it does not include the comment-only follow-up commit. Earlier runs #30-#35 were cancelled/superseded and are not final verification.


## 14. Run #37 failure analysis and fixes (2026-12-09)

- Run #37 ID `48247657194`, tested SHA `8996b878d77806f543f95db96261e78624806e40`, failed in `:app:testDebugUnitTest`; Java compilation itself succeeded. Total: 10,182 tests, 6 failed, 42 skipped. `:local:testDebugUnitTest` and compile step did not proceed because app unit tests failed.
- Three `ActionConfirmationPreviewTest` tests failed because they used Android framework `org.json.JSONObject` APIs under the plain JVM test runner. Added Robolectric runner/config to the test class so it exercises Android JSON behavior in the configured test environment.
- Three `ProtectedDialPresentationTest.cancellingProducesNoExecutionWording` parameterized failures were caused by changing the established result string from `Cancelled`. Restored the compatible message while keeping the new stop-chain behavior. Updated the new routine regression test to assert the preserved wording; the important safety assertion remains that no later action executes and the run finishes incomplete.
- Fix commits: engine `7217ca88e561c2999841fbf7e69da8e7afac9e7e`; routine regression `01afa1e7a855fe84f5319c8f929c8332721562f9`; Robolectric preview tests `ffbf3caddce210e68b150cf65949c96ee88f08d2`.
- Run #39 ID `48249175094` was queued on SHA `01afa1e7a855fe84f5319c8f929c8332721562f9`, before the final Robolectric test commit; it is not the final verification run. A new run for the latest HEAD is required.


## 15. Final native CI verification for confirmation changes (2026-12-09)

- Run #40 ID `48249181665`, SHA `ffbf3caddce210e68b150cf65949c96ee88f08d2`, failed at Java compilation of `ActionConfirmationPreviewTest.java`: escaped literal newline sequences had been committed in the imports/annotations, producing syntax errors. The unit-test step failed before the compile step.
- Corrected the test file formatting on the same feature branch. Final correction commit: `f37e6616ed3aed957d3a40fbd2f5bbe5dde9dc33`.
- Run #41 ID `48249987185`, tested SHA `f37e6616ed3aed957d3a40fbd2f5bbe5dde9dc33`, job `148117709928`: SUCCESS.
- Verified steps: Android SDK setup, SDK package installation, Gradle setup, `:app:testDebugUnitTest :local:testDebugUnitTest`, and `:app:compileDebugJavaWithJavac :local:compileDebugJavaWithJavac` all completed successfully.
- This verifies native unit tests and Java compilation on the feature branch only. It is not an APK build, device/runtime verification, merge, or production deployment.


## 16. Confirmation callback and overlay lifecycle hardening (2026-12-09)

- Static review found that a confirmation surface could theoretically deliver more than one callback, or deliver a late approval after cancellation. `OrbitActionEngine` now uses a per-step one-shot decision gate; the first allow/cancel wins. A thrown confirmation-handler exception is treated as cancellation (fail closed).
- Added regression tests in `RoutineBranchExecutionTest`: duplicate approval executes the protected step once; approval after cancellation does not execute; a throwing confirmation handler does not execute the action.
- Full-chat generic action confirmation now treats Back/outside dismissal as cancellation.
- Overlay review found a pending confirmation could remain unresolved if the VoiceInteractionSession was hidden/destroyed. The overlay now cancels pending approvals on hide/destroy, revokes a pending protected-dial grant, removes its pending card, and ignores a late calendar-resolution callback.
- Commits: engine `b7e83dee29919f98003ec2bced2be02ffb395fba`; regression tests `722979e1ff418e90caae4d18d3beaa0c8d1f977a`; ChatActivity `c44953f0cd38f7f41b509af8427bcc706f098495`; OrbitSession `241ff649559873c624dac3a59e54d1269c55510c`.
- Runs #42 (`48251684822`), #43 (`48251733716`), and #44 (`48251762208`) were superseded/cancelled and are not verification evidence.
- Run #45 ID `48252125841`, tested code SHA `241ff649559873c624dac3a59e54d1269c55510c`, job `148124959645`: in progress at the time of this update. App/local unit tests are running; Java compilation has not started. Do not mark this batch verified until both steps pass.
- No APK build, device test, merge, or deployment was performed.


### Run #45 failure and contract-test correction (2026-12-09)

- Run #45 ID `48252125841`, code SHA `241ff649559873c624dac3a59e54d1269c55510c`: FAILED in `:app:testDebugUnitTest`; Java main-source compilation had completed successfully before tests.
- Job log: 10,191 tests completed, 2 failures reported; the visible failure was `CalendarFirstUseTest.bothSurfacesResolveTheTargetBeforeDrawingTheConfirmation` at line 517. Its source-contract assertion expected the old `drawActionConfirmation(action, state, yes, no)` callback signature. The implementation now correctly passes the one-shot wrappers `allowOnce` and `cancelOnce`.
- Updated the test to assert `drawActionConfirmation(action, state, allowOnce, cancelOnce)`; no production Calendar behavior changed. Commit `9735043ff30607036103fa151f06a3d1319ce053`.
- Run #46 ID `48253778275`, tested SHA `9735043ff30607036103fa151f06a3d1319ce053`, job `148130356174`: in progress at documentation time; no test or compile result claimed yet.


## 17. Latest verified status — Run #46 (2026-12-09)

- Run #46 ID `48253778275`, tested SHA `9735043ff30607036103fa151f06a3d1319ce053`, job `148130356174`: **SUCCESS**.
- Workflow: `.github/workflows/jarvis-local-native-tests.yml`; branch: `feature/jarvis-local-agent-2026-12-08`.
- Verified successful steps:
  - `Run app and local component unit tests`
  - `Compile app and local component (no APK)`
  - Java 17, Android SDK, SDK packages and Gradle setup also completed successfully.
- This closes the Run #45 stale Calendar confirmation source-contract assertion failure. The test now expects `drawActionConfirmation(action, state, allowOnce, cancelOnce)`, matching the one-shot overlay callbacks.
- Run link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48253778275
- Important scope: native unit tests and Java compilation only. No APK was built; no Android 10 device/runtime test, merge, or deployment was performed.
- This result supersedes the earlier "Run #46 in progress" note in Section 16 and the older run-status snapshots above. Older sections are retained as chronological history.
- Next: continue the remaining Android Action static review (approval bound to the same immutable action plan, preview-to-execution mutation/race checks, action validation/allowlist), add focused regression tests for any findings, then run one consolidated CI verification on the final branch HEAD. Do not claim the overall Android Action security review complete yet.


## 18. Action-plan snapshot hardening — Run #48 pending (2026-12-09)

- Static review identified a time-of-check/time-of-use gap: `OrbitActionEngine.execute` retained the caller's mutable action list and each action's mutable `JSONObject params` while an asynchronous confirmation surface could be open. A caller or confirmation surface retaining those references could change later steps or the parameters after the preview was prepared.
- Hardened `OrbitActionEngine.execute` to create a detached snapshot of the complete action list and every action's JSON parameters before preflight/branch calculation. The engine uses an unmodifiable list for the run. If snapshot creation fails, the chain stops before executing anything.
- Confirmation handlers now receive a separate detached preview action. Mutating the UI-facing preview object cannot change the engine's private execution snapshot.
- Production change commit: `e37326906cb6ec9de326da79f200d03bdf5bc181`.
- Added regression test `pendingApprovalUsesFrozenPlanAndDetachedPreview`: while confirmation is pending, it mutates the displayed preview parameters and the caller's original action list; after approval, only the originally submitted parameters and following step may execute.
- Test commit: `5a427a8365e09dbc12aa6b9de008e3dcb64e35cc`.
- Current branch HEAD: `5a427a8365e09dbc12aa6b9de008e3dcb64e35cc`.
- Run #48 ID `48266054707`: queued, then in progress; job `148171692511`. At last poll Android SDK setup was in progress; unit tests and Java compilation had not started. Do not mark this hardening verified until both pass.
- Run link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48266054707
- Scope remains native unit tests + Java compilation only; no APK build, merge, deployment, or Android device test.

### Remaining static review after snapshot hardening

- [ ] Verify immutable action-plan snapshot behavior with Run #48.
- [ ] Review whether action type/parameters can bypass the correct schema when entering the shared engine from non-local-model sources (provider replies, saved routines, extension actions, undo/recent-action restore). Do not blindly apply the LocalActionSchema to unrelated supported actions; map each ingress to its intended validator.
- [ ] Review central executor boundaries: range/type/required-field checks for every action type and whether any caller can reach `DeviceActionExecutor.executeDetailed` without the appropriate validator/confirmation gate.
- [ ] Review extension-action trust boundary and asynchronous completion/callback semantics, including duplicate completion and stale callback behavior.
- [ ] Review protected action confirmation classification for all entry paths (calendar writes, protected dial including resolved contacts, SMS/send/share/copy, settings and destructive actions); ensure classification cannot be weakened by malformed or mutated parameters.
- [ ] Review routine persistence/restore: malformed or tampered saved action chains, branch geometry, unknown action types and stale schema versions fail closed.
- [ ] Review cancellation, timeout and activity/overlay lifecycle across every confirmation surface, not only ChatActivity and OrbitSession.
- [ ] Review action-result continuation flags and ensure untrusted parameters cannot set `continueOnFailure` to bypass stop-on-failure policy.
- [ ] Add focused regression tests for any confirmed gap and run one consolidated native CI verification on the final HEAD.
- [ ] Android 10/API 29 real-device verification remains pending and requires separate user authorization.


### Run #48 compile failure and correction

- Run #48 ID `48266054707`, tested SHA `5a427a8365e09dbc12aa6b9de008e3dcb64e35cc`: **FAILED**. The new snapshot regression reached Java compilation, which found that the detached preview snapshot call could throw checked `JSONException` outside the catch list. The compile step was not successful; do not treat the regression as verified.
- Corrected the confirmation path to catch preview-snapshot `JSONException` and cancel the action chain fail-closed. Commit: `fe62c709df20e79e384d383ceed5973c3912b9fa`.
- Run #49 ID `48266300590`, tested SHA `fe62c709df20e79e384d383ceed5973c3912b9fa`, job `148172498344`: **In progress** at this update; app/local unit-test workflow step was still running, Java compilation had not started.
- Run #49 link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48266300590


## 19. Snapshot verification and P1 extension callback hardening (2026-12-09)

- Run #49 ID `48266300590`, tested SHA `fe62c709df20e79e384d383ceed5973c3912b9fa`, job `148172498344`: **SUCCESS**. Both `Run app and local component unit tests` and `Compile app and local component (no APK)` completed successfully. Snapshot freeze/detached-preview regression is verified by this native CI run.
- Run #49 link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48266300590
- P1 finding: extension actions complete asynchronously. Without a one-shot guard at the shared engine boundary, duplicate or late completion callbacks could report a step more than once and advance the routine chain more than once.
- Hardened the `OrbitActionEngine` extension callback boundary with an `AtomicBoolean` one-shot completion wrapper. The first result wins; subsequent duplicate/late results are ignored. This also protects against the extension URL executor's error path attempting a second completion if a completion callback throws.
- Production commit: `7fbebde9d60deda0a559e8ff4fdee54540a07fa4`.
- Added regression test `extensionCompletionAcceptsOnlyTheFirstCallback`, covering duplicate completion and a late success after the first failure.
- Test commit: `0f4ae5f1be04146fdfd197d2bf2c22ae1803fbc6`.
- Run #51 ID `48268388203`, tested HEAD includes the P1 change; unit tests were in progress and Java compilation pending at the time of this update. **Do not mark P1 verified until both workflow steps pass.**
- Run #51 link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48268388203
- Scope: native unit tests + Java compilation only. No APK build, merge, deployment, or Android 10 device test.


### P1 extension callback result

- Run #51 ID `48268388203`, tested branch `feature/jarvis-local-agent-2026-12-08`: **SUCCESS**.
- Both `Run app and local component unit tests` and `Compile app and local component (no APK)` completed successfully.
- This verifies the one-shot extension completion guard and `extensionCompletionAcceptsOnlyTheFirstCallback` regression.
- Run link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48268388203

### P1 stop-on-failure policy hardening — CI pending

- Static review confirmed `DeviceActionExecutor.executeDetailed` read `continueOnFailure` directly from action JSON and could convert an otherwise terminal failure into a continuing result. Since action parameters may originate from untrusted model/provider output or imported routine data, this let data override the engine's stop-on-failure policy.
- Removed the action-parameter override. Continuation is now controlled by trusted execution flow/results, not by an arbitrary JSON field. Commit: `85546fa9816cbc7833caf275ee06aef4d1d20fc1`.
- `RoutineActionCatalog.isValid` now explicitly rejects the unsupported `continueOnFailure` field so it cannot be retained in saved/imported routine steps. Commit: `596ca06bbba3c4ab8f265ea90cf43ff1351cba0a`.
- Added regression tests:
  - `DeviceActionExecutorContinuationTest.untrustedContinueOnFailureParameterCannotOverrideFailure`
  - `RoutineActionCatalogSecurityTest.routineRejectsContinueOnFailureOverride`
  - Test commits: `d154a0d0ae7ac468dcf688e17d0226e90507753a`, `77c4543e071c3fd0003e04e2c1d1b72ec226b113`.
- CI for the P2 changes is pending; do not mark verified until unit tests and Java compilation both pass.
- Review note: `OrbitBackupManager.validateRoutines` checks each imported step with `RoutineActionCatalog.isValid`, but this review found it does **not yet** call `RoutineBranch.structureValid` on the complete chain before restore. `RoutineStore.fromJson` does validate branch structure before returning a stored routine, so malformed imported routines are not returned for execution, but restore preflight can still accept and persist raw invalid routine data. This is the next review/fix target; do not mark backup branch validation complete.


## 20. Latest verified continuation — Run #57 and P1 review (2026-12-09)

- Run #57 ID `48276617001`, tested SHA `c638a18b107930f321178f78bd9c8ef2997df8a1`, branch `feature/jarvis-local-agent-2026-12-08`: **SUCCESS**.
- Both native app/local unit tests and Java compilation (no APK) passed. This includes the Robolectric correction for the two `continueOnFailure` regression tests that failed in Run #55.
- Run link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48276617001
- Priority correction: the `continueOnFailure` trust-boundary defect affects action-chain execution policy and is tracked as **P1**, not P2. Earlier P2 heading was a classification mistake; do not use it to move this work behind P1.
- Direct `DeviceActionExecutor.executeDetailed` call-site review in `ChatActivity` and `OrbitSession` found only explicit action-card recovery controls in the inspected call sites:
  - Reminder fallback button (explicit user tap).
  - Reversible “Turn off” button (explicit user tap, generated by `ReversibleActionHelper`).
  - Calendar retry after an already-approved batch, including permission/target recovery (existing approved batch is reused; duplicate-event protection is in `CalendarActionExecutor`).
- These inspected call sites are not, by themselves, evidence of an approval bypass. Continue reviewing every ingress and protected-action classification before closing the P1 item.
- Remaining P1 review: full protected-action classification across provider/model/local/routine/extension/undo ingress; central executor validation; persistence/restore integrity; ensure all confirmation-required action types are previewed and cannot be downgraded by malformed input.
- No APK build, device test, merge, or deployment was performed.


## 21. Authoritative Security Review tracker — verified against GitHub Actions (2026-12-09)

এই Section 21 হলো বর্তমান অগ্রগতির authoritative summary। Sections 1 ও 6-এর পুরোনো snapshot/checkbox-এ কোনো পুরোনো Pending লেখা থাকলে এই Section 21-এর পরবর্তী যাচাইকৃত status প্রাধান্য পাবে। পুরোনো sections chronological engineering history হিসেবে রাখা হয়েছে; সেগুলোকে বর্তমান status হিসেবে পড়া যাবে না।

### P0/P1/P2 — CI evidence অনুযায়ী সম্পন্ন

| Priority | Review item | Verified evidence | Current status |
|---|---|---|---|
| P0 | Action-plan snapshot / detached preview (TOCTOU) | Run #49, ID `48266300590`, SHA `fe62c709df20e79e384d383ceed5973c3912b9fa`; unit tests + Java compilation SUCCESS | DONE |
| P1 | Extension Action duplicate/late completion callback guard | Run #51, ID `48268388203`, SHA `0f4ae5f1be04146fdfd197d2bf2c22ae1803fbc6`; unit tests + Java compilation SUCCESS | DONE |
| P1 | `continueOnFailure` untrusted parameter cannot override stop-on-failure policy | Run #57, ID `48276617001`, SHA `c638a18b107930f321178f78bd9c8ef2997df8a1`; unit tests + Java compilation SUCCESS | DONE |
| P2 | Routine Backup/Restore tampered/malformed action and branch validation | Run #60, ID `48279545786`, SHA `67f6d495550c5030029e27dadcedf3addb617778`; unit tests + Java compilation SUCCESS | DONE |

### P1 — এখনও পূর্ণাঙ্গভাবে বাকি

- [ ] সব supported Android Action type-এর schema, required/optional parameter, type, range এবং unknown/extra-key validation-এর পূর্ণাঙ্গ source-to-test coverage। Shared `ActionSchema` implementation এবং ingress validation আংশিক যুক্ত হয়েছে; Run #74 (ID `48300775738`) ও Run #76 (ID `48302801752`) SUCCESS হলেও comprehensive action-by-action audit এখনো সম্পন্ন নয়।
- [ ] `DeviceActionExecutor`-এ সরাসরি/বিকল্প ingress দিয়ে approval bypass করা যায় কি না—সব caller, UI recovery, provider, routine, extension, undo/recent-action path-সহ পূর্ণাঙ্গ যাচাই।
- [ ] Calendar, protected Dial (including resolved contacts), SMS এবং অন্যান্য protected/destructive/data-changing action-এর confirmation classification, exact preview-to-execution binding, one-shot grant এবং bypass resistance-এর পূর্ণাঙ্গ coverage।

### P2 — এখনও পূর্ণাঙ্গভাবে বাকি

- [ ] Extension asynchronous execution lifecycle ও stale callback-এর পূর্ণাঙ্গ path review/test। P1-এর Run #51-এ duplicate/late completion one-shot guard সম্পন্ন; এটি এই বৃহত্তর asynchronous lifecycle review-কে স্বয়ংক্রিয়ভাবে সম্পন্ন করে না।
- [ ] Multi-action failure, cancel/reject এবং partial execution behavior-এর পূর্ণাঙ্গ যাচাই।

### Latest CI — Run #95

- Run #95 ID `48318936166`, tested SHA `071854d75a77d81cd6348101c4ea6f8312aca51f`: SUCCESS।
- Job `148355837268`: `Run app and local component unit tests` SUCCESS; `Compile app and local component (no APK)` SUCCESS।
- Run link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48318936166
- Run #95 validates the current incremental code/tests only. It does NOT close the three remaining P1 review items above.
- Current branch HEAD at this update: `071854d75a77d81cd6348101c4ea6f8312aca51f`.
- No APK build, Android 10 device test, merge, or deployment was performed.

### Handoff rule — বাধ্যতামূলক

1. প্রতিটি নতুন chat/task-এর শুরুতে এই document পড়তে হবে এবং GitHub branch HEAD + latest workflow run যাচাই করতে হবে।
2. নতুন কাজ শুরুর আগে এই tracker-এর DONE আইটেম আবার করা যাবে না; কেবল নতুন evidence-এ regression/defect দেখা গেলে আলাদা finding লিখে কাজ করা যাবে।
3. প্রতিটি CI run-এর ID, tested SHA, Unit Tests result এবং Java Compilation result একই document-এ লিখতে হবে।
4. কোনো item কেবল implementation আছে বলে DONE হবে না; নির্দিষ্ট code path review + regression test + successful CI evidence লাগবে।
5. P1-এর তিনটি বাকি item বন্ধ না হওয়া পর্যন্ত P2 execution work-এ অগ্রসর হওয়া যাবে না (আগে থেকে সম্পন্ন P2 Backup/Restore item পুনরায় খোলা হবে না, যদি না নতুন defect প্রমাণিত হয়)।
6. এই section update করতে হবে; duplicate status document তৈরি করা যাবে না।


### Run #98 failure and correction note (2026-12-09)
- Run #98 ID `48340206499`, tested commit `073ed13`: Unit Tests failed (10,233 tests, 2 failures, 42 skipped); Java Compilation workflow step skipped.
- Both failures were `ReminderDestinationTest.anExplicitSamsungRequestBeatsAnOrbitDefault` on parameterized variants. The new schema accepted only canonical `samsung`/`orbit`, while the established resolver explicitly accepts human-readable labels such as `Samsung Reminder` and `Orbit Reminders`.
- This was a production schema regression, not a test-fixture error. Corrected schema to preserve the resolver's supported human-readable destination labels, bounded to 80 characters, and added explicit schema regression tests. P1 Action schema review remains OPEN until the correction passes CI and the full action-by-action audit is complete.


### Action schema audit continuation — 2026-12-09

- Audited the current `DeviceActionExecutor` switch against `ActionSchema.isKnownType`: all 24 executor action types are explicitly enumerated in the schema's known-type catalog.
- Audited provider parsing: `AssistantReply.fromJson` requires each action to have a string type and JSONObject params, rejects malformed entries, validates each item with `ActionSchema.isValid`, and clears the entire proposed batch if any item is invalid.
- Audited key routes: Calendar multi-event plans delegate semantic parsing to `CalendarActionExecutor.parse`; Routine IF/Extension types remain delegated to `RoutineActionCatalog`; Local AI remains constrained by its independent `LocalActionSchema`.
- Added tests in commit `9882539e77a0e507c61c40db6e8d97a0fa59c34d`: negative parameter cases across executor routes, Calendar event malformed flag/duration/missing-date cases, and an explicit 24-type schema coverage assertion.
- Important limitation: the 24-type assertion confirms catalog presence, not exhaustive semantic equivalence for every parameter or every alternate ingress. This item remains OPEN until these tests run successfully and a deeper parameter-by-parameter audit is completed.
- Current branch HEAD at this note: `9882539e77a0e507c61c40db6e8d97a0fa59c34d`.
- Latest successful CI remains Run #100 on SHA `3c00e26933ffdfde080422512d767de4086b7604`; it does NOT include commit `9882539`. No Actions run for the new test commit was visible at the time of this update.


### Latest schema-validation verification — Run #101 and Calendar time-pair correction (2026-12-09)

- Run #101 ID `48346932445`, tested SHA `9882539e77a0e507c61c40db6e8d97a0fa59c34d`: **SUCCESS**. Native unit tests and Java compilation (no APK) both passed. This verifies the expanded negative-parameter and Calendar malformed-field tests added in that commit; it does not by itself close the full P1 schema audit.
- Further source-to-parser review found that a Calendar event containing `minute` without `hour` passed schema validation, while `CalendarActionExecutor.parse` silently normalized it to an all-day event. The schema now rejects this partial time tuple; added `ActionSchemaCalendarTimePairTest` to verify rejection while preserving valid all-day and complete timed events.
- Production fix commit: `53a9cac1bc139dc94705f892a39f33baa67fe59c`.
- Regression test commit: `62e62b5e9a18c521b4be0d8300ee6136217f1eb2`.
- Run #102 ID `48349115646` was superseded/cancelled during checkout by the newer push. Run #103 ID `48349134242`, testing SHA `62e62b5e9a18c521b4be0d8300ee6136217f1eb2`, is pending at this update; no result is claimed yet.
- Current branch HEAD: `62e62b5e9a18c521b4be0d8300ee6136217f1eb2`.
- P1 full action-by-action schema validation remains OPEN until the complete parameter mapping and alternate ingress audit are finished and final CI passes. No APK, device test, merge, or deployment was performed.


## 22. Latest continuation — Action plan, approval snapshot and failure-chain regressions (2026-12-10)

এই section-টি বর্তমান authoritative continuation। আগের Sections 1, 6 ও 21-এর পুরোনো latest-run/branch-HEAD তথ্য chronological snapshot; বর্তমান status নির্ধারণে এই Section 22 এবং GitHub Actions-এর live result প্রাধান্য পাবে।

### Verified code and test history

| Commit | পরিবর্তন / উদ্দেশ্য | CI evidence |
|---|---|---|
| `29399c5a4d3e769226aac6a82aa4d43106719dce` | `OPEN_APP`-এ dotted package identifier exact package match না পেলে fuzzy app-label fallback বন্ধ; ভুল package identifier অন্য app launch করতে পারবে না। | Run #129 SUCCESS (নিচে) |
| `2d87e9d435c388c8ce986a22cb1ceac3b2b4caa1` | Invalid plan tail থাকলে valid prefix execute না হওয়া এবং frozen approval snapshot regression test যোগ। | Run #131 FAILED: SMS composer handoff-এর expected completion assertion ভুল ছিল; এটি production failure হিসেবে চিহ্নিত নয়। |
| `b4133846bc75a28fdfa8c7fc71097141062d09cc` | SMS external composer-কে full completion নয়, handoff/partial completion হিসেবে test assertion সংশোধন। | Run #132 FAILED; test assertion environment-dependent হওয়ায় test বদলানো হয়েছে। |
| `ae7630bf5f1078688d52c4e45f724f986936c626` | Approval snapshot/one-shot decision test-এ SMS external composer বাদ দিয়ে deterministic clipboard COPY action ব্যবহার; মূল params ও preview mutate করার পরও execution-এ frozen original value ব্যবহৃত হচ্ছে কি না যাচাই। | Run #133 SUCCESS; authoritative verification নিচে। |

### Recent CI history

- Run #118 ID `48469523331`, SHA `606150c0f1ba9e3bdb2e334a5f9db01b0d69217e`: SUCCESS — native unit tests + Java compilation (no APK).
- Run #124 ID `48472373415`, SHA `0ebb9fe11828ade9bda7ce37b315881ff3bf4ede`: SUCCESS — native unit tests + Java compilation (no APK).
- Run #125 ID `48474192980`: FAILED — test compilation issue; test helper/static assertion correction followed.
- Run #126 ID `48474511756`: FAILED — multi-action failure test assumption did not match actual first action behavior.
- Run #127 ID `48477192971`: FAILED — same regression test still depended on an unreliable first action.
- Run #128 ID `48486399870`: FAILED — Robolectric package lookup could resolve a different installed app for a dotted invalid package; production exact-package matching fix followed.
- Run #129 ID `48496559576`, SHA `29399c5a4d3e769226aac6a82aa4d43106719dce`: SUCCESS — native unit tests + Java compilation (no APK). Exact package launch correction verified.
- Run #130 ID `48501503262`: CANCELLED/superseded; not verification evidence.
- Run #131 ID `48501592338`, SHA `2d87e9d435c388c8ce986a22cb1ceac3b2b4caa1`: FAILED — frozen approval test incorrectly expected SMS composer handoff to report full completion.
- Run #132 ID `48503323549`, SHA `b4133846bc75a28fdfa8c7fc71097141062d09cc`: FAILED — approval snapshot test still relied on external SMS composer behavior in Robolectric. Replaced with deterministic COPY action.
- **Run #133 ID `48505218875`, SHA `ae7630bf5f1078688d52c4e45f724f986936c626`: SUCCESS.**
  - Job `149009269880`: `Native unit tests and Java compilation (no APK)`.
  - `Run app and local component unit tests`: SUCCESS.
  - `Compile app and local component (no APK)`: SUCCESS.
  - The approval test verifies original action params and the displayed preview can both be mutated after submission without changing the frozen execution value; repeated allow/cancel callbacks settle the chain only once.
  - Run link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48505218875

### Current branch state and remaining scope

- Branch: `feature/jarvis-local-agent-2026-12-08`.
- Verified HEAD at this update: `ae7630bf5f1078688d52c4e45f724f986936c626`.
- The following previously completed items remain DONE and are not reopened: P0 plan snapshot/detached preview base implementation (Run #49); P1 extension duplicate/late completion one-shot guard (Run #51); P1 untrusted `continueOnFailure` override rejection (Run #57); P2 Routine Backup/Restore malformed/tampered action and branch validation (Run #60).
- Additional verified coverage: whole-plan rejection when an invalid tail follows a valid prefix; multi-action failure stops later steps and reports partial completion; protected-action cancellation stops later steps; frozen approval preview and one-shot decision; extension duplicate completion and stale Activity URL-launch guard.
- P1 remains OPEN:
  1. [x] Main executor actions have table-driven unknown/extra-key rejection coverage; Run #149 passed. Remaining: exhaustive required/optional field, type and range mapping for every action/provider ingress.
  2. [x] Alternate ingress/direct-executor call-site review for provider, chat/overlay recovery, Routine/widget/tile/Deck, local routing, Accessibility and protected-action executor guards. Source review + regression coverage verified by Run #146.
  3. [x] Exact-action one-shot grant snapshot binding regression and direct-executor protected-action tests (SMS/SMS_CONTACT/SHARE/Calendar/DIAL) passed in Run #149. Remaining: close exhaustive protected-action classification including resolved-contact and all destructive/data-changing ingress variants.
- P2:
  1. [x] Asynchronous extension lifecycle/stale callback review: duplicate/late one-shot completion, hard wall-clock timeout, active/queued network cancellation, late-result suppression and stale/destroyed Activity URL-launch rejection. Source tests verified by Run #146; real-device/process-death behavior remains a separate device verification item.
  2. [x] Multi-action failure/cancel/reject/partial-execution regression coverage: invalid-tail whole-plan rejection, confirmation decline stops later steps, failed step stops later actions and reports partial completion; verified by Run #146.
- Next engineering steps: continue the full source-to-test action schema audit and protected-action confirmation mapping, then complete broader multi-action edge coverage. Do not mark all P1/P2 complete: schema and protected-action work remain open.
- Verification scope: Run #146 is native unit tests + Java compilation only. No APK build, real Android 10/API 29 device test, merge, release or production deployment was performed.


## 23. Alternate execution ingress + asynchronous extension lifecycle review (2026-12-10)

**Status: SOURCE REVIEW + REGRESSION TESTS VERIFIED — Run #146 SUCCESS. The two requested source-level reviews are closed; real-device/process-death runtime verification remains separate.**

### Alternate ingress / direct executor review

Reviewed the primary ingress and action-execution surfaces on `feature/jarvis-local-agent-2026-12-08`:

- Main chat and voice overlay submit provider/routine action batches through `OrbitActionEngine.execute(...)`.
- Scheduled Routine execution, Routine widget execution, Quick Settings Routine tile, and Deck Routine tiles converge on the shared engine / Routine runner.
- `OrbitWidgetExecutor.toggleFlashlight` is the only separate direct `DeviceActionExecutor.executeDetailed` call found in the reviewed widget/tile path; it constructs only the non-confirmation `FLASHLIGHT` toggle after the camera torch callback.
- Chat and Voice Overlay action cards contain direct calls for Samsung Reminder → Orbit Reminder fallback and the explicit “Turn off” reversal control. The fallback constructs a fresh `SET_REMINDER` action; reversal helper only constructs `FLASHLIGHT off` or `SET_DND off`. These are intentionally non-confirmation action types. Any action with `requiresConfirmation` still fails closed in `DeviceActionExecutor.executeDetailed(...)` without an exact one-shot grant.
- Protected literal DIAL has its own number-bound EmergencyDialGuard grant; DIAL_CONTACT is checked again after contact resolution. SMS/SMS_CONTACT/SHARE and Calendar writes are action-level confirmation-required.
- `OrbitLocalActionRouter` produces/validates proposals; it does not call the device executor. Accessibility screen actions use their separate explicit confirmation contract, not a hidden DeviceActionExecutor route.
- Calendar retry from both Chat and Overlay re-enters `OrbitActionEngine` and requests a fresh confirmation; persisted action-card state is not treated as an approval token.

Regression coverage added to `ActionSchemaTest` for direct executor calls: SMS, SMS_CONTACT, SHARE, Calendar write, and protected DIAL. It asserts protected calls do not open an external activity without the relevant grant.

### Asynchronous extension lifecycle review

- Extension actions are dispatched asynchronously: HTTPS work uses the bounded connect/read timeout configuration and background executor; reviewed URL launch returns to the main thread and re-checks whether the originating Activity is finishing/destroyed before starting an Intent.
- The Action Engine already accepts only the first extension completion, preventing duplicate/late callbacks from reporting a step or advancing a Routine twice.
- Added a second one-shot completion guard at the extension executor boundary. This protects direct/future callers too, and makes a first timeout/cancel terminal result win over a later network result.
- Added tests for executor-level first-terminal-result behavior and for a destroyed Activity being ineligible for a delayed URL launch. Existing tests continue to cover duplicate engine callback delivery and finished Activity rejection.
- Scope limitation: CI tests exercise lifecycle guards deterministically; they do not constitute a real-device network outage/TLS timeout test or prove Android process-death behavior. Those remain explicit runtime/device checks, not inferred from Robolectric.

### Commits and CI

| Commit | Change |
|---|---|
| `9a848ebcf3f8108080db8017e5709cfb8062dcf8` | Add executor-boundary one-shot extension completion guard. |
| `c77a426faa898432e52f1bd1ab9a6570e51f6520` | Add extension completion and destroyed-Activity lifecycle tests. |
| `12a1aa7adda342c4a8350b4d6bc9414139a9c7d2` | Add direct-executor approval-bypass regression coverage. |
| `1151389cbc7672613a6f745884969c323eb60b6e` | Keep guarded completion reference effectively final for Java lambda capture. |
| `99934940daad366ef2a4a2a6aa7acb49c19b5f0a` | Assert no external Activity is launched by direct protected-action ingress. |

- Run #137 (SHA `93439fb61af6cdcd6a019f1e5f2c344aae4b92e0`) and Run #138 (SHA `1151389cbc7672613a6f745884969c323eb60b6e`) were automatically cancelled by the workflow's same-branch concurrency policy when newer commits superseded them; they are not test failures and not test evidence.
- Run #139 (`48508916748`, SHA `99934940daad366ef2a4a2a6aa7acb49c19b5f0a`) was superseded by later lifecycle hardening and is not final evidence.
- Run #146: `48510736346`, exact tested code SHA `2f51d74784d2ff33b955be541e10c7713958bf2b` — **SUCCESS**. Job `149028027955`: unit tests SUCCESS; Java compilation (no APK) SUCCESS. Link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48510736346
- The requested source-level alternate ingress/direct executor and asynchronous extension lifecycle reviews are closed at CI level. This does not close the separate P1 action-schema/protected-action work or device runtime verification.
- No APK build, merge, production deployment, or Android device test was performed.


### 23.1. Hard timeout and cancellation follow-up

- Added a hard wall-clock deadline based on the installed extension action's validated `timeoutSeconds` (clamped defensively to 1–60 seconds). This closes the gap where a peer could trickle response bytes and repeatedly reset the socket idle timeout.
- When the deadline wins, the operation is settled once, the active `HttpURLConnection` is disconnected, queued work sees the cancellation flag before connecting, and a delayed reviewed-URL launch checks cancellation before starting an external Activity. Any later network result is ignored by the one-shot completion guard.
- A normal completion removes the deadline; duplicate, late, and timeout results cannot finish or advance the Action Engine more than once.
- Added deterministic tests for timeout-vs-late-result, early-completion-vs-timeout, active/late-attached connection cancellation, executor-level one-shot delivery, and destroyed Activity rejection.
- Follow-up code commits: `dd2ba566bc336ed845531f7e3688b87849042564`, `716b3e4dc1520d799fc5d2b8699a1321a6933fb1`, `37388976b02cd3ec59e921c53c3c71db0835daab`, `2fe01bd23aa0677c524aa5b0eb2fcf8d343efa2e`; lifecycle tests: `b7eb2d0b88e935cdfe41561fc1e892b748d610a2`, `283ec5e26021060ae99f0f253db59a9d9d6dfb50`.
- Run #144 (`48510140528`, SHA `283ec5e26021060ae99f0f253db59a9d9d6dfb50`) failed at Java compilation because the new cancellation parameter had not yet been added to the URL-launch method signature. Fixed in `2fe01bd23aa0677c524aa5b0eb2fcf8d343efa2e`.
- Run #145 (`48510493093`, SHA `2fe01bd23aa0677c524aa5b0eb2fcf8d343efa2e`) failed at test compilation because a SHARE test action was declared twice in one method. Fixed by reusing the existing action in `2f51d74784d2ff33b955be541e10c7713958bf2b`.
- Run #146: `48510736346`, exact SHA `2f51d74784d2ff33b955be541e10c7713958bf2b` — **SUCCESS**. Unit tests and Java compilation (no APK) both passed. Link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48510736346


## 24. Full remaining non-device regression pass (2026-12-10)

- Additional schema test commit: `2ef1ca7520c8b58b45d0f6adf18acbafa7855ec4` adds a table-driven test that first accepts a valid baseline and then rejects an unknown parameter key for every main executor action type.
- Protected-action test commit: `f2b057101ed256bd239c4630849c59e4eda3869a` adds exact-action snapshot binding and one-shot consumption coverage for `ActionExecutionGrant`, and initially added a CREATE_EVENT confirmation assertion.
- Policy correction: `CREATE_EVENT` intentionally opens Android's event composer for the user to review/save; it is not the persisted Calendar write protected by the always-confirm rule. `ADD_CALENDAR_EVENTS` is the protected Calendar write. Removed the incorrect CREATE_EVENT expectation in `7b632e9a16db85b9b07aac4fc658efc6728c18c8`; existing direct-executor tests cover ADD_CALENDAR_EVENTS.
- Run #147 (`48515578748`, SHA `f2b057101ed256bd239c4630849c59e4eda3869a`) was superseded/cancelled when the closed-schema regression was added; not test evidence.
- Run #148 (`48515704535`, SHA `2ef1ca7520c8b58b45d0f6adf18acbafa7855ec4`) was superseded/cancelled by the Calendar policy correction; not test evidence.
- Run #149: `48516205758`, exact SHA `7b632e9a16db85b9b07aac4fc658efc6728c18c8` — **SUCCESS**. Native unit tests and Java compilation (no APK) both passed. Link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48516205758
- Run #149 verifies the newly added regression tests. Do not treat the entire schema/protected-action audit as complete until the remaining exhaustive source-to-test mapping is closed. Multi-action failure/cancel/partial-execution test coverage is marked verified by Run #146. No APK, merge, deployment, or Android device test.


## 25. Current Local Action System checklist — authoritative summary (2026-12-10)

This section supersedes earlier checklist snapshots for the current status. Count only the nine listed source/CI phases below as completed/pending; P3 device testing is intentionally excluded from the non-device completion count.

| Priority | Phase | Current status | Evidence |
|---|---|---|---|
| P0 | Action-plan snapshot / detached preview fix | DONE | Run #49 SUCCESS |
| P1 | Extension duplicate/late completion callback guard | DONE | Run #51 SUCCESS |
| P1 | Action schema and parameter validation | DONE — source-to-test matrix, parameter types/ranges/cross-field contracts, provider batch validation, unknown/extra-key rejection | Runs #151 and #158 SUCCESS |
| P1 | Direct Executor / alternate ingress approval-bypass review | DONE at source/CI level | Run #146 SUCCESS |
| P1 | Untrusted continueOnFailure cannot override stop-on-failure | DONE | Run #57 SUCCESS |
| P1 | Calendar, Dial, SMS and other protected-action confirmation coverage | DONE — mandatory classification, resolved-contact Dial preview, direct-executor rejection, exact-action one-shot approval and cancel-stop coverage | Runs #151 and #158 SUCCESS |
| P2 | Routine Backup/Restore tampered Action/branch validation | DONE | Run #60 SUCCESS |
| P2 | Extension asynchronous lifecycle and stale callback review | DONE at source/CI level | Run #146 SUCCESS |
| P2 | Multi-action failure and partial execution | DONE for current regression scope | Run #146 SUCCESS |
| P3 | Android 10/API 29 real-device verification | NOT STARTED — intentionally deferred | Requires separate device test |

**Summary:** 9/9 non-device CI/source phases are DONE. P3 Android 10/API 29 real-device verification remains NOT STARTED and is tracked separately; it was explicitly excluded from the non-device completion count.


## 26. Schema parameter matrix follow-up — Run #151 (2026-12-10)

- Test commit `dc0e5f17b14ac37fcb5a76f21101d96bfe27a849` added broader parameter type/range/cross-field validation and confirmation-classification tests in `ActionSchemaTest.java`.
- Run #150 ID `48519684399` FAILED because the test incorrectly expected the schema to reject a normal `http://` web URL; the URL policy intentionally accepts ordinary HTTP and HTTPS links. This was a test expectation defect, not a production-code failure.
- Corrected the unsafe URL test to use the executable `javascript:` scheme in commit `02f0aec0b1221caf4a36102daac8513d29a2afc8`.
- **Run #151 ID `48521200380`, exact tested SHA `02f0aec0b1221caf4a36102daac8513d29a2afc8`: SUCCESS.**
  - Job `149064083479`: `Native unit tests and Java compilation (no APK)`.
  - Android SDK setup, Gradle setup, app/local unit tests, and Java compilation all completed successfully.
  - Link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48521200380
- The added tests now cover representative accepted shapes, wrong types, numeric bounds, cross-field contracts, invalid Calendar event fields, unsafe URL schemes, and unknown/extra keys for each main executor action type. Mandatory confirmation classification tests cover SMS, SMS_CONTACT, SHARE, ADD_CALENDAR_EVENTS, and protected literal DIAL numbers; exact-action one-shot grant binding remains covered.
- **P1 is not yet closed solely by this run.** The remaining audit still requires a source-to-test map for all required/optional parameters and confirmation-sensitive variants, especially resolved-contact DIAL preview/approval and the full set of data-changing paths. Keep the two P1 phases PARTIAL until that review and its regression coverage are complete.
- No APK build, Android device test, merge, release, or production deployment was performed.

## 27. P1 source-to-test map and confirmation gap closure — 2026-12-10

### ActionSchema source-to-test map

Source of truth: `app/src/main/java/com/orbit/assistant/ActionSchema.java`. The required/optional contract below reflects the executor's actual fallback/default behavior, not a new capability.

| Action | Required parameters | Optional parameters / contract | Regression coverage |
|---|---|---|---|
| OPEN_SETTINGS, OPEN_INTERNET_PANEL, OPEN_BLUETOOTH_SETTINGS | none | no extra keys | `everyMainActionRejectsUnknownParameterKeys`, `validatesEveryMainActionShapeAndRejectsRuntimeOnlyReminderFields` |
| OPEN_APP | app or package (at least one) | app preferred when present; package fallback | `executorFallbackParametersCannotBeMaskedByEmptyPreferredKeys`, `rejectsInvalidMainActionParametersAcrossExecutorRoutes` |
| SET_TIMER | none (executor default 60 seconds) | seconds 1..604800; label | `acceptsRepresentativeExistingMainActions`, `validatesExecutorParameterTypesRangesAndCrossFieldContracts` |
| SET_ALARM | hour 0..23, minute 0..59 | label | `validatesEveryMainActionShapeAndRejectsRuntimeOnlyReminderFields`, `validatesExecutorParameterTypesRangesAndCrossFieldContracts` |
| SET_REMINDER | exactly one schedule form: triggerAtMillis OR full year/month/day/hour/minute tuple | message/label, repeat, destination; date tuple must be valid; reminderId is execution-only | `validatesEveryMainActionShapeAndRejectsRuntimeOnlyReminderFields`, `acceptsSupportedHumanReadableReminderDestinationLabels`, `reminderRepeatAndCalendarSourceUrlUseExecutorSupportedValues`, `validatesExecutorParameterTypesRangesAndCrossFieldContracts` |
| CREATE_EVENT | none (Android composer defaults title) | title, description, beginMillis, endMillis; end requires later begin | `validatesEveryMainActionShapeAndRejectsRuntimeOnlyReminderFields`, `validatesExecutorParameterTypesRangesAndCrossFieldContracts` |
| ADD_CALENDAR_EVENTS | events array (1..MAX_EVENTS) | event fields individually bounded; valid date/time/timezone and HTTPS sourceUrl | `calendarEventSchemaRejectsMalformedEventFieldsAndOversizedBatch`, `reminderRepeatAndCalendarSourceUrlUseExecutorSupportedValues` |
| NAVIGATE | query or destination | both accepted; query preferred | `executorFallbackParametersCannotBeMaskedByEmptyPreferredKeys`, `rejectsInvalidMainActionParametersAcrossExecutorRoutes` |
| DIAL | number | none | `validatesExecutorParameterTypesRangesAndCrossFieldContracts`, `EmergencyDialGuardTest` protected/ordinary number cases |
| DIAL_CONTACT | name | none; resolved to an execution-only DIAL before preview | `resolvedContactDialUsesExactNumberAndProtectedNumberConfirmation` |
| SMS | number | body | `sensitiveActionsAlwaysRequireConfirmationAndDirectExecutorCannotBypass`, `mandatoryConfirmationClassificationCannotBeDisabledByIngressFlag` |
| SMS_CONTACT | name | body | same direct-executor and mandatory-confirmation tests above |
| SET_VOLUME, SET_BRIGHTNESS | exactly one of percent 0..100 or delta -100..100 | mutually exclusive | `validatesExecutorParameterTypesRangesAndCrossFieldContracts`, `rejectsInvalidMainActionParametersAcrossExecutorRoutes` |
| SET_DND | enabled boolean | none | `validatesExecutorParameterTypesRangesAndCrossFieldContracts` |
| MEDIA_CONTROL | supported command enum | none | `closedExecutorVocabulariesAreValidatedAtSchemaBoundary` |
| SET_RINGER_MODE | supported mode enum | none | `closedExecutorVocabulariesAreValidatedAtSchemaBoundary` |
| WEB_SEARCH | query | none | `rejectsInvalidMainActionParametersAcrossExecutorRoutes` |
| OPEN_URL | valid openable HTTP(S) URL | none | `rejectsWrongTypesAndOutOfRangeValues`, `validatesExecutorParameterTypesRangesAndCrossFieldContracts` |
| SHARE, COPY | text | none | `everyMainActionRejectsUnknownParameterKeys`, `rejectsInvalidMainActionParametersAcrossExecutorRoutes`; confirmation/direct-executor tests below |

Common schema tests:
- `everyMainActionRejectsUnknownParameterKeys` supplies a valid baseline for every main executor action and proves an added unknown key rejects it.
- `validatesExecutorParameterTypesRangesAndCrossFieldContracts` covers wrong JSON types, integer/range boundaries and cross-field requirements.
- `providerJsonRejectsWholeBatchWhenAnyActionIsInvalid` and `providerJsonAcceptsFullyValidBatchAndRejectsMalformedEntry` cover provider envelope and all-or-nothing batch ingress.
- Routine IF/extension actions remain under the restricted `RoutineActionCatalog`; they are not widened by this main action matrix.

### Confirmation classification after source review

Mandatory regardless of provider's `requiresConfirmation=false` flag:
- `SET_REMINDER`: local ReminderStore record is created immediately.
- `COPY`: replaces the current clipboard contents.
- `SMS`, `SMS_CONTACT`, `SHARE`: external communication/share surface.
- `ADD_CALENDAR_EVENTS`: writes Calendar provider records.
- `DIAL` / resolved `DIAL_CONTACT` only when the resolved number is in EmergencyDialGuard's protected set.

Intentionally not mandatory at this layer:
- `CREATE_EVENT` opens Android's Calendar event composer; the user still reviews and taps Save. It does not write directly to Calendar.
- Ordinary `DIAL` opens Android's dialer only (ACTION_DIAL); the user decides whether to place the call.
- Timer/alarm and device-setting actions remain direct execution of the user's explicit device command; they do not write private app records or silently send communications.

Coverage:
- `mandatoryConfirmationClassificationCannotBeDisabledByIngressFlag` covers mandatory types and confirms CREATE_EVENT remains a user-save handoff.
- `sensitiveActionsAlwaysRequireConfirmationAndDirectExecutorCannotBypass` proves direct executor calls cannot bypass SMS, SMS_CONTACT, SHARE, Calendar, Reminder, clipboard or protected Dial gates.
- `resolvedContactDialUsesExactNumberAndProtectedNumberConfirmation` proves the resolved-contact execution snapshot carries the exact number into the preview and that a protected number forces confirmation.
- `ActionExecutionGrantTest` / `confirmationGrantIsBoundToExactActionSnapshotAndIsOneShot` and `OrbitActionEngineTest.approvedActionUsesFrozenSnapshotAndOnlyOneDecision` cover preview-to-execution binding and one-shot approval.
- `OrbitActionEngineTest.decliningAProtectedActionStopsEveryLaterStep` covers cancel stopping the remaining chain.
- Contact-provider lookup itself is not simulated as a real phone contact database; the unit test covers the deterministic resolved-number-to-preview boundary. Android 10 real-device contacts/runtime behavior remains in the explicitly deferred device phase.

### Code changes and CI

- Commit `0d09a9856a80b93a618f7cb8663f36a65549f9c1`: make SET_REMINDER and COPY mandatory preview/confirmation actions.
- Commit `8b98acd9724e0740c4ac9f2fa122fc1e81f168e5`: direct-executor and mandatory-classification regression tests for Reminder and clipboard writes.
- Commit `e3433be0569c9a68ff8edb6b336e7ff75fe855f3`: isolate execution-only resolved contact DIAL snapshot construction for testability.
- Commit `89843bedecd2bcf9d55826e8f914e2d5b4e257ad`: test exact resolved contact number, protected-number classification and preview text.
- Runs #152, #153 and #154 were superseded/cancelled while these closely related commits were pushed; they are not test evidence.
- Run #155 ID `48524069872`, exact final source/test SHA `89843bedecd2bcf9d55826e8f914e2d5b4e257ad`: **IN PROGRESS** at the time of this update. Await its native unit tests and Java compilation (no APK) before changing the two P1 rows to DONE.
- No APK build, Android device test, merge, release or production deployment.

## 28. Run #155 failure analysis and Reminder test alignment — 2026-12-10

- Run #155 ID `48524069872`, tested SHA `89843bedecd2bcf9d55826e8f914e2d5b4e257ad`: **FAILED**. The app/local unit-test step failed; Java compilation was skipped.
- Job log reports 16 failures, representing 8 `ReminderDestinationTest` cases executed on both Robolectric API 29 and API 35. All failures were caused by the tests calling the direct executor without a confirmation grant after `SET_REMINDER` was intentionally changed to require approval. The direct executor correctly returned `cancelled`; this is the expected security behavior, not evidence that reminder creation or Samsung handoff itself is broken.
- Corrected the executor-focused ReminderDestination tests to model an explicit user approval by issuing the exact one-shot `ActionExecutionGrant` and passing it to `executeDetailed`. The direct-executor no-grant rejection regression in `ActionSchemaTest` remains intact.
- The multi-step Samsung handoff test now supplies an auto-allow confirmation handler, asserts that only the first reminder receives approval, and continues to assert that the second external screen is not opened behind the first.
- Test alignment commits: `d7332a7160b0bbae33128226650fb01ada5bae91` (first test adjustment, superseded during correction), `44b977623a0ef2e7bfb30b0d6e85a1af43401179` (approved-execution helper applied), and `4588032117f0f5242d0bb1170ef77ff54f6a37de` (helper calls the executor with the grant).
- Runs #156 and #157 were cancelled/superseded while the test correction commits were pushed; they are not test evidence.
- Run #158 ID `48525848555`, exact SHA `4588032117f0f5242d0bb1170ef77ff54f6a37de`: **QUEUED / awaiting CI** at this update. Do not close either P1 item until this run passes all unit tests and Java compilation.
- No APK build, Android device test, merge, release, or production deployment.


## 29. Final P1 closure — Run #158 SUCCESS (2026-12-10)

- Run #158 ID `48525848555`, exact tested SHA `4588032117f0f5242d0bb1170ef77ff54f6a37de`: **SUCCESS**.
- Job `149080242781`, `Native unit tests and Java compilation (no APK)`: SUCCESS.
- All relevant job steps completed successfully: checkout, Java 17, Android SDK setup/package installation, Gradle setup, app/local component unit tests, and Java compilation. The workflow did not build an APK.
- The final Reminder test correction issues an `ActionExecutionGrant` only for the approved execution path and passes it into `executeDetailed`; the direct-executor no-grant rejection test remains in place. The multi-step Samsung handoff test also verifies that approval is not reused for the next reminder.
- Together with Run #151, this closes the remaining non-device P1 work:
  1. **Action schema and parameter validation — DONE:** required/optional contract map and source-to-test matrix recorded in section 27; representative valid/invalid types, bounds, cross-field rules, provider all-or-nothing validation, and unknown/extra-key rejection pass.
  2. **Protected Action confirmation coverage — DONE:** Reminder, clipboard, SMS, SMS contact, Share, Calendar provider writes and protected Dial paths are covered; resolved-contact Dial preview uses the exact resolved number; approval is bound to the exact action snapshot and consumed once; cancel stops later actions.
- Authoritative non-device checklist: **9/9 phases DONE**. P3 Android 10/API 29 real-device verification remains **NOT STARTED / deferred**, and is not represented as CI-tested.
- No APK build, Android device test, merge, release, or production deployment was performed.
- Run link: https://github.com/sakib-s-projects/JARVIS-Mobile-Secure/actions/runs/48525848555


## 30. Local Brain phase plan recorded — 2026-12-10

- Added [JARVIS-LOCAL-BRAIN-ROADMAP.md](JARVIS-LOCAL-BRAIN-ROADMAP.md) as the single detailed phase plan for Local Brain.
- Ten phases are defined: (1) existing source audit, (2) runtime/model feasibility benchmark, (3) local inference adapter and Chat engine, (4) Bengali-first quality, (5) conversation context, (6) existing Memory integration, (7) structured Function Calling, (8) existing Action System integration, (9) offline/reliability/privacy/resource hardening, and (10) final acceptance/handover.
- The roadmap explicitly preserves the completed Action System and existing Reminder, To-do, Routine, Memory, Smart Vault, Accessibility and Backup/Restore implementations. It prohibits a parallel action engine, direct model-to-executor calls, silent cloud fallback, automatic model downloads and model weights in the APK.
- Model/runtime candidates remain research/benchmark-only; the existing MediaPipe Local component remains the baseline pending evidence. No model/runtime/dependency or app source was changed by this planning update.
- Voice Input/Sherpa ASR and Voice Output/TTS are explicitly deferred until Local Brain is formally complete; no parallel voice work.
- At plan creation: Local Brain is NOT STARTED; source audit is next. This is a planning/documentation update, not implementation or inference evidence.
- No tests were run for this documentation-only update. No APK build, device test, merge, PR, release or deployment was performed.


## 31. Local Brain source audit — 2026-12-10

- Completed a source/configuration/test-inventory audit at pre-audit HEAD `f244576b0a61d5223c76e2e3359b9eb32f846162`.
- Full findings: [JARVIS-LOCAL-BRAIN-SOURCE-AUDIT.md](JARVIS-LOCAL-BRAIN-SOURCE-AUDIT.md).
- Classification: **PARTIALLY IMPLEMENTED / NOT ACCEPTED AS COMPLETE**. Existing MediaPipe GenAI optional component, Qwen2.5 chat/action model specs, secure Binder boundary, verified user-triggered model download, local provider, context fitting, Memory, and strict action proposal schema already exist.
- Main P1 findings: no target-device inference evidence; two model engines can remain resident; combined model files are ~2.15 GB before runtime memory and exceed the stated under-2-GB free-storage budget; Bengali-first quality has no model result evidence; LocalLlmEngine's 10-minute deadline can call onDone with partial output; semantic action fallback can continue to the selected cloud provider; unavailable stored Local provider may resolve to ChatGPT for new chats.
- P2 findings: MemoryStore payload is plain JSON in app-private SharedPreferences (no application-layer encryption in this class); token budgeting is heuristic rather than tokenizer-based; Function Calling is a narrow fixed device-action allowlist, not general tools; no Local vision; no target-device PSS/latency/thermal report.
- Positive security foundations and existing components to preserve are documented in the audit report.
- Next work should address the P1 findings and run real inference/benchmark before selecting a new runtime or declaring Brain complete.
- Audit was source-only. No app code, dependencies, model weights, or runtime changed. No model inference, tests, APK build, Android device test, merge, PR, release or deployment was performed.


## 32. User-confirmed JARVIS architecture and delivery order — 2026-12-11

- The user confirmed the three-part product architecture:
  1. **Cloud AI — Brain:** Gemini, OpenAI and other available APIs remain the primary layer for complex reasoning, analysis, research, advanced Vision and Image Generation.
  2. **Local AI — Hands:** on-device phone control, existing Local Actions, offline assistance and lightweight local fallback/helper duties. Local models must not replace Cloud AI or be assigned unnecessary heavy reasoning work.
  3. **Smart Vault — Secure Memory:** private information storage, Backup and Restore as a separate product layer.
- Fixed delivery order: (1) make the Brain/Chat experience usable so the user can start using JARVIS; (2) add Voice Input and Voice Output after the Brain/Chat stage; (3) begin new/broader Smart Vault work only after both Voice stages; (4) improve JARVIS incrementally from real usage.
- Existing MemoryStore and Backup/Restore code remains preserved; deferring Smart Vault does not mean deleting or disabling existing memory features.
- The roadmap was updated to make Cloud AI the primary Brain and Local AI the supporting Hands/local helper. The current engineering track continues on Local AI reliability and safe integration, without replacing configured Cloud providers.
- No voice or Smart Vault implementation was started by this architecture update. No model inference or tests were run for this documentation change.


## 33. Local inference terminal-state hardening — 2026-12-11

- Fixed the audited P1 defect in `local/src/main/java/com/orbit/assistant/local/LocalLlmEngine.java`: reaching the 10-minute generation deadline no longer calls `onDone` with partial text. A timeout now ends through `onError("Generation timed out")`; explicit user cancellation ends through `onError("Generation cancelled")`; only the native completed callback can produce `onDone`.
- Added a bounded 5-second cancellation grace period so a native cancellation that does not return a done callback cannot hold the serial inference executor for the full 10-minute generation deadline.
- Added `LocalLlmEngineCompletionTest` covering timeout, explicit cancellation, successful completion, one-shot terminal delivery, late partials, and native failure after partial output. These are terminal-contract unit tests; they do not load MediaPipe or model weights.
- Commits: first implementation `d933a9fd180c70dfc64237d63ceed586b8d210b2`; cancellation grace `9ff32b689cc029edece5f0828211958c01526855`; regression tests `9613636bcdea405d35ca5be017976888bfb82c58`; cancellation-deadline race correction `ada4646f24b1b582ee2ff748b21431bd0f2db8fa`.
- Latest source/test HEAD: `ada4646f24b1b582ee2ff748b21431bd0f2db8fa`.
- Native test workflow runs currently visible: no run yet for latest HEAD. Earlier runs #159/#160 are on superseded SHAs and cannot verify the final cancellation-deadline race correction.
- Status: **IMPLEMENTED; CI VERIFICATION PENDING**. Do not close P1 until a native unit-test + Java compilation run succeeds on the exact latest HEAD.
- No model inference, APK build, Android device test, merge, PR, release or deployment was performed.


## 34. P1 verification and local-action cloud-fallback correction — 2026-12-11

- P1 #5 (generation timeout/cancellation): **CI VERIFIED** on Run #162, SHA `ada4646f24b1b582ee2ff748b21431bd0f2db8fa`. Native unit tests and Java compilation succeeded. This is not a physical Android inference test.
- P1 #6 (local semantic device action failure silently falling through to Cloud AI): implementation changed in `OrbitLocalActionRouter` and `AssistantClient`. Once a device command is routed to the optional local action model, refusal, malformed output, unavailable component, model error or timeout now reports a local error; it does not call the cloud provider. Users can explicitly choose a cloud provider for a general question, but this device-command path does not silently forward the request.
- The handle API no longer accepts a provider fallback Runnable. The caller sends non-action requests directly to the provider only when the local action route was not selected.
- P1 #6 status: **IMPLEMENTED; CI VERIFICATION PENDING**. Latest code SHA must pass the native unit-test and Java-compilation workflow before this can be closed.
- P1 #1-4 and #7 remain open. No APK, physical-device test, model download, merge, PR, release or deployment was performed.


## 35. Local action routing CI and explicit provider preservation — 2026-12-11

- P1 #6 (local semantic device-action failure must not silently fall through to Cloud AI): **CI VERIFIED** by Run #165, SHA `d278895af7c7829405b2ae82a2ac564803d06f5a`. The native unit-test and Java compilation job completed successfully. Run #164 was cancelled when a subsequent commit superseded it; it is not counted as evidence.
- P1 #7 (unavailable saved Local provider silently replaced by ChatGPT for new chats): source change now preserves the exact explicit provider selection in `AiProviders.active()` and `AiSelections.globalDefault()`. If Local is unavailable, its own provider error is returned; no implicit cloud substitution occurs. Added a regression test covering active/default/new-chat selection and the Local-unavailable error path.
- P1 #7 status: **IMPLEMENTED; CI VERIFICATION PENDING** on the latest source/test commit. The preceding intermediate run #167 is not final evidence for the final regression-test commit.
- P1 #1-4 remain open: real Android 10 inference evidence; single-model/RAM policy; combined storage safety; Bengali-first inference quality. No model download, APK build, device test, merge, PR, release or deployment was performed.


## 36. Local model residency and download storage-race hardening — 2026-12-11

- P1 #2: `LocalLlmEngine.ensureLoaded()` now evicts/closes the other slot before loading the requested model. The existing inference executor is serial, so this enforces at most one resident native model across CHAT and ACTION instead of allowing both large models to remain loaded. This is a source-level policy change; it is not measured RAM/PSS evidence.
- P1 #3: `ComponentDownloadWorker` now uses one shared download lock across both model slots and rechecks remaining storage after acquiring the lock, immediately before streaming. This closes the race where separate CHAT/ACTION starts could both pass a stale free-space check and then download simultaneously. Existing per-download 500 MiB safety margin remains.
- P1 #2/#3 status: **IMPLEMENTED; CI VERIFICATION PENDING** on the latest commit. No model download was started. The model sizes still total about 2.15 GB if both are stored, so this does not make both models fit the user's under-2-GB free-space budget; it only prevents concurrent downloads and concurrent native residency.
- P1 #4: the repository already has a 20-case Bengali/English/code-switch fixture and a protocol, but no inference outputs or quality scores. No quality claim is made. Actual scoring still requires running a compatible model/runtime and recording raw output and timings.
- Latest changes are on the working feature branch only. No APK build, physical-device inference, merge, PR, release or deployment was performed.


## 37. তিন-স্তম্ভ Architecture Principle ও Local model-size policy পুনর্নিশ্চিত — 2026-12-11

- ব্যবহারকারী পুনরায় নিশ্চিত করেছেন JARVIS-এর চূড়ান্ত architecture: **Cloud AI = Brain**, **Local AI = Hands**, **Smart Vault = Secure Memory**। Cloud AI (Gemini, OpenAI ও অন্যান্য configured API) প্রধান reasoning/analysis/research/advanced Vision/Image Generation layer; Local AI ফোন নিয়ন্ত্রণ, বিদ্যমান Local Actions ও Offline Assistance; Smart Vault ব্যক্তিগত তথ্যের secure storage, Backup ও Restore।
- Local AI-এর Hands দায়িত্ব পালনের জন্য বড় general-purpose chat model বাধ্যতামূলক নয়। Android APIs, deterministic routing এবং বিদ্যমান Action System-কে অগ্রাধিকার দিতে হবে; ছোট/দক্ষ intent model কেবল measured need থাকলে বিবেচ্য।
- বর্তমান Qwen chat (~1.60 GB) ও action (~547 MB) model files কেবল benchmark candidates; এগুলো architecture-এর আবশ্যিক অংশ নয়। কোনো model download বা runtime expansion অনুমোদিত নয় যতক্ষণ না বাস্তব প্রয়োজন, Android 10/4 GB RAM ও free-storage fit, latency/battery benchmark এবং ব্যবহারকারীর অনুমোদন প্রতিষ্ঠিত হয়।
- Local model unavailable বা action failure হলে নীরবে Cloud-এ forward নয়। Cloud Brain-এর সাধারণ Chat path আলাদা এবং primary থাকবে।
- Delivery order অপরিবর্তিত: usable Brain/Chat → Voice Input/Output → Smart Vault expansion → incremental improvement. Existing MemoryStore ও Backup/Restore সংরক্ষিত থাকবে।
- এই commit কেবল architecture/roadmap documentation update; কোনো model download, APK build, device action/test, merge, PR, release বা deployment নয়।


## 38. Bengali deterministic Local Hands foundation — 2026-12-11

- Extended the existing `LocalCommandRouter` with a small, exact-match Bengali command layer for phone actions. Supported forms include flashlight on/off, Do Not Disturb on/off, opening Settings, and explicit brightness/volume percentage settings.
- Bengali decimal digits (০–৯) are normalized for numeric level commands. Brightness/volume values above 100 are refused instead of clamped or guessed.
- The parser is deterministic, offline and model-free. Unsupported or ambiguous phrases return no action and continue through the existing routing policy; they are not guessed. Existing `DeviceActionExecutor`, action validation, preview/approval and execution flow remain the only execution path.
- Added regression coverage in `LocalActions2Test` for Bengali commands, Bengali digit parsing, unsupported/ambiguous phrases, and deterministic handling. These tests have been committed but **CI verification is pending**.
- This work strengthens Local AI as Hands and does not make the large Qwen chat model a requirement. The optional semantic action model remains only a fallback candidate for short, ambiguous phrasings; the deterministic Android action path is preferred.
- No model was downloaded, no APK was built, no physical-device action/test was run, and no merge, PR, release or deployment occurred.
- Source commits: `24fe16856db2ac42efdd51177745edc7300bbcad`; test commits `ceb6b1ad7a23144ed4199ca81b8de443ffaaeac1` and `b90882154b319f9365a905833163db08d33ac4fd`.
