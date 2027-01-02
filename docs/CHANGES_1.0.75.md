# 1.0.75 — source changes and this documentation update

Commit `52e6d1a8` (2027-01-02), versionName `1.0.75`, versionCode `115`.

## What the code commit changed

- New on-device engine package `app/src/main/java/.../data/quranlab/`: `ModelManager`, `QuranLabSession`,
  `TakeWindow`, `PhonemeFollower`, `FeedbackEngine`, `AyahUnits`, `CalibrationJson`, `EnginePreference`,
  `FindingPolicy`, `InstantAlertPreference`, `ModelMessages`, `ReferenceAdapter`, `ReferenceFailure`,
  `SessionGuard`, plus the per-flavor `QuranLabKey` (online carries the key, offline is empty).
- `ai.quranlab:tajweedformer:4.1.2` added as a dependency; `QuranViewModel.startRecognitionSession()`
  builds a `QuranLabSession` when the model is `Ready` and the learner selected it, otherwise the system
  engine; `engineInUse()` and `SessionGuard` enforce the fallback and the one-session rule.
- `RecognitionUpdate` gains `Heard` (word positions, `adoptGap`, `opening`, `rewindFrom`, `takeId`),
  `Findings` (calibrated verdicts with `takeId`) and `Mismatch` (text comparison, immediate).
- `RecitationProgressTracker`/`QuranViewModel` wire `acceptHeard`, `acceptRewind`, `applyTextMismatch`,
  `applyFinding(..., alwaysShow = true, takeId)`; `applyProgress` was extracted so the engine path shares
  the page/checkpoint/error-store logic.
- `WordDisplayRules` adds a live (unconfirmed) word colour and an `UNCERTAIN_WORD` drawing mode for an
  opening word clipped at a handover; `pageWordVisible` keeps the line and block consistent.
- `RecognizerForms` keeps the last applied forms in `filesDir/recognizer_forms_applied.json` so an APK
  update cannot lose the spelling forms when the content host is unreachable.
- `VoiceStartRestarter` posts the engine restart so it does not stop the session that delivers the update.
- Settings: engine card with model download/delete, metered consent, and the experimental instant alert;
  CI builds the published id `com.tarteelak` (`RECLONE_APP_ID`, empty suffix, Arabic label).
- Tests: 132 test `.kt` files (131 with `@Test`) / 641 `@Test` cases, including `quranlab` vectors and handover/boundary cases;
  engine vectors vendored under `app/src/test/resources/engine-vectors/` (2 models, 198 cases).

## What this documentation commit changed

- `AI_CONTEXT.md`: current header (1.0.75/HEAD), new §5.3 for the Quran Lab engine and its gating,
  §10 gates + test count, §11 verified/deferred rows, §12 agent protocol additions.
- `README.md`: version and flavor facts, a Quran Lab section (how to enable, fallback, what is and is
  not shown), the "what the recitation check shows today" subsection, and a status row that marks the
  old APK sizes as pre-1.0.75.
- `docs/ARCHITECTURE.md`: snapshot moved to `52e6d1a8`, engine layer/flow/build updated, gaps corrected
  (finding layer gated, default still system speech, offline has no key, no 1.0.75 device build).
- `docs/CODE_REFERENCE.md`: supplement for the 17 missing main files (15 sections; `QuranLabKey` shares one) plus the complete test inventory.
- `docs/OFFLINE_QURANLAB_IMPLEMENTATION.md`: status table updated to the landed code; the guide remains
  the step-by-step reference.
- `CLAUDE.md` (`/init`) and this note added.

## Verification status

- The 1.0.75 docs-only commit was not rebuilt here; no local Android SDK/Gradle/JDK toolchain is available.
  The follow-up fix commit *was* built in CI (run below), including the offline flavor and content assertions.
  The 23,415,576 / 1,300,252,702 byte figures in the older docs are last measurements before 1.0.75 and must
  not be quoted as 1.0.75 or as the fix build.
- Unit tests were not executed here either; the counts above are `@Test` occurrences in the source, not
  a green run.
- The engine vectors are checked by `EngineVectorsTest`/`FusionVectorsTest` when the suite runs; they are
  vendored with published SHA256s.

## Fixes applied in the follow-up commit (code, license, CI)

- Replaced the stale `QuranViewModel` comment ("step 8 ... not done yet") with the actual wiring: `Heard` ->
  `acceptHeard`/`acceptRewind`, `Mismatch` -> `applyTextMismatch`, `Findings` -> `applyFinding`, with the page
  display controlled separately by `FindingGate`.
- Added the Quran Lab SDK license: `NPL-1.3.txt` in the app's bundled licenses and in `third_party_notices/licenses/`,
  plus a `Quran Lab / TajweedFormer` section in `CREDITS.md`, a dependency row in `THIRD_PARTY_FILES.md`, and the
  NOTICE update. The SDK remains a common dependency because `quranlab/` is in `main`; `offline` still has no
  key/model and never starts the engine, but its classpath is now licensed and its APK is checked for the notice.
- Added an `offline-apk` job to `.github/workflows/build.yml`: `:app:testOfflineDebugUnitTest`, offline debug +
  release assembly, and content checks (no audio, `NPL-1.3.txt` and `CREDITS.md` present). The online release
  verification now also asserts `NPL-1.3.txt` is bundled.
- Updated `ARCHITECTURE.md`, `AI_CONTEXT.md`, `README.md` and `CLAUDE.md`: the SDK/licensing and CI gaps are
  recorded as fixed, the dependency is described as common-by-design, and the stale comment is noted as fixed.

Verified in CI: [CI run 53271024263](https://github.com/ysrg2003/tarteelak/actions/runs/53271024263) — all jobs green: online unit + signed release (10,627,711 bytes, SHA-256 `62846597703299114d3fd5f782d26707342a9ff353e3aa5bb07baaf41de989f3`), offline unit + debug/release, and the content checks (offline debug APK 30,976,627 bytes, SHA-256 `81ddecc220d04eda8b59f07f57acc64469ebf03839d37a768d222ae697e80db0`, no audio, `NPL-1.3.txt`/`CREDITS.md` present).

## Note on the common dependency (architecture, not a defect)

`quranlab/` lives in `app/src/main`, so the offline variant compiles it and the SDK stays on its classpath;
`offline` has no key/model and never starts the engine. Removing it would need the package and its tests in an
online source set. That is a larger refactor and is deliberately not part of this fix; the licensing and CI
gaps are closed instead.

## Other notes (left unchanged)

- `docs/CODE_REFERENCE.md` was supplemented rather than regenerated, so the first 76 sections keep their
  hand-written notes; the supplement is generated from declarations.
