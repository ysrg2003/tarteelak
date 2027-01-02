# Changes — 1.0.75 / versionCode 115

## Quran Lab offline setup (2027-01-02)

- Offline build carries `QURANLAB_KEY` from git-ignored `local.properties` or the `QURANLAB_KEY` GitHub Actions secret
  (read into `BuildConfig` in `app/build.gradle.kts`); it defaults to the on-device engine (`ONDEVICE_ENGINE_DEFAULT=true`).
  Online build has no key and defaults to system speech.
- `QuranLabSession` runs the calibrated engine (`FeedbackEngine`) on the finished take, shows findings through
  `FindingPolicy` (`FindingGate.FINDINGS_TO_PAGE = true`), and calls `reportRecited` with the take's range (also on a
  cancelled take, without the engine).
- Removed the app's `sharing.setOn(false)`: the SDK's sharing sheet is the learner's choice and is not hidden.
- Debug-only sample-clip hook (`quranlab_sample` extra) plays the first clip and logs the heard text + diagnose JSON
  under `QuranLab`.
- CI offline job gets `QURANLAB_KEY` and the release keystore, builds/tests offline, and prints the release signing
  certificate. The key's package is `com.tarteelak.offline`; the release cert is registered on the key.
- Skill 3.1.36 saved at `.claude/skills/quranlab-sdk/SKILL.md`; `quranlab-sdk.checked` is ignored.

## Verification

- GitHub Actions run on `quranlab-offline-setup`: `offline-apk`, `apk`, `native` all green. Offline debug APK
  33,377,351 bytes, no audio, NPL-1.3.txt + CREDITS.md present; online release 10,636,131 bytes.
- `:app:testOfflineDebugUnitTest` passed in the green run (the build would fail otherwise).
- Portal: key `ورد — حفظ وتسميع القرآن, Android, production` registered for `com.tarteelak.offline`;
  signing digest `e4c456fc…ff5e` (CI release), 512 icon uploaded, declaration stored.
- Offline release APK built/uploaded in CI run 53290140950 (main, commit 9647ae5) as `quran-offline-release-apk`.
- Device run with the release APK: model download completed (~55.5 MB), engine works; `/v1/setup/check`
  registered ok (`android:com.tarteelak.offline`), `verified: true`, sdk 4.1.2 current. The app is not published yet.

## Left for you

- Release device run is done (see Verification). Remaining: Play App Signing certificate if the app is on Play;
  declare real daily users/minutes/hours if you have them; publish (needs your consent).
- If the app is on Google Play, add the Play App Signing certificate (only the developer can read it) beside the CI
  release digest.
- Declare daily users/minutes/expected hours only if you have real numbers (not estimated here).
