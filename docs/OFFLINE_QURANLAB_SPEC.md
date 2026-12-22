# Spec: Quran Lab on-device recognition as the default engine

Status: **proposal**. Step-by-step code: [OFFLINE_QURANLAB_IMPLEMENTATION.md](OFFLINE_QURANLAB_IMPLEMENTATION.md). Researched 2026-12-22 from quranlab.ai, sdk.quranlab.ai/docs and the public sources of `tajweedformer-android` (commit `a1e433b`), `tajweedformer-web`, `tajweedformer-c` and `quran-g2p`. Re-check versions and terms before building.

## 0. Decide these first

These come with the SDK. The app cannot switch them off.

| # | Fact | Effect on tarteelak |
|---|---|---|
| D1 | The SDK asks every learner to share recitation recordings (at most 3 times per install, never in the first 24 h or before the third take). Nothing is sent without "Share". | Contradicts "the app does not record or store your voice". Privacy text must change. There is no audience option, so children see it too. |
| D2 | Anonymous usage statistics and failure reports are always sent. | Privacy text and store data form must say so. |
| D3 | The model (about 55.5 MB, 68.4 MB on disk) is downloaded from Quran Lab, encrypted. It cannot be bundled, mirrored or converted. | "Offline" means offline **after the first successful download**. |
| D4 | NPL-1.3 is revocable and changeable; a refused key or app removes the model from devices. | Android SpeechRecognizer must stay as a working fallback. |
| D5 | NPL-1.3: no charge for any feature the model powers, no presenting output as a religious ruling, no training on the model or its outputs, no bulk collection of outputs. | The app is free, which fits. The code stays MIT; the SDK and model are NPL-1.3 and need their own notice. |
| D6 | The SDK only hears. It scores nothing. | The judge is our code (sections 6-7). This is most of the work. |

If D1 or D2 is unacceptable, stop here and see section 14.

## 1. What Quran Lab provides

| Item | Detail |
|---|---|
| Model | TajweedFormer V4, about 65M parameters, streaming, no language model |
| Android SDK | `ai.quranlab:tajweedformer:4.1.2` (Maven Central); optional `ai.quranlab:tajweedformer-compose` (same version) for sharing screens |
| Other SDKs | Apple (SwiftPM), web (`@quran-lab/tajweedformer`), Windows/Linux C, Flutter. Not needed here |
| Devices | Android 8.0+, `arm64-v8a`, `armeabi-v7a`; `x86_64` only with a development key |
| Engine | CPU inside the closed `libqlcore.so`. No NPU program served at 4.0 launch. LiteRT is not an AAR dependency (the README says otherwise; the build file and AGENTS.md agree it is not) |
| Transitive deps | coroutines 1.7.3, WorkManager 2.9.1, Play Integrity 1.4.0 |
| Vocabulary | 38 tokens: 0 blank, 1 word bar, 2-29 consonants, 30 ikhfa nasal, 31-33 a i u, 34-36 aa ii uu, 37 foreign |
| Riwaya | Hafs 'an 'Asim only |
| Published figure | 1.23 % phoneme error on correct recitation, 16 test reciters. Phone audio and children's voices are the weakest case |

Other Quran Lab models (SAWT restoration, RecFlow TTS, MFA alignment) are not used.

## 2. Prerequisites (owner actions)

1. Sign in at sdk.quranlab.ai with Hugging Face, accept the licence, describe the app.
2. Create an **apps** key (production) for `com.tarteelak`, and a development key. A key is bound to the applicationId.
3. Register the SHA-256 of the release signing certificate (the `RECLONE_KS` keystore) on the production key; add the Play App Signing certificate if published there. New apps are strict: production installs need attestation to receive the model.
4. Add CI secret `QURANLAB_KEY`. Keep the key out of git. It is still readable inside any APK; the applicationId and attestation binding is the protection.
5. Test on real low-end phones before anything else (phase 0).

## 3. SDK behaviour reference

### 3.1 Four calls

`TajweedClient(context, key)` (one per process) → `client.model()` → `model.listen()` or `model.session()` → `session.chunks` / `session.finish()`.

### 3.2 API used

| Object | Members |
|---|---|
| `TajweedClient` | `model(version?)`, `prefetch(onProgress)`, `storage`, `removeModels()`, `diagnose()`, `sharing`, `analytics` |
| `TajweedModel` | `version`, `build`, `contexts`, `chunkMs()`, `tokens`, `calibration?`, `reference?`, `sampleClips`, `session()`, `listen()` |
| `TajweedSession` | `push(samples)`, `chunks`, `events`, `finish()`, `cancel()`, `reportRecited()` |
| `TajweedChunk` | `index`, `startMs`, `endMs`, `speech`, `heads`, `decoded` (`tokens`, `settled`, `isFinal`, `words`, `frames`) |
| `Microphone` | `sampleRate`, `samples(): Flow<FloatArray>` |

### 3.3 Session options

| Option | Values | Our value |
|---|---|---|
| `context` | `c8_l64` 160 ms, `c16_l64` 320 ms, `c24_l72` / `c24_l256` 480 ms; null = portal setting | `c16_l64`, fixed so thresholds match the take |
| `sampleRate` | 8000-48000, default 16000 | `Microphone.sampleRate` |
| `heads` | null = six defaults, or names, or `all` | `log_probs`, `inter1_log_probs`, `timing_log_probs`, `attr_qalqalah`, `gem` |
| `backend` | `AUTO`, `CPU` | `AUTO` (tests: `CPU`) |
| `topK` | 0-38 | 0 |
| `endOnSilenceMs` | null, or 500-60000 | null: we segment takes ourselves |
| `pace` | `REAL_TIME`, `FAST` | tests only |

### 3.4 Events and limits

`SpeechStarted`, `SpeechEnded(silenceMs)`, `Interrupted`, `Resumed`, `BackendChanged`, `Ended(SILENCE | BACKGROUND | INTERRUPTED | SOURCE_END | LIMIT | ERROR)`. One open session per model; 20 minutes per take; slow collectors lose old chunks (each chunk still carries the whole decoded take).

### 3.5 Model lifecycle

First `model()`/`prefetch()` downloads on **any network, including mobile data**, resumes after breaks and continues via WorkManager. Files live in `noBackupFilesDir/quranlab`. Updates arrive in the background and apply at a later open. The first run needs a connection; afterwards a lease lets it open offline. `needs_connection` carries `needs = model` or `lease`.

### 3.6 Platform endpoints (called by the SDK; the app never calls them)

Hosts `api.quranlab.ai` and `cdn.quranlab.ai` (plus backup servers).

| Route | Purpose |
|---|---|
| `GET /v1/health`, `GET /v1/config`, `POST /v1/register` | Reachability, signed settings, app registration |
| `GET /v1/attest/challenge`, `POST /v1/attest`, `POST /v1/model-key` | Attestation and model lease |
| `POST /v1/events`, `POST /v1/issues` | Statistics, failure reports |
| `/v1/uploads`, `/v1/contributions/*` | Sharing and deletion, only with consent |
| `cdn.quranlab.ai/models/Quran-Lab/tajweedformer-v4/...` | Encrypted model files |

## 4. Modes and settings

`enum class RecitationEngine { QURANLAB_ON_DEVICE, SYSTEM_SPEECH }`, default `QURANLAB_ON_DEVICE` for new and upgrading users, persisted with `CorrectionSettings` (new key; absent means default).

The **preference** and the **engine in use** are separate:

| Model state | Engine used for this session | Message |
|---|---|---|
| Ready | Quran Lab | none |
| Not downloaded, unmetered network | System speech while downloading | progress |
| Not downloaded, metered | System speech | ask: "download 56 MB now?" |
| Not downloaded, no network | Silent tasmee (today's behaviour) | connect once to download |
| Unsupported device, refused key, repeated failure | System speech | reason, once |

Do not call `model()` or `prefetch()` before the learner consents on a metered network: the SDK will not wait for Wi-Fi.

Settings screen "محرّك التسميع":

| Setting | Default | Notes |
|---|---|---|
| Engine | On device | two radio options |
| Model status | | size, version, download, delete (`removeModels`) |
| Check strictness | `strict` | `balanced`, `sensitive`, `very_sensitive` as explicit choices |
| Vowel and consonant feedback | on where `validated` | |
| Madd feedback | on where `validated` | |
| Experimental checks (qalqalah, others) | off | labelled "not validated" |
| Show rule source | on | name, book, page, link |
| Share my recitations, what is shared, delete, recovery code | off | SDK components; all four must be reachable |
| Diagnostics | | `diagnose().toJson()` |

Never offer ghunna or tafkheem flags. A check with status `off` (gemination in the current card) never shows. Typing mode is unaffected.

## 5. Architecture

```mermaid
flowchart LR
  MIC[Microphone.samples] --> BUF[Ring buffer]
  BUF --> S[TajweedSession.push]
  S -->|chunks: settled tokens| F[PhonemeFollower]
  F -->|heard / position| VM[QuranViewModel]
  S -->|finish: heads| E[FeedbackEngine]
  REF[model.reference] --> F
  REF --> E
  CAL[model.calibration] --> E
  E -->|findings| VM
```

New package `data/quranlab/`:

| File | Responsibility |
|---|---|
| `QuranLabClientHolder` | The one `TajweedClient`; lazy, process-wide |
| `ModelManager` | `StateFlow<ModelState>`: Absent, AwaitingConsent, Downloading(p), Ready, Unavailable(code) |
| `QuranLabSession : SpeechEngine` | Owns mic, buffer, take segmentation, lifecycle |
| `ExpectedUnits` | Reference units per ayah mapped to app word indices |
| `PhonemeFollower` | Live position |
| `FeedbackEngine` | The calibrated check, pure Kotlin, no Android or SDK types |
| `ReferenceAdapter` | `reference.words()` to `AyahUnits` |

Changes to existing code:

| Where | Change |
|---|---|
| `SpeechEngineFactory.create` | Takes the engine and model state |
| `RecognitionUpdate` | Add `Heard(wordPositions, isFinal)` and `Findings(ayahIndex, list)`. Do **not** turn phonemes into fake Arabic text |
| `RecitationProgressTracker` | Add `acceptHeard(ayahIndex, wordIndex)` and `applyFindings(...)`, reusing barrier, checkpoint and error store |
| `QuranViewModel.startRecognitionOrSilent` | Choose the engine **before** the internet check; on-device needs no network |
| `QuranViewModel.finishCorrectionPlayback` | Calls `startRecognitionSession` directly; route through the same engine choice |
| `QuranUiState.engine`, `setEngine` | Make them real |
| Hard-coded "عبر الإنترنت" notices in `QuranViewModel` and `MainActivity` | Depend on the engine in use |

## 6. Live following

Verified on 2026-12-22 by `scripts/check_quranlab_word_alignment.py` (public `quran-g2p`, KFGQPC text): Quran Lab's words match the app's word counts in 6209 of 6236 ayat. The other 27 are the opening letters, spelled as one word per letter (2:1 is 3 words there, 1 here), all at the start of the ayah (42:2 included). Map the leading `theirs - mine + 1` words to app word 0. Total units 471,080; longest ayah 802. `model.reference` itself still needs the same check on a device.

`ExpectedUnits`: `reference.units(s, a)`, split on the word bar (id 1). Never rely on the model emitting word bars (the docs say it gives none in evaluation), and do not use `decoded.words` as app words.

`PhonemeFollower`:

1. Input: `decoded.tokens`; only the first `settled` are final.
2. Align them incrementally (semi-global edit distance) against the units of the current ayah plus the start of the next.
3. A word is **heard** when its aligned matches reach a threshold (start at 0.7, tune on recordings) and the alignment has moved past it or the take is final. Reveal it.
4. Allow going back to an earlier word of the ayah (today's rollback rule).
5. Short words (1-3 units) need a matching neighbour.
6. Never mark a word **wrong** from decoded text. The vendor states greedy text alone is not evidence.
7. Skip or jump: two or more later words matched strongly while a word has nothing. Confirm by comparing CTC likelihood with and without the word after the take. This check is ours and uncalibrated: measure its false rate before it may trigger the barrier.
8. Basmala: use the units of 1:1 and keep `OpeningBasmalaProgressTracker` separate.

## 7. Judgement after each ayah

**Behaviour change:** today a wrong word triggers correction when Android finalises a segment. With this engine, pronunciation findings arrive when the take ends.

### 7.1 Takes

One take per ayah when the reciter pauses. The app owns the microphone, so on a boundary it calls `finish()`, opens a new session and pushes the buffered audio since the boundary. Trigger on `SpeechEnded` (set about 700-1500 ms, respecting long madd, which counts as speech).

Ayat joined without a pause: keep one take, concatenate their units, and show no finding in the last word of the first ayah or the first word of the next. This concatenation is our extension; the vendor describes per-ayah use only.

A stop inside an ayah changes the expected ending. First version: judge only complete ayat. Later: generate stop variants with `quran-g2p` (`WaqfSpec` stops) at build time.

### 7.2 Calibrated check

Implement exactly as in `sdk.quranlab.ai/docs/engine`. Summary:

1. P = ayah units without word bars.
2. A = `log_probs`; B = `inter1_log_probs` with the word bar folded into blank.
3. Full-sequence CTC forward likelihood of P on both, in double precision. Use forward/backward caching for alternatives.
4. A site starts at each consonant (2-29), window = consonant plus following vowel.
5. Alternatives per position: substitutions (same group), deletion, vowel insertion.
6. Classes: `vowel_sub`, `vowel_del`, `vowel_ins`, `short_to_long`, `long_to_short`, `cons_sub`, `cons_del`.
7. `fused = a*llr_A + (1-a)*llr_B`, NaN → -30, clip to [-30, 30].
8. Flag when strictly above `sites.<class>.thresholds.<set>`; one class per site, the largest.
9. Viterbi spans on `timing_log_probs`.
10. Madd: long-vowel span / median short-vowel span against the cuts; no reading below `min_short_vowels`.
11. Qalqalah: mean of `attr_qalqalah` classes 1+2 over 12 frames from span end + 2.
12. Gemination: mean of `gem` class 1 over the span.
13. Per-word readout only if the calibration has a `word` block.

Read every threshold from `model.calibration`; hard-code none. No calibration → no flags. Run on `Dispatchers.Default`. The vendor measured under 1 s for 75 units and about 20 s for 672 on a desktop thread, so long ayat must report asynchronously and never block the next take.

### 7.3 Tajweed data

SDK 4.1.0+ supplies it: `reference.words(surah, ayah)` returns each word's `units`, `flags` (geminate, qalqalah) and `madd` entries (`unit` = index in the ayah's units with word bars counted, `maddClass`, `accepted`). No dataset join or build script is needed. Prove with the engine vectors that `accepted` equals the counts the calibrated check expects.

### 7.4 Wording and actions

Say what was heard against what the ayah has, never "you erred". Show: "الملاحظة الآلية قد تخطئ، ولا تغني عن معلّم مجاز." Auto-correction (existing clips) fires only for `validated` findings under `CorrectionSettings`; madd and experimental findings are shown, not auto-played. A finding marks a word; it is stored in `LocalRecitationErrorStore` as the learner's own progress. Never export tokens, heads or probabilities through `LogExport`, backup or reports.

After each take call `session.reportRecited(surah, from, to)` without an outcome.

## 8. Errors

| Code | App action |
|---|---|
| `needs_connection` | `needs=model`: ask to connect and download. `needs=lease`: connect once. Use fallback |
| `download_failed` | Retry later with backoff; partial file is kept |
| `storage_full`, `storage_failed` | Show space needed; fallback |
| `microphone_denied` | Existing permission flow |
| `session_open` | Bug: cancel and reopen |
| `runtime_unsupported` | Disable option on this device |
| `invalid_key`, `server_rejected` | Fallback; log reason (`app_not_allowed`, `lease_attestation_required`, ...) |
| `sdk_too_old` | Prompt app update; fallback |
| `model_unavailable`, `model_incompatible`, `reference_missing` | Fallback; `reference.fetch()` for the last |
| `network_not_permitted` | Build defect |

All arrive as `TajweedError(code, message, fix, errorCause)`. A failure never leaves the page hidden (keep `MicStart.afterFailure`).

## 9. Lifecycle

Stop the take on background, audio-focus loss and during correction playback (never record our own reciter). `onCleared` cancels the session. Close the client only at process end. On low memory release the model after the session.

## 10. Build changes

```kotlin
// app/build.gradle.kts
defaultConfig { buildConfigField("String", "QURANLAB_KEY", "\"${System.getenv("QURANLAB_KEY") ?: ""}\"") }
buildTypes { release { ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") } } }
dependencies {
    implementation("ai.quranlab:tajweedformer:4.1.2")
    implementation("ai.quranlab:tajweedformer-compose:4.1.2")
}
```

- Empty key: the option is hidden and the app behaves as today.
- The AAR ships R8 consumer rules; still test a minified release build.
- The merged manifest gains wake-lock and foreground-service permissions through WorkManager. Record them.
- Measure APK growth against today's published size.
- Add `QURANLAB_KEY` to the workflows that build release APKs.

## 11. Documents to change on release

`PRIVACY.md` (on-device recognition; recordings sent only if the learner chooses "Share"; statistics and error reports always sent; model download hosts), `NOTICE.md`, `CREDITS.md` (NPL-1.3 SDK and model, dataset), `README.md`, `AI_CONTEXT.md`, the website licences page, store data-safety form. Replace the README sentence that no tajweed or madd is checked only when madd or qalqalah feedback actually ships, and say exactly which checks run.

## 12. Testing and acceptance

| Test | Pass condition |
|---|---|
| Engine vectors (`sdk.quranlab.ai/engine-vectors/index.json`), JVM | LLR within 0.001, probabilities 0.0001, ratios 0.001, spans and flags exact |
| Live check on device, CPU, sample clips | Same tolerances |
| Word mapping, all 6236 ayat from `model.reference` | 100 % mapped |
| False flags on correct recitation, phone recordings included | At or under about 0.5 % of places checked at `strict` |
| Follower on recorded recitations (fast, slow, repeats, muqattaat, long ayat) | No word revealed that was not recited; lag under 1 s |
| Airplane mode after download | Full session works |
| First run offline; metered network; refused key; download cut | Table in section 4 holds; page never stuck hidden |
| Existing 407 unit tests | Still pass |

## 13. Phases

| Phase | Deliverable | Gate |
|---|---|---|
| 0 Spike | Key, sample app under a dev key, timings on 3 phones, attestation on a sideloaded release APK | Owner accepts D1-D6 |
| 1 | Model manager, settings, privacy text, engine hidden behind a flag | Download and fallback tests |
| 2 | Session and follower: hide-and-reveal works offline | Follower tests |
| 3 | Feedback engine, findings UI | Vectors and false-flag rate |
| 4 | **Make it the default** | All of section 12 |

Do not flip the default before phase 4: an uncalibrated judge telling people they misread the Quran is worse than none.

## 14. If the sharing ask or telemetry is unacceptable

Quran Lab's older open-weight Zipformer Quran 3.1 is not a "Protected Model" under NPL-1.3, so it may be run without their SDK (streaming phoneme output, on device). The licence still applies (free only, no training, output limits), there is no calibration for it, its error rate is higher (4.13 % on a different benchmark, not directly comparable), and the SDK no longer serves V3. Treat this as a separate investigation.

## 15. Sources

- https://quranlab.ai/ and https://quranlab.ai/developers
- https://sdk.quranlab.ai/docs (start, feedback, engine, keys, reference)
- https://github.com/Quran-Lab/tajweedformer-android (README, AGENTS.md, docs/, LICENSE)
- https://github.com/Quran-Lab/quran-g2p
