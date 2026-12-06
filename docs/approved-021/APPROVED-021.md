# APPROVED-021 | النسخة المعتمدة 21

Copy 21 is the live per-word tasmee build: branch `live-word-tasmee`, commit `8e83799`, built by CI, re-signed
locally with the published release key, installed on the owner's phone, and approved by him on 6 December 2026.
It is **not published**: the published app is still copy 20 (1.0.12), and the code of copy 21 is not merged to
`main`.

## Approval

| Field | Value |
|---|---|
| Owner's words | «ممتاز احسنت اعتمده كنسخة معتمدة رقم 21» |
| Telegram message | 70305472, 6 December 2026 23:38 |

## Build identity

| Field | Value |
|---|---|
| Package (applicationId) | `com.tarteelak` |
| Namespace (classes) | `com.example.quranoffline` (unchanged since 1.0.11) |
| versionCode | 39 |
| versionName | 1.0.12 |
| Label | `ترتيلك: اقرأ وارتق ورتل` |
| APK as delivered | `Tarteelak-1.0.12-live-word-v2.apk` |
| Bytes | 5,513,178 |
| SHA-256 | `394134bf7582a727569f7fbf1ea16133a74ccb332a74dd39239b4ffcb4ab6074` |
| classes.dex SHA-256 | `3ed346f0d122aebbd8bf860b3c86a5f75cb183d1ce8352ecd3e831b365b83265` |
| CI run | 47669105900, success, branch `live-word-tasmee`, commit `8e83799` |
| CI artifact | 15996056797, `app-main-identity-release.apk`, 5,510,474 bytes, SHA-256 `6e0ade0271c1c96d45eb22bfea059f7c4504fed9e8b190464492809f763dfe28` |
| Signer certificate SHA-256 | `9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958` |
| Signature schemes | v1 off, v2 on, v3 on, one signer |
| Backup copy | Google Drive folder `1pPFP2ascGIQfE9uERpv-sgBEMtiiWIAY`, file `Tarteelak-1.0.12-live-word-v2-approved-021.apk`, id `1Sw5zrr2S2aRpSJJykdBO76jK6eR2iiDU`, 5,513,178 bytes, SHA-256 re-checked against the delivered file after upload |

Same package, same versionCode and same certificate as copy 20, so it installs in place over the published 1.0.12
and the owner can reinstall 1.0.12 afterwards.

## What is in it, against copy 20

1. Live per-word tasmee: each word is marked as the owner pronounces it, from the recognizer's partial results,
   instead of only when a segment finalises. The marking is a read-only preview; the final pass still decides, and
   a word the verse does not have at that place is never accepted live.
2. The comparison forms now survive an APK update. `ParsedCache.signature()` includes the package's
   `lastUpdateTime`, so every update discards the parsed Quran cache that carries the merged `recognizedForms`; the
   rebuild used to have nothing to merge when the fetched copies were unavailable, which made variant spellings
   such as «الرحمن» for «الرحمان» start being refused. The merged forms are now saved to
   `filesDir/recognizer_forms_applied.json`, outside the fetched copies and the parsed cache, and reused on rebuild.
3. One cost removed from the live preview: an unchanged partial no longer rebuilds the 77,430-word evaluation list.

Tests on `8e83799`: 110 classes, 442 tests, 0 failures, 15 skipped (the corpus tests that need external TSV files).

## Open items, recorded rather than resolved

- The forms fix protects future updates. It cannot restore forms a device never saved. If the content host refuses
  the fetch and the device has no saved copy, variant spellings are still refused.
- The owner approved copy 21 without separately reporting whether variant spellings are now accepted on his device.
  The live marking itself he confirmed working in the previous test build («المبدأ نجح»).
- The published app is copy 20. Publishing copy 21 would need a release decision that has not been taken, and the
  code is on `live-word-tasmee`, not on `main`.

## Related records

- Keystore: `RECOVERY.md` (corrected 6 December 2026 to name `tarteelak.jks` as the release keystore).
- The CI secret `RECLONE_KS_B64` holds a different key (`reclone-release.jks`, certificate `e4c456fc…`), so a CI
  artifact must be re-signed with the release key before it can install over the published app.
