# APPROVED-020 | النسخة المعتمدة 20

Copy 20 is the published Tarteelak identity build of copy 19's contents: same app source, package
`com.tarteelak`, signed with the published release key, so it installs in place over the published 1.0.11.
The owner installed it on 6 December 2026, reported it working, and approved it as approved copy 20.

## Build identity

| Field | Value |
|---|---|
| Package (applicationId) | `com.tarteelak` |
| Namespace (classes) | `com.example.quranoffline` (unchanged since 1.0.11) |
| versionCode | 39 |
| versionName | 1.0.12 |
| Label | `ترتيلك: اقرأ وارتق ورتل` |
| APK | `Tarteelak-1.0.12.apk` |
| Bytes | 5,513,178 |
| SHA-256 | `a2a4580f122090a4427d199cbc7c56143ea7b86838c48ac1d0d66bb17ca28165` |
| classes.dex SHA-256 | `2a8d2456d4d26a97e121612a212c8adf91573a1f65662e9db52945daebd861c8` |
| CI run | 47559437254, success, commit 20b82e8 on branch `ci-main-identity` |
| CI artifact | 15949596851, `app-main-identity-release.apk`, 5,509,286 bytes, SHA-256 `3a1701f0060717d8826f93f34bc2b394044831b83e4f69d3ed9cc3ce8c2b19be` |
| Signer certificate SHA-256 | `9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958` |
| Signer public key SHA-256 | `d80bdaee4cd81c5230eda03f84061f7836bc9547d41ded8de816a87075dc9cb4` |
| Signature schemes | v1 off, v2 on, v3 on, one signer, no `META-INF` signature files |
| Published asset | `tarteelak-v1.0.12` / `Tarteelak-1.0.12.apk` |

The certificate and public key are the same as the published 1.0.11 asset, so this is an in-place update, not a
second app. 1.0.11 was 6,332,814 bytes with versionCode 38 / versionName 1.0.11; copy 20 is 819,636 bytes smaller,
which is the QUL timing file leaving the APK.

## Provenance of the tag

The release tag `tarteelak-v1.0.12` points at commit `fe03378`, which sits on branch `ci-main-identity` rather than
on `main`. Its tree at creation was identical to `main`'s `d305f13` (the same record committed to `main` by
cherry-pick), and its `app/` tree is identical to copy 19's commit `7b6ea0f`, so the tag carries exactly the source
this record describes. The tag was left where it was pushed: moving a pushed tag means deleting and re-creating it,
which the standing rules bar. Anything committed to `main` after `d305f13` is record-keeping only and does not
change the built artifact.

## What copy 20 is, and what it is not

The app source is copy 19's tree (commit 7b6ea0f, recorded in `docs/approved-019/APPROVED-019.md`) with no code
change. The only difference between the two builds is the build identity and the signature:

- copy 19 was built as `com.example.quranoffline.apiaudioreclone` with label "Quran Memorization Online", which is
  a different app from the one on the site;
- copy 20 is built as `com.tarteelak` with the Tarteelak label and the published key, which is the same app as 1.0.11.

Everything else in copy 19's record therefore carries over unchanged: the QUL timing file is gone, Husary word
timings come from Quran Foundation's own segments for recitation 6 through the same host-first path as every other
reciter, the three credit strings are in, and the known limits are the same.

## The package ID error, recorded

The first build of this copy (18:54 on 5 December 2026, 5,513,178 bytes, SHA-256
`a1ba6a0540b6c06ae776180f71b3f5024eddc94e4f4060a73cb42907761002cc`) carried package `com.example.quranoffline`
and was withdrawn before it was published. Cause: the new workflow never set `RECLONE_APP_ID`, so
`app/build.gradle.kts` fell through to its default, and the identity step checked that a package was printed
rather than that it was the right one. Fixed in commit 20b82e8: `RECLONE_APP_ID: com.tarteelak` in the workflow
env, and the job now fails unless the APK reports exactly `com.tarteelak` with versionCode 39. The same fix is on
`main` (36adec7).

Anyone holding that withdrawn file has a second app installed beside 1.0.11, not an upgrade.

## Verified from the APK itself, before publishing

1. `apksigner verify`: v1 false, v2 true, v3 true, number of signers 1, certificate `9991c42a…`, key `d80bdaee…`.
2. No `META-INF/*.RSA`, `*.SF` or `*.MF` entries; exactly one signer.
3. From the APK's own manifest: `package: name='com.tarteelak' versionCode='39' versionName='1.0.12'`,
   `application-label:'ترتيلك: اقرأ وارتق ورتل'`.
4. Contents: 92 zip entries, same names, same CRC and same uncompressed size as the CI artifact, nothing added or
   removed, `AndroidManifest.xml` byte-identical. No `audio_timing` or `Husary_Murattal` entry. Credit strings
   present: "Quran data provided by Quran Foundation" (CREDITS.md 2, dex 1), "quran-align" (CREDITS.md 5, dex 1),
   "Speech recognition uses your device" (dex 1; that sentence lives in the app's own text, not CREDITS.md).
   `zipalign -c -p 4` passes.
5. Component identity compared with the published 1.0.11 asset, from both manifests: identical lists.
   `com.example.quranoffline.MainActivity` and `com.example.quranoffline.KhatmaReminderReceiver` are the classes in
   both, and `com.tarteelak`, `com.tarteelak.exports`, `com.tarteelak.androidx` and
   `com.tarteelak.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` follow applicationId in both. Only `applicationId` was
   ever overridden; the namespace never changed. Alarms, the Khatma receiver and pending intents resolve to the
   same classes across the upgrade.

Contents are byte-identical to the CI artifact apart from the APK signing block. The re-signing was done in the
build sandbox with `tarteelak.jks` (alias `reclone`) because the repository token cannot write CI secrets; no
secret, key or password is in the repository or in this record.

## Owner's phone test

Telegram, 6 December 2026: message 67270157, "ركبت وكله شغال بشكل سليم وممتاز" (installed, everything working
properly), and message 67270160, approving this build as approved copy 20 with the documentation and the notes.
The phone checks are his; nothing beyond what he reported is claimed here.

## Site publishing path

The site repo `ysrg2003/tarteelak-site` (branch `main`) is updated by a normal `git push`. The fine-grained GitHub
token in the build sandbox now carries Contents read and write on both `tarteelak` and `tarteelak-site`; this was
checked on 6 December 2026 with a blob create on each repo (201 on both). The token itself is never stored in either
repo or in this record. For the next copy, update the download URLs, version strings and sizes in `index.html`,
`articles/*.html` and `llms.txt`, then push to `main`.

The token is not durable. It lives only in the build sandbox at `/tmp/gh-tok`, and a sandbox reset removes it (other
agents lost theirs twice on 6 December 2026). The saved vault login "GitHub token tarteelak-site" (site github.com)
is the source: after a reset, first copy it back into the sandbox with `tools vault write-file --key password --name
"GitHub token tarteelak-site"`, then write it to `/tmp/gh-tok`. If that is refused or the item is gone, ask the owner
for a new token through a vault request, never in a chat or agent message. Check the token still reaches the site
repo before relying on it.

Site state for copy 20: commit `32f1a47` pushed 6 December 2026. GitHub Pages
(`ysrg2003.github.io/tarteelak-site`) serves 1.0.12 and the `tarteelak-v1.0.12` asset URL. The Vercel address
(`tarteelak-site.vercel.app`, the page's canonical URL) was still serving 1.0.11 after the push; its deploy source was
not confirmed when this was written.

## Known limits carried into this copy

- Word timings for every reciter need the network the first time a surah is opened in a session. Text, page layout
  (cached, refreshed every 7 days, bundled fallback) and the font still work with no connection.
- The seven word-count ayahs (2:181, 8:6, 13:37, 15:7, 27:20, 36:22, 37:130) still take the deprecated
  `api.quran.com` path for word audio; all seven refuse on the count check and play the ayah clip.
- Measured shift against the removed QUL windows: 0 ayahs identical, 21 ayahs with a different segment count,
  first word moves by a median of 550 ms and at worst 4,090 ms, 1,059 ayahs by more than one second. That is the
  timing change a user feels, and the owner's phone test is the only check of it.
- Nothing beyond the owner's report was tested on a physical phone in the build environment.

## Release notes published with this copy

See the GitHub release `tarteelak-v1.0.12` ("approved-020 (Tarteelak 1.0.12)") for the text shown with the
download. It is reproduced here so the record does not depend on the release page:

> 1.0.12 (versionCode 39)
>
> Approved release 020. The owner installed this build over 1.0.11 on Dec 6, 2026 and reported it working; he
> approved it as approved copy 20 in Telegram (messages 67270157 and 67270160). His phone checks are his; nothing
> beyond what he reported is claimed here.
>
> Same app as 1.0.11: same package `com.tarteelak`, same signing key, so it installs straight over 1.0.11 without
> uninstalling and keeps your settings and downloaded audio.
>
> Changes against 1.0.11:
>
> - The bundled Husary word-timing file is gone. It came from the Quranic Universal Library (resource 112,
>   recitation 20), which states no licence for it, and it was measured on a different audio file set from the one
>   the app plays. Husary word timings now come from Quran Foundation's own segments for recitation 6, from the
>   content host first and the Quran Foundation API as the fallback, the same path as every other reciter.
> - The app is about 800 KB smaller as a result.
> - Credit lines are in the app: Quran data provided by Quran Foundation, the quran-align word-timing data under
>   CC BY 4.0, and an honest note that recitation recognition uses your device's own speech service.
>
> What to expect:
>
> - The first time you open a surah in a session, word timings need a connection. Text, page layout and the font
>   work offline.
> - Seven ayahs still play the whole-ayah clip instead of a single word clip, because their word count does not
>   match the audio: 2:181, 8:6, 13:37, 15:7, 27:20, 36:22, 37:130.
>
> باختصار: نفس التطبيق بنفس التوقيع، يُثبَّت فوق 1.0.11 ويحفظ إعداداتك وتحميلاتك. أُزيل ملف توقيت الحصري المضمَّن
> لأنه بلا ترخيص ومقاس على ملف صوتي مختلف، والتوقيتات الآن من مقاطع Quran Foundation للقراءة 6 مثل بقية القراء.
> التطبيق أصغر بنحو 800 كيلوبايت.
