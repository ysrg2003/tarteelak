# Architecture

Snapshot of `main` at `f31dfa2`, read on 2026-12-22. Function-level index: [CODE_REFERENCE.md](CODE_REFERENCE.md). Planned on-device engine: [OFFLINE_QURANLAB_SPEC.md](OFFLINE_QURANLAB_SPEC.md) (not implemented).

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

Startup: preview (`loadPreview`) then `loadAssets`, which parses text, metadata, layout and pronunciation concurrently, validates them together, and only then sets `assetsReady`.

## 4. Recitation flow

1. `startListening()` checks assets, picks the start ayah (checkpoint, page or surah), builds a `RecitationProgressTracker`, arms the basmala tracker if eligible, hides the text.
2. `startRecognitionOrSilent()`: with no internet the session runs silently (nothing recognised); otherwise `startRecognitionSession()`.
3. `OnlineSpeechSession` (`ar-SA`, partial results, 5 alternatives) restarts itself after pauses and accumulates text. Partials reach the ViewModel at most about every 120 ms.
4. `handleRecognitionUpdateInner` splits off the opening basmala, then calls `tracker.update`.
5. The tracker judges only final or completed segments. Outcomes: match, rollback to an earlier word, forgiven dropped conjunction, skipped word, clear jump, wrong word. An open error is a barrier: later words stay `UNCERTAIN`.
6. A correction pauses recognition (`pauseRecognitionForCorrection`), plays the word and/or ayah (`playCorrection`), then `finishCorrectionPlayback` calls `tracker.resumeFrom` and restarts recognition.
7. State updates colour words in `WordReferenceLineView`; errors and checkpoint are saved locally.

`CorrectionSettings` controls automatic correction (by error type), previous-ayah detection, basmala listening, whole-ayah threshold (0-6), repeat counts, pause, clip padding and resume position.

## 5. Build, delivery, invariants

- Kotlin 2.0.21, AGP 8.6.1, JDK 17 target, `minSdk 26`, `compileSdk/targetSdk 35`, R8 and resource shrinking in release.
- Flavors `online` and `offline`. Only `online` is published; `offline` holds two audio manifests and no audio. CI builds the published app as `com.tarteelak` (`.github/workflows/build.yml`), signed from repository secrets.
- Build-time variables: `RECLONE_APP_ID`, `RECLONE_ID_SUFFIX`, `RECLONE_APP_LABEL(_HEX)`, `RECLONE_KS`, `RECLONE_KS_PASS`, `RECLONE_CONTENT_URL`, `RECLONE_CONTENT_KEY`.
- Permissions: internet, network state, microphone, notifications, boot completed, exact alarms.
- Invariants: displayed Quran text is never changed to fit recognition; raw recognizer output is not replaced by canonical text before judgement; no tajweed or madd judgement today.

## 6. Known gaps found while documenting

- `native/` builds a Whisper JNI library, but `main` has no `WhisperNative.kt` or `WhisperModelStore.kt`. `native/README.md` describes an engine the app does not contain.
- `RecitationCard` (typing mode) is not reachable from any mounted screen.
- `RecitationEngine` has one value and `setEngine` ignores its argument.
- `AI_CONTEXT.md` still describes an `offline` flavor with 6236 bundled audio files.
