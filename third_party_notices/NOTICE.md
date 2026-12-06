# Third-party notices

This folder is the repository's licensing record. The authoritative, build-accurate statement is
`app/src/main/assets/third_party_licenses/CREDITS.md`, which ships inside the APK and is shown in the app's
"الحقوق وإشعارات المصادر" screen, plus the public page https://tarteelak-site.vercel.app/licences.html .
This file was rewritten on 6 December 2026 to match the published build (1.0.12); earlier versions described a
QUL-derived timing file and a bundled-audio `offline` flavour that the repository no longer contains.

## App code

MIT, Copyright (c) 2026 Yousef Ghaben. See `LICENSE`. The MIT licence covers the code only: not the Quran text,
not the KFGQPC font, not the recordings, and not the timing data.

## Quran text and KFGQPC font

- Quran text: KFGQPC Madinah Mushaf data, bundled in the app and displayed unmodified.
- Font: "KFGQPC HAFS Uthmanic Script" version 2.0, copyright 2010 King Fahd Glorious Quran Printing Complex,
  AlMadinah AlMunawarrah. Embedded unmodified, only as part of the app.
- The licence text carried inside the font file allows free use, copying and distribution, and forbids selling,
  modifying, translating, reverse engineering or reproducing the font; KFGQPC keeps full title and ownership.
- Status, stated plainly: no separate written permission has been obtained from KFGQPC. The app is free, is not
  sold, and carries no ads; that plus the licence text inside the font file is what the redistribution rests on.
  If KFGQPC asks for a change or a removal, it is carried out.

## Quran Foundation data

Quran data comes from Quran Foundation (https://quran.foundation, API https://api.quran.com) under the Quran
Foundation Developer Terms (https://api-docs.quran.foundation/legal/developer-terms/). The Quran text is shown
unmodified. Ayah audio, word audio, word timings, tafsir and page layout are requested at run time from Quran
Foundation hosts; the app neither hosts nor redistributes audio. Husary (Murattal and Muallim) and al-Tablawi
audio come from https://mirrors.quranicaudio.com . Tafsir and layout copies on the device are refreshed within the
7-day limit the Developer Terms set.

## Word timing data (quran-align)

`app/src/main/assets/quran/pronunciation_reference.json` carries per-word timings derived from quran-align by
Collin Fair, https://github.com/cpfair/quran-align , licensed CC BY 4.0,
https://creativecommons.org/licenses/by/4.0/ .

Changes made: quran-align's segments are mapped onto this app's word tokens, and six ayahs are reconciled
explicitly - 2:181, 8:6, 13:37, 15:7, 27:20 and 36:22 - because a word splits or merges across their segments. The
alignment is machine-generated, not human-reviewed. No quran-align code is included in the app, only its timing
data. The project's README asks to be told when the data is used; that is a courtesy request, not a condition of
the licence.

Husary word timings are Quran Foundation's own segments for recitation 6, read at run time from the content host
and from the Quran Foundation API as the fallback. No timing file is bundled in the app.

**No Quranic Universal Library (QUL) or Tarteel timing data is bundled.** A QUL-derived timing file was bundled in
earlier copies and was removed in copy 19 on the owner's decision of 5 December 2026, because QUL states no
licence for it and it was measured against a different audio file set.

## Tanzil metadata

Surah, juz and page structure data from the Tanzil Project, https://tanzil.net , terms of use
https://tanzil.net/download , Creative Commons Attribution 3.0. The file is used verbatim and unmodified.

## Not bundled, and not redistributed

- No audio file is shipped, in either Gradle flavour. `app/src/offline/assets/quran/audio/` holds only
  `husary_manifest.json` and `husary_aac_manifest.json`; the audio itself is not in the repository.
- No speech model. Sherpa-ONNX, ONNX Runtime and FastConformer are not in Gradle, the source sets or the APK; any
  reference to them in `docs/` is historical. Voice recitation uses the Android system `SpeechRecognizer`, and the
  installed provider's own privacy policy applies to the audio.
- quran.com-images (GPL code; its fonts and pages belong to KFGQPC) and Quran-PNG (no declared licence) are external,
  build-time comparison references only. Nothing from either is embedded in the APK.
- Speech matching forms are built from the plain (imlaei) spelling fetched from the app's own content host, which
  builds it from Quran Foundation Content Sync. They are used for comparison only, are never displayed, and no table
  of merged forms is bundled or published.

## Libraries

Every library packaged in the app is Apache License 2.0; the full list is in `CREDITS.md` and the licence text is
`LICENSE-APACHE-2.0.txt`. JUnit 4.13.2 (EPL 1.0) is a test-only dependency and is not in the APK.

## Licence files shipped in the APK

`CREDITS.md`, `NOTICE.md`, `PRIVACY.md`, `LICENSE-APACHE-2.0.txt` and `LICENSE-CC-BY-3.0.txt`, all under
`app/src/main/assets/third_party_licenses/`, and all readable in the app's legal-notices screen.

## Contact

A rights holder who wants a credit corrected or content removed can write through
https://tarteelak-site.vercel.app/ or open an issue at https://github.com/ysrg2003/tarteelak .
