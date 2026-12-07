# APPROVED-022 | النسخة المعتمدة 22

Copy 22 is the first build with the first-correction warm-up: branch `live-word-tasmee`, commit `4a1b504`, built by
CI, re-signed locally with the published release key, installed on the owner's phone, tested, and approved by him on
7 December 2026. This is the copy that is published.

## Approval

| Field | Value |
|---|---|
| Owner's words | «ممتاز اعتمد ك نسخة رقم 22 وارفع وحدث ووثق» |
| Telegram message | 72191063, 7 December 2026 11:06 Cairo, in reply to the message that asked for the APK result |
| Channel and time | Telegram, 7 December 2026 11:06 |
| Scope of the approval | Record as copy 22, publish the release, update the site and the docs |

## Build identity

| Field | Value |
|---|---|
| Package (applicationId) | `com.tarteelak` |
| Namespace (classes) | `com.example.quranoffline` |
| versionCode | 39 |
| versionName | 1.0.12 |
| Label | `ترتيلك: اقرأ وارتق ورتل` |
| APK as delivered and published | `Tarteelak-1.0.12.apk` |
| Bytes | 5,513,178 |
| SHA-256 | `f3ec630fa234df1bfea8b895a64d338f9e777de59ce2b1da8249c0c7c4a21d34` |
| CI run | 47706013550, success, branch `live-word-tasmee`, commit `4a1b504` |
| CI artifact | 16010329135, `app-main-identity-release.apk`, 5,511,342 bytes, SHA-256 `9403c618781bf9fe0dabb864b1a7a75c5164342c418104cc36adb85f67244e04` |
| Signer certificate SHA-256 | `9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958` |
| Signature schemes | v1 off, v2 on, v3 on, one signer |
| Backup copy | Google Drive folder `1pPFP2ascGIQfE9uERpv-sgBEMtiiWIAY`, file `Tarteelak-1.0.12-warm-correction-test-4a1b504.apk`, id `1d0nY8sg95ZKO2Ukw1p5aDliErbZD7g-y` |

The bytes he tested and approved are the bytes published: the file was re-hashed before publishing and matches the
SHA-256 above.

## What is in it, against copy 21

The first correction of a recitation session used to pay two network fetches that later corrections never paid: the
surah's word timings (2,396–191,081 bytes depending on the surah) and the whole ayah mp3 the word clip is cut from
(36,779–486,712 bytes). Nothing played until both finished, so the first correction of a session stalled.

1. `WordTimingRepository.save` now always writes the timings file, not only for a surah whose audio is downloaded, so
   a surah's timings are read from disk in every later session instead of being fetched again.
2. `QuranViewModel.warmSessionAssets` fetches the surah's timings and the audio file of the starting ayah and the next
   one while the session starts, off the main thread.
3. `QuranViewModel.warmAyahAudio` fetches the ayah's audio file when the recited ayah advances, so a correction on a
   new ayah finds its clip ready.

All three are silent on failure: if a fetch fails, the correction still works and pays the fetch at that moment, as it
did before.

Tests: `WarmFirstCorrectionTest` (4 tests) holds the two halves of the fix, including a saved 286-ayah surah read in
10 ms against a 191 KB network fetch. Full suite on `4a1b504`: 111 classes, 446 tests, 0 failures, 15 skipped.

## Publication

| Field | Value |
|---|---|
| Release tag | `tarteelak-v1.0.12-022` |
| Release name | approved-022 (Tarteelak 1.0.12) |
| Asset | `Tarteelak-1.0.12.apk` |
| Public download | https://github.com/ysrg2003/tarteelak/releases/download/tarteelak-v1.0.12-022/Tarteelak-1.0.12.apk |
| Site | `tarteelak-site` updated to that link |

Copy 20's release (`tarteelak-v1.0.12`) and its asset are untouched: the new copy gets its own tag, so the artifact
published for copy 20 stays exactly as it was.

## Open items, recorded rather than resolved

- versionCode and versionName are unchanged (39, 1.0.12) because the approved build is the tested build and a rebuild
  would not be the same bytes. A phone with copy 20 installed replaces it in place on install; Android will not show a
  version comparison.
- The forms fix from copy 21 still cannot restore forms a device never saved: if the content host refuses the fetch
  and the device holds no saved copy, variant spellings are still refused.
- The first-correction warm-up needs a moment to run after the session starts; a correction made in the first second
  can still wait for the fetch.
- The recitation check does not account for tajweed rules or for madd (elongation): a madd held longer or shorter
  than required is not counted as an error, and the app issues no tajweed judgement. Recorded as a limit of what the
  build checks, not a defect of this copy; stated on the site, in `README.md` and in `AI_CONTEXT.md`.

## Related records

- Keystore: `RECOVERY.md`. The CI secret `RECLONE_KS_B64` holds a different key (`reclone-release.jks`, certificate
  `e4c456fc…`), so every CI artifact is re-signed locally with the release key before it is published.
