# Architecture

Snapshot of `main` at `52e6d1a8` (Tarteelak 1.0.75 / versionCode 115), read on 2027-01-02. Function-level index: [CODE_REFERENCE.md](CODE_REFERENCE.md) (supplement covers every file). On-device engine: implemented in `data/quranlab/` and selectable, but its finding layer is gated off (`FindingGate.FINDINGS_TO_PAGE = false`) and the default engine remains system speech. Spec: [OFFLINE_QURANLAB_SPEC.md](OFFLINE_QURANLAB_SPEC.md).

## 1. System map

```mermaid
flowchart TB
  subgraph UI
    MA[MainActivity] --> IR[ImmersiveReader]
    MA --> ST[Settings, Khatma, Tafsir, Search, First open]
    IR --> WL[WordReferenceLineView]
  end
  UI <--> VM[QuranViewModel / QuranUiState]
  VM --> ENG[SpeechEngineFactory -> OnlineSpeechSession]
  ENG -->|RecognitionUpdate| VM
  VM --> TR[RecitationProgressTracker]
  VM --> BT[OpeningBasmalaProgressTracker]
  VM --> ENG2[QuranLabSession / ModelManager / EnginePreference]
  ENG2 --> TAKE[TakeWindow + PhonemeFollower]
  TAKE --> FB[FeedbackEngine + CalibrationJson]
  FB --> FIND[Findings (gated off)]
  TR --> MT[RecitationMatcher, Muqattaat, PronunciationReference]
  VM --> AU[ReferenceAudioPlayer + TimingWordMapper]
  VM --> REPO[QuranRepository, Metadata, Layouts, ParsedCache]
  VM --> LS[(Local stores)]
  AU --> QF[(Quran Foundation hosts)]
  REPO --> CDN[(quran-content.pages.dev)]
  CI[backend/qf-sync] --> CDN
  ENG --> ASR[(Android speech provider)]
```

## 2. Layers

| Layer | Files | Role |
|---|---|---|
| UI (Compose) | `MainActivity`, `ImmersiveReader`, `ReaderUi`, `WordReferenceLineView`, `*Settings`, `KhatmaScreen`, `SearchNav`, `FirstOpenSetup` | Render `QuranUiState`, forward actions |
| Orchestration | `data/QuranViewModel` | The single state owner: assets, recitation, correction, reader audio, khatma, backup |
| Recognition | `SpeechEngine`, `SpeechEngineFactory`, `OnlineSpeechSession`, `RecognitionUpdate`, `MicStart` | Arabic text from Android SpeechRecognizer |
| Judgement | `RecitationProgressTracker`, `RecitationMatcher`, `Muqattaat`, `RecognizerForms`, `RecognizerSpacedForms`, `PronunciationReference`, `OpeningBasmala*` | Positional word matching and the correction barrier |
| On-device engine | `quranlab/ModelManager`, `QuranLabSession`, `TakeWindow`, `PhonemeFollower`, `FeedbackEngine`, `FindingPolicy`, `EnginePreference`, `SessionGuard` | Optional acoustic judge: word positions, madd/gemination/qalqalah data, gated findings |
| Audio | `ReferenceAudioPlayer`, `TimingWordMapper`, `WordTimingRepository`, `QuranComAudio`, `WordPack`, `AudioDownload*`, `RemoteAssetManager` | Reciter playback and correction clips |
| Content | `QuranRepository`, `QuranMetadata`, `WordReferenceLayout`, `QuranComLayout`, `ContentBackend`, `Tafsir*`, `ParsedCache` | Text, layout, tafsir |
| Persistence | `Local*Store`, `SaveMarks`, `Khatma*`, `LocalBackup`, `LogExport`, `ReportPdf` | On-device data and export |

## 3. Data

| Asset / source | Content | Consumer |
|---|---|---|
| `assets/quran/word_reference_ayahs.json` | 6236 ayat, 77430 words; `text` for display, `matchText` for comparison | `QuranRepository` |
| `word_reference_layout.json` | 604 pages of lines | `WordReferenceLayout` |
| `word_reference_preview*.json` | Pages 1-5 for a fast first frame | `QuranViewModel.loadPreview` |
| `pronunciation_reference.json` | Expected spoken forms | `PronunciationReference` |
| `quran-meta-data.xml` | Surah, juz, page structure (Tanzil, CC BY 3.0) | `QuranMetadataRepository` |
| quran.com API | Line layout, audio metadata | `QuranComLayout`, `QuranComAudio`, `WordTimingRepository` |
| Content host | Tafsir, layout, recognizer spelling forms | `ContentBackend` |
| Engine vectors | `app/src/test/resources/engine-vectors/*.json` (2 models, 198 cases, 29 live each) | `EngineVectorsTest`, `FusionVectorsTest` |

Startup: preview (`loadPreview`) then `loadAssets`, which parses text, metadata, layout and pronunciation concurrently, validates them together, and only then sets `assetsReady`.

## 4. Recitation flow

1. `startListening()` checks assets, picks the start ayah (checkpoint, page or surah), builds a `RecitationProgressTracker`, arms the basmala tracker if eligible, hides the text.
2. `startRecognitionOrSilent()`: with no internet the session runs silently (nothing recognised); otherwise `startRecognitionSession()`.
3. `OnlineSpeechSession` (`ar-SA`, partial results, 5 alternatives) restarts itself after pauses and accumulates text. Partials reach the ViewModel at most about every 120 ms.
4. `handleRecognitionUpdateInner` splits off the opening basmala, then calls `tracker.update` (system path) or applies `Heard`/`Mismatch`/`Findings` (Quran Lab path). The engine in use is chosen per session by `engineInUse`: on-device only when the model is `Ready` and the learner selected it, otherwise system speech; `SessionGuard` enforces one open engine session.
5. The tracker judges only final or completed segments. Outcomes: match, rollback to an earlier word, forgiven dropped conjunction, skipped word, clear jump, wrong word. An open error is a barrier: later words stay `UNCERTAIN`.
6. A correction pauses recognition (`pauseRecognitionForCorrection`), plays the word and/or ayah (`playCorrection`), then `finishCorrectionPlayback` calls `tracker.resumeFrom` and restarts recognition.
7. State updates colour words in `WordReferenceLineView`; errors and checkpoint are saved locally. Quran Lab findings are computed and carried in the update, but `FindingGate.FINDINGS_TO_PAGE` is false, so nothing is painted, corrected or announced from them yet.

`CorrectionSettings` controls automatic correction (by error type), previous-ayah detection, basmala listening, whole-ayah threshold (0-6), repeat counts, pause, clip padding and resume position.

## 5. Build, delivery, invariants

- Kotlin 2.0.21, AGP 8.6.1, JDK 17 target, `minSdk 26`, `compileSdk/targetSdk 35`, R8 and resource shrinking in release. Version `1.0.75` (versionCode 115).
- Flavors `online` and `offline`. Only `online` is published; `offline` holds two audio manifests and no audio and carries no Quran Lab key. CI builds the published app as `com.tarteelak` (`.github/workflows/build.yml`), signed from repository secrets.
- `ai.quranlab:tajweedformer:4.1.2` is a runtime dependency of the app, declared common to both flavors because `quranlab/` lives in `main`; only `online` carries a key and can load the model. `offline` therefore contains the SDK but cannot use it. The NPL-1.3 license and notice are bundled, and CI builds/tests `offline` (see below).
- Build-time variables: `RECLONE_APP_ID`, `RECLONE_ID_SUFFIX`, `RECLONE_APP_LABEL(_HEX)`, `RECLONE_KS`, `RECLONE_KS_PASS`, `RECLONE_CONTENT_URL`, `RECLONE_CONTENT_KEY`.
- Permissions: internet, network state, microphone, notifications, boot completed, exact alarms.
- Invariants: displayed Quran text is never changed to fit recognition; raw recognizer output is not replaced by canonical text before judgement; no tajweed or madd judgement today.

## 6. Known gaps found while documenting

- `native/` builds a Whisper JNI library, but `main` has no `WhisperNative.kt` or `WhisperModelStore.kt`. `native/README.md` describes an engine the app does not contain.
- `RecitationCard` (typing mode) is not reachable from any mounted screen.
- `RecitationEngine` has one value and `setEngine` ignores its argument.
- The Quran Lab finding layer is implemented but `FindingGate.FINDINGS_TO_PAGE` is false: no display, correction or notice from findings. The default engine is system speech; the spec's "on device by default" was not flipped.
- `offline` has no Quran Lab key (`QuranLabKey.value == ""`), so it always uses system speech.
- `QuranViewModel` ~1326-1328 had the same stale comment; it has been replaced with the actual wiring. The `FindingGate` display decision remains a deliberate product gate, not a wiring gap.
- 1.0.75 itself was not rebuilt in the docs-only commit; the follow-up fix commit is built by CI (`offline-apk` + online release). CI run 53271024263: [CI run 53271024263](https://github.com/ysrg2003/tarteelak/actions/runs/53271024263) — all jobs green: online unit + signed release (10,627,711 bytes, SHA-256 `62846597703299114d3fd5f782d26707342a9ff353e3aa5bb07baaf41de989f3`), offline unit + debug/release, and the content checks (offline debug APK 30,976,627 bytes, SHA-256 `81ddecc220d04eda8b59f07f57acc64469ebf03839d37a768d222ae697e80db0`, no audio, `NPL-1.3.txt`/`CREDITS.md` present). No hardware/device run is implied.
- Fixed after review: the SDK is still a common dependency (needed because `quranlab/` is in `main`), but the NPL-1.3 text and credits are now bundled, and CI has an `offline-apk` job that runs `:app:testOfflineDebugUnitTest`, assembles the offline debug/release APKs, and asserts there is no audio and that `NPL-1.3.txt`/`CREDITS.md` are present. Excluding the SDK from `offline` would require moving `quranlab/` to an online source set and moving its tests; that is a separate architecture change, not a licensing fix.
