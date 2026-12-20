# INIT — tarteelak (ysrg2003/tarteelak)

وثيقة تهيئة للمطوّر/الوكيل: ما المشروع، كيف تترابط أجزاؤه، وما القواعد التي لا تُكسر.
المصدر الحاكم داخل المستودع نفسه: `README.md` ثم `AI_CONTEXT.md` ثم `docs/`.
هذه الوثيقة ملخّص عملي، لا بديل عنهما عند التعارض.

## 1. ما هذا التطبيق

تطبيق Android عربي (Kotlin + Jetpack Compose) لقراءة المصحف بالنص العثماني
ولحفظ وتسميع الآيات مع تصحيح صوتي محافظ على ترتيب الكلمات:

- يعرض صفحات المصحف (604 صفحات) كنص `line.text` من مرجع Word، بخط KFGQPC
  المضمّن — لا صور مصحف داخل APK.
- يخفي النص للتسميع من الحفظ، ويقارن كلام المستخدم (Android
  `SpeechRecognizer`) بالمرجع كلمةً كلمةً بموضعها، ويعلّم الخطأ/المحذوف
  ويمنع التقدّم قبل التصحيح (barrier).
- يشغّل تلاوة الآية/الكلمة (الحصري وغيره) بتوقيتات كلمات من Quran Foundation.
- تفسير، بحث، ختمة وتذكيرات، أهداف حفظ، سجل أخطاء محلي، نسخ احتياطي محلي.
- مجاني، بلا إعلانات، صدقة جارية. الكود MIT؛ نص المصحف والخط لمجمع الملك
  فهد دون موافقة مكتوبة — الاعتماد على رخصة الخط وعلى مجانية التطبيق.
  لا تُضمَّن بيانات توقيت QUL أو Tarteel إطلاقًا.

الحالة: المنشور هو نكهة `online`، الإصدار 1.0.12 (versionCode 39)،
~5.51 MB، بلا صوت مضمّن. نكهة `offline` بقي منها الاسم وملفا manifest فقط
(لا ملفات صوت في المستودع)؛ توثيقها تاريخي.

## 2. القواعد الذهبية (لا تُكسر)

1. `line.text` ونص Word canonical هو مصدر العرض والحكم. لا تعدّل طبقة
   العرض النصَّ الحاكم لتناسب نتيجة التعرف، ولا تدخل صور مصحف في APK.
2. النص الخام من المعرّف (`RecognitionUpdate.value` / `providerText`)
   لا يُستبدل بنص Word قبل الحكم.
3. المطابقة موضعية: كلمة محذوفة وسطية = `MISSING`، وما بعدها `UNCERTAIN`
   حتى التصحيح؛ لا انتقال لآية لاحقة قبل إزالة الـbarrier.
4. البسملة الافتتاحية عنصر مستقل لكل سورة (عدا الفاتحة لها صفها، والتوبة
   بلا بسملة) ولا تدخل `allAyahs` أبدًا.
5. التسميع يقارن الكلمات وترتيبها فقط — لا أحكام تجويد ولا مدود.
6. تشغيل آية كاملة يبدأ من offset صفر، لا من أول cue.
7. لا أسرار في المستودع: مفاتيح المحتوى والتوقيع تأتي من متغيرات بيئة
   `RECLONE_*` وقت البناء فقط.
8. كل تعديل يرتبط باختبار، وتُشغَّل بوابات التحقق قبل أي ادعاء.

## 3. خريطة المستودع

| المسار | الدور |
|---|---|
| `app/` | وحدة Android الوحيدة (`settings.gradle.kts` يضم `:app` فقط) |
| `app/src/main/java/com/example/quranoffline/` | واجهة Compose والشاشات (16 ملفًا، أكبرها `MainActivity.kt` ~2281 سطرًا) |
| `.../data/` | المنطق كله: مستودعات، مطابِق، متعقّبات، صوت، مخازن محلية (~60 ملفًا) |
| `app/src/main/assets/quran/` | الأصول الحاكمة: نص/تخطيط/نطق/معاينة/ميتا |
| `app/src/test/` | 89 ملف اختبار JUnit (~5737 سطرًا) + fixtures تفسير |
| `app/src/offline/assets/quran/audio/` | manifestا صوت الحصري فقط (تاريخي) |
| `backend/qf-sync/` | مزامنة Node (`sync.mjs` + `transform.mjs` + اختبار) لخادم محتوى Quran Foundation |
| `scripts/` | ~40 سكربت Python/Shell: توليد الأصول والتحقق والتدقيق |
| `docs/` | ~40 وثيقة: حقوق، مواصفات، تدقيقات، ملاحظات إصدار |
| `.github/workflows/` | بناء CI + التقاط لقطات قارئ/تفسير |
| `native/` | مكوّنات أصلية مساعدة |
| جذر المستودع | `README.md`، `AI_CONTEXT.md`، سجلات تغيير وإصدارات، `LICENSE` |

حجم الكود الرئيسي ~15,555 سطر Kotlin.

## 4. الطبقات وتدفق البيانات

### 4.1 الأصول الحاكمة (build-time → runtime)

- `word_reference_ayahs.json` — 6,236 آية و77,430 كلمة؛ لكل كلمة `text`
  عثماني و`matchText` للمقارنة. يقرأه `QuranRepository` إلى
  `QuranAyah/QuranWord`.
- `word_reference_layout.json` — 604 صفحات و9,048 سطرًا ومواضع الأسطر.
- `word_reference_preview*.json` — صفحات 1–5 (36 آية) لعرض فوري قبل اكتمال
  التحميل الكامل.
- `pronunciation_reference.json` — 6,236 صفًا: `spoken` و`spokenTokens`
  و`maddPositions` وربط الصوت؛ مرجع متوقّع مشتق وقت البناء، يقرأه
  `PronunciationReference`. توقيتات الكلمات فيه من quran-align (CC BY 4.0).
- `quran-meta-data.xml` — تنظيم السور/الصفحات/الأجزاء (Tanzil، CC BY 3.0)،
  يقرأه `QuranMetadata`.
- الخط: `res/font/kfgqpc_hafs_uthmanic_script.ttf`.

التحميل: preview أولًا، ثم الأصول الكاملة بالتوازي على `Dispatchers.IO`
داخل `coroutineScope`، ولا يصبح `assetsReady=true` إلا بعد التحقق من
التوافق (`QuranViewModel`، ~2297 سطرًا — قلب الحالة والتنسيق).

### 4.2 التسميع (القلب)

```
الميكروفون → OnlineSpeechSession (Android SpeechRecognizer)
           → RecognitionUpdate (value تراكمي خام + providerText)
           → RecitationProgressTracker (state machine + barrier + تصحيح)
           → RecitationMatcher (مطابقة كلمة بموضعها + قواعد رسم/وقف)
           → حالة الكلمات في الواجهة + LocalRecitationErrorStore
```

- `OnlineSpeechSession`: partial لا ينهي الجلسة، final يُضاف إلى
  `committedText`، وإعادة فتح segment تلقائيًا بعد النتائج/الأخطاء العابرة.
- `RecitationProgressTracker` (~798 سطرًا): الحكم الموضعي والـbarrier
  والإيقافات. `OpeningBasmalaProgressTracker` نسخة مستقلة للبسملة تستخدم
  كلمات 1:1 وتعيد ترميز الخطأ على السورة الفعلية.
- `RecitationMatcher` (~516) + عائلته: `RecognizerForms`،
  `RecognizerSpacedForms`، `PronunciationSpeechMatcher`، `Muqattaat`،
  `WordDisplayRules` — تطبيع صيغ المعرّف والوقف والهمزات والألفات.
- وضع الكتابة: كود مدمج (`RecitationCard`) لكنه غير قابل للوصول في البناء
  الحالي منذ القارئ بملء الشاشة؛ يمر بنفس الـtracker مع قبول الرسم المطبّع.

### 4.3 الصوت والتوقيت

```
WordTimingRepository (segments Quran Foundation، قراءة 6 للحصري)
  → TimingWordMapper (نوافذ كلمة/آية، padding ≤120ms، إصلاح cue طرفي)
  → ReferenceAudioPlayer (MediaPlayer + queue + clamp على المدة الفعلية)
```

- لا ملف توقيت مضمّن منذ v19؛ التوقيتات تُجلب من مضيف المحتوى
  (`/recitation/6/<surah>.json`) ثم API احتياطيًا، وتُحفظ مع الصوت المنزَّل.
- `AudioDownloadManager/Downloader/PackStore` لإدارة حزم الصوت المنزّلة
  وأحجامها (`measured_sizes.json`، `AudioPackSizes`).
- `QuranComAudio/QuranComLayout` و`ContentBackend/RemoteAssetManager`:
  مسارات المحتوى عن بُعد وخادم المحتوى الخاص (انظر `docs/CONTENT_SERVER.md`).

### 4.4 الواجهة

- `MainActivity` — سطح صفحة المصحف والتبويبات والتفاعلات.
- `ImmersiveReader` — القارئ بملء الشاشة (التبويب 4 يفتحه دائمًا).
- `WordReferenceLineView` — يعرض `line.text` ويلوّن spans فقط؛ الصفحة
  مالكة خرائط البحث والـcache (`LineFitCache`، `LineWordSpans`).
- شاشات: `KhatmaScreen` + `KhatmaReminders` (منبّهات/إقلاع)، `TafsirUi`،
  `SearchNav`، `FirstOpenSetup` + `SetupScreenContent`، `Appearance`،
  إعدادات تنزيل الصوت/التفسير، `ReportPdf`، `BarsPolicy`.

### 4.5 المخازن المحلية (بلا حساب، على الجهاز)

`LocalSessionStore`، `LocalMemorizationProgressStore`،
`LocalRecitationErrorStore`، `LocalGoalStore`،
`LocalCorrectionSettingsStore`، `SaveMarks`، `LocalBackup`، `LogExport` —
فوق DataStore Preferences. التفسير: `Tafsir` + `TafsirDownloadManager`.

### 4.6 الخلفية والأدوات

- `backend/qf-sync`: مزامنة محتوى Quran Foundation إلى مضيف المحتوى
  (Cloudflare Pages) الذي يقرأه التطبيق عبر `CONTENT_BASE_URL`.
- `scripts/`: توليد مرجع الكلمات/التخطيط/النطق/المعاينة، والتحقق منها،
  وتدقيق حدود الصوت. بوابات الإصدار في `README.md` §التحقق.
- CI: بناء + التقاط لقطات للتحقق البصري من القارئ والتفسير.

## 5. البناء والنكهات

- Gradle، JDK 17+ (الاختبارات الأخيرة JDK 21)، Android SDK 35،
  minSdk 26، Compose BOM 2024.12.01، R8 + shrink في release.
- نكهتان على بُعد `distribution`:
  - `online`: لاحقة `.apiaudioreclone` افتراضيًا، `OFFLINE_DISTRIBUTION=false`،
    مضيف محتوى ومفاتيح من `RECLONE_CONTENT_URL/KEY`.
  - `offline`: لاحقة `.offline`، `OFFLINE_DISTRIBUTION=true`، بلا مضيف محتوى
    (عدا صيغ المقارنة احتياطيًا).
- متغيرات بيئة: `RECLONE_APP_ID`، `RECLONE_APP_LABEL(_HEX)`،
  `RECLONE_ID_SUFFIX`، `RECLONE_KS` + `RECLONE_KS_PASS` (توقيع release؛
  غيابها = توقيع debug)، `RECLONE_CONTENT_URL/KEY`.
- أوامر: `:app:assembleOnlineDebug`،
  `:app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest`.
  التفاصيل في `docs/BUILD-AND-SETUP.md`.
- الصلاحيات: INTERNET، ACCESS_NETWORK_STATE، RECORD_AUDIO،
  POST_NOTIFICATIONS، RECEIVE_BOOT_COMPLETED، منبّهات دقيقة (للختمة).

## 6. أين أعدّل ماذا

| الهدف | ابدأ من |
|---|---|
| حكم التسميع/الـbarrier | `data/RecitationProgressTracker.kt` + اختباراته |
| قبول صيغة نطق/رسم | `data/RecitationMatcher.kt`، `RecognizerForms.kt` |
| جلسة الميكروفون | `data/OnlineSpeechSession.kt` (لا تغيّر extras بلا دليل) |
| عرض الصفحة/الأسطر | `WordReferenceLineView.kt`، `ImmersiveReader.kt` |
| تشغيل كلمة/آية | `data/TimingWordMapper.kt`، `ReferenceAudioPlayer.kt` |
| تنزيل الصوت/التفسير | `data/AudioDownloadManager.kt`، `TafsirDownloadManager.kt` |
| الختمة والتذكيرات | `data/Khatma*.kt`، `KhatmaReminders.kt` |
| خادم المحتوى | `backend/qf-sync/` + `docs/CONTENT_SERVER.md` |
| الأصول الحاكمة | `scripts/build_*.py` ثم بوابات `validate_*.py` |

## 7. حدود الإثبات

- مثبت: compile + اختبارات وحدة للنكهتين، تدقيق حاويات الصوت، barrier
  البسملة، بدء الآية الكاملة من صفر في المصدر.
- مؤجل/غير مثبت: سلوك الميكروفون وSpeechRecognizer على هاتف حقيقي،
  أداء الجهاز الفعلي، استماع لغوي شامل لكل الآيات.
- لا تدّعِ نجاح جهاز/صوت حي من بناء ناجح وحده.
