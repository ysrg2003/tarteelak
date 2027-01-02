# AI_CONTEXT — Quran Memorization Online / Offline

> **تحديث 2027-01-02 (HEAD `52e6d1a8`، الإصدار 1.0.75 / versionCode 115):** هذا الملف محدَّث بالكامل تقريباً. المنشور هو `online` (`com.tarteelak`)، والنسخة `offline` بناء حقيقي يحمل مفتاح Quran Lab من local.properties/CI ويشغّل المحرّك افتراضياً. محرّك Quran Lab على الجهاز **مُنفَّذ وموصول** وليس اختيارياً فقط: `data/quranlab/` مع `ModelManager`/`QuranLabSession`/`TakeWindow`/`FeedbackEngine`، واختبارات تتضمن متجهات المحرّك. لكن الحكم المحكَّم **مُعطَّل عن الظهور** في هذا البناء (`FindingGate.FINDINGS_TO_PAGE = false`)، والافتراضي ما زال `SYSTEM_SPEECH`. المرجع الأحدث: `docs/ARCHITECTURE.md` (لقطة على HEAD) و`docs/CODE_REFERENCE.md` (فهرس مكمّل يغطي كل ملف). لم يُعِد بناء 1.0.75 في هذه الجولة، فأرقام APK/SHA في §10 آخر قياسات قبل الإصدار وليست من 1.0.75.

## 1. الهوية والحدود

هذا مستودع تطبيق Android عربي لحفظ وتسميع القرآن وقراءة صفحات المصحف بالنص العثماني المشتق حرفياً من ملف Word المرجعي. الحزمة هي `com.example.quranoffline`، والواجهة Kotlin/Jetpack Compose، والحد الأدنى Android 26، و`compileSdk/targetSdk` يساويان 35. يدعم المشروع variantين مستقلين: `online` و`offline` يستخدمان Android `SpeechRecognizer` للتسميع الصوتي، بينما يختلفان في أصول صوت الحصري المضمّنة.

> **القاعدة الذهبية:** `line.text` والنصوص والرموز من Word canonical هي مصدر العرض. لا تُعدّل طبقة العرض النص الحاكم لتناسب نتيجة التعرف، ولا تُدخل صور Quran-PNG أو quran.com-images في APK.

هذه النسخة ليست تصريحاً تجارياً أو عاماً بإعادة التوزيع. حقوق تضمين Word، وخط KFGQPC، وتسجيل محمود خليل الحصري، وبيانات التوقيت المشتقة، ما زالت تحتاج إذناً صريحاً قابلاً للإثبات. حالة التوزيع الحالية هي **internal testing only**.

## 2. النتيجة الناجحة الأولى

من جذر المستودع يمكن بناء واختبار نسخة Online محلياً بعد ضبط JDK 21 وAndroid SDK 35:

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_SDK_ROOT=/home/ubuntu/tools/android-sdk
/home/ubuntu/tools/gradle-8.10.2/bin/gradle :app:testOnlineDebugUnitTest --no-daemon
```

النتيجة المثبتة في هذه الجولة هي `BUILD SUCCESSFUL` لاختبارات Online وOffline. هذا لا يثبت تشغيل الميكروفون على هاتف، ولا يثبت سلامة مزود SpeechRecognizer أو inference المحلي على كل الأجهزة.

## 3. خريطة المستودع والطبقات

| المسار | المسؤولية الفعلية | العقد أو الاختبار المرتبط |
|---|---|---|
| `app/build.gradle.kts` | SDK، Compose، flavor dimensions، وتوزيع الأصول | assemble/test variantين |
| `app/src/main/AndroidManifest.xml` | `INTERNET` و`RECORD_AUDIO` مشتركان لأن SpeechRecognizer يحتاج الشبكة والتسميع الصوتي يحتاج الميكروفون | فحص APKs |
| `app/src/main/assets/quran/word_reference_ayahs.json` | النص الحاكم والكلمات و`matchText` | `scripts/validate_word_reference_content.py` |
| `app/src/main/assets/quran/pronunciation_reference.json` | expected spoken tokens وmadd وبيانات ربط الصوت | اختبارات matcher/حجم 6236 |
| `app/src/main/assets/quran/word_reference_layout.json` | 604 صفحة ومواضع/أسطر Word | `scripts/validate_word_reference_layout.py` |
| `app/src/main/assets/quran/quran-meta-data.xml` | metadata التنظيمية للسور والآيات والصفحات والأجزاء | `QuranMetadataRepository` |
| `app/src/main/java/.../data/QuranRepository.kt` | قراءة Word canonical إلى `QuranAyah/QuranWord` | word text tests |
| `.../PronunciationReference.kt` | قراءة asset pronunciation التفصيلي، لا قراءة provider output | pronunciation tests |
| `.../RecitationMatcher.kt` | مطابقة كلمة متوقعة مع observed forms وقواعد الرسم/الوقف | matcher tests |
| `.../RecitationProgressTracker.kt` | state machine للتسميع العام، barrier، correction، pauses | tracker tests |
| `.../OpeningBasmala.kt` | كشف البسملة الافتتاحية وعزلها عن ayah list | `OpeningBasmalaTest` |
| `.../OpeningBasmalaProgressTracker.kt` | tracker مستقل للبِسملة باستخدام كلمات 1:1 دون إدخالها في allAyahs | omitted-middle regression |
| `.../OnlineSpeechSession.kt` | جلسة Android SpeechRecognizer وتراكم partial/final وإعادة التشغيل | hardware only for provider behavior |
| `.../QuranViewModel.kt` | يمرر نص الكتابة النهائي إلى نفس مسار التقييم دون تشغيل الميكروفون | typed tracker tests |
| `.../ReferenceAudioPlayer.kt` | MediaPlayer، AssetFileDescriptor، queue، word padding، clamp duration | audio boundary review |
| `.../TimingWordMapper.kt` | تحويل timing إلى word/whole-ayah windows | `TimingWordMapperTest` |
| `app/src/main/java/.../WordReferenceLineView.kt` | عرض `line.text` وتلوين spans فقط | canonical text invariant |
| `app/src/main/java/.../MainActivity.kt` | سطح صفحة المصحف والـCompose interactions | visual/device verification |
| `scripts/` | توليد timing/audio manifests وتدقيق Word والصوت | release gates |
| `docs/` | provenance، حقوق، تدقيقات، matrix، release notes | cross-document validation |

## 4. البناء والفصل بين الإصدارين

| الخاصية | Online | Offline |
|---|---|---|
| Gradle flavor | `online` | `offline` |
| application id suffix | `.online` | `.offline` |
| `OFFLINE_DISTRIBUTION` | `false` | `true` |
| ASR الصوتي | `OnlineSpeechSession` / Android SpeechRecognizer | `OnlineSpeechSession` / Android SpeechRecognizer |
| التسميع بالكتابة | محلي عبر `RecitationProgressTracker` | محلي عبر `RecitationProgressTracker` |
| النص والتوقيتات وpronunciation | assets محلية | assets محلية |
| صوت الحصري | يُجلب HTTPS عند الحاجة أو من cache بحسب mode | 6236 M4A داخل APK عبر `AssetFileDescriptor` |
| model/Sherpa | غير موجود | غير موجود |
| INTERNET | موجود | موجود؛ مطلوب لـSpeechRecognizer فقط أثناء التسميع الصوتي |
| RECORD_AUDIO | مطلوب للتسميع الصوتي فقط | مطلوب للتسميع الصوتي فقط |

`online` هنا ليس APK فارغاً: قاعدة النص/التخطيط/timing/pronunciation والـpreview محلية، بينما صوت القراءة وprovider ASR هما الحدّ الخارجي. `offline` يعيد توزيع صوت M4A فعلياً داخل APK، بينما يبقى provider ASR الجزء الخارجي الوحيد في التسميع الصوتي؛ لذلك وضع الحقوق فيه أشد حساسية.

## 5. العقود والحالة والبيانات

### 5.1 النص والتخطيط

`word_reference_ayahs.json` يحتوي 6236 آية و77430 كلمة. كل Word يحافظ على `text` العثماني و`matchText` المخصص للمقارنة؛ asset الحالي لا يُفترض أن يحتوي حقول pronunciation التفصيلية. `word_reference_layout.json` يحفظ خطوط الصفحة. `word_reference_preview.json` و`word_reference_preview_layout.json` مشتقان للصفحات 1–5 وعددها 36 آية لتقديم واجهة مبكرة. في وضع الكتابة يضيف tracker قبول الرسم القرآني المطبّع إلى الصيغة المنطوقة؛ لذلك `الرحمن` و`الرحمان` صحيحان للكلمة `ٱلرَّحۡمَٰنِ` دون تغيير `text`. الصوت لا يفعّل هذا الخيار.

`QuranViewModel` لا يضع `assetsReady=true` إلا بعد تحميل النسخة الكاملة والتحقق من compatibility. preview يعرض صفحة أولى فقط عندما لا توجد القائمة الكاملة، ثم يستبدلها بالمصدر الكامل. القراءة لا تستخدم صور Quran-PNG كأصل runtime.

### 5.2 طبقة النطق

`PronunciationReference.load()` يقرأ `quran/pronunciation_reference.json`، وليس Word JSON. هذا asset التفصيلي يحتوي 6236 صفاً وحقولاً مثل `spoken`, `spokenTokens`, `maddPositions`, وحقول audio-word linkage. هو expected reference مشتق build-time، وليس ناتج SpeechRecognizer. النتيجة الخام من provider تبقى في `RecognitionUpdate.Text.providerText`/`value` ولا تُستبدل بهذه الطبقة قبل الحكم.

### 5.3 محرّك Quran Lab على الجهاز (مُنفَّذ، افتراضي في offline، وموصول بالعرض وreportRecited)

ليس مقترحاً: الكود موجود في `data/quranlab/` ويُستدعى من `QuranViewModel`، ومفتاحه يُقرأ عبر `QuranLabKey.value`: في فلب `online` من `BuildConfig.QURANLAB_KEY`، وفي فلب `offline` نص فارغ. الاختيار في الإعدادات ← «محرّك التسميع»، والافتراضي `SYSTEM_SPEECH`؛ المواصفة اقترحت جعل «على الجهاز» الافتراضي بعد بوابات §12، لكن هذا القلب لم يُصنع.

| الملف | دوره |
|---|---|
| `EnginePreference.kt` | يخزن الاختيار (`recitation-engine`/`engine`)، و`engineInUse(preference, modelReady)` يقرّر المحرك الفعلي per session ولا يترك التطبيق بلا مدخّل. |
| `ModelManager.kt` | عميل SDK واحد (`ai.quranlab:tajweedformer:4.1.2`)، تحميل النموذج، منع البيانات المدفوعة بدون موافقة، `removeModels()`، وحالة `ModelState` (Absent/Downloading/AwaitingConsent/Ready/Failed/Unsupported). |
| `QuranLabSession.kt` | `SpeechEngine`: قناة صوت غير محدودة، `PhonemeFollower`، نافذة آية واحدة عبر `TakeWindow`، و`Heard` أثناء الكلام و`Findings` نهاية المقطع و`Mismatch` عند فشل المقارنة. |
| `TakeWindow.kt` | حدود المقطع/الآية، الصوت المحمول قبل البداية، إعادة المحاذاة عند الحدود، وحكم الكلمة المفتوحة/المفقودة. |
| `PhonemeFollower.kt` | يحوّل رؤوس CTC/البدائل إلى مواضع كلمات فقط، بلا نص مستحدث. |
| `FeedbackEngine.kt` + `CalibrationJson.kt` | المعايرة والمدود (`madd`) والتضعيف والقلقه والبدائل، وتُقاس بمتجهات الموزّع. |
| `FindingPolicy.kt` / `ModelMessages.kt` | سياق التصحيح (أول ملاحظة صوتية `validated` فقط) ورسائل عربية واضحة بلا أكواد SDK. |
| `SessionGuard.kt` | مقبض عملية واحدة للجلسة المفتوحة (النموذج يسمح بجلسة واحدة)، مع انتظار محدود ثم استلام قسري لتجنب ميكروفون ميت. |
| `RecognitionUpdate.Heard/Findings/Mismatch` | مواضع كلمات فقط (بلا نص)، حكم نهاية المقطع، وفشل تطابق النص في أي وقت. |

التدفق: `startRecognitionOrSilent()` يختار `onDeviceModel()` قبل فحص الإنترنت؛ عند الجاهزية يبني `QuranLabSession` ويبدأ، وإعادة الربط بعد تصحيح أو سحب صوتي تستخدم `resync()` أو جلسة جديدة من `startRecognitionSession()` تحت `SessionGuard`. في `QuranViewModel` يمرّ `Heard` إلى `tracker.acceptHeard(..., adoptGap, opening, takeId)` مع `acceptRewind` عند البحث العكسي، و`Mismatch` إلى `applyTextMismatch` فوراً، و`Findings` إلى `applyFinding(..., alwaysShow = true, takeId)` — لكن `FindingGate.FINDINGS_TO_PAGE = false` يمنع كل ذلك من الوصول إلى الصفحة: لا تلوين ولا تصحيح ولا إشعار، فالتطبيق يظل يلون فقط ما سمعه. المحرّك يعمل ويُختبر، وطبقة العرض أولاً في قائمة المهام. الاعتماد `ai.quranlab:tajweedformer:4.1.2` مُعلن common لأن `quranlab/` في `main`؛ فلب `offline` بلا مفتاح/نموذج لكنه يحمل المصفوفة على classpath، ولذلك نُزّل نص NPL-1.3 والشكر في `CREDITS.md`/`NOTICE.md`/`THIRD_PARTY_FILES.md`، وCI يبني ويشغّل `offline` ويتحقق من خلونه.

التحقق: متجهات المحرّك مُقيَّدة في `app/src/test/resources/engine-vectors/` (نموذجان: 89+109 حالة، 29 حالة live لكل نموذج) و`EngineVectorsTest`/`FusionVectorsTest`/`FeedbackEngineTest` تفحصها، و`scripts/check_quranlab_word_alignment.py` يفحص تطابق الكلمات. هذه اختبارات JVM لا تُثبت تشغيلاً على جهاز ولا تحملا نموذج SDK حقيقياً على أجهزة مختلفة. فلب `offline` بلا مفتاح ⇒ تعرف نظامي فقط. الـ`FindingGate` و`ON_DEVICE_NOTICE` و`InstantAlertPreference` (إنذار تجريبي يُترك مغلقاً في الافتراضي) كلها نقاط تُفتح بcommit منفصل مع اختبارات جهاز.

### 5.4 توقيتات وصوت الحصري

لا يوجد ملف توقيت مضمَّن في APK منذ النسخة 19. توقيتات الحصري تأتي من segments الخاصة بـQuran Foundation للقراءة 6، عبر ملف المضيف `/recitation/6/<surah>.json` أولاً ثم API كاحتياطي، وهو نفس مسار بقية القراء. ملف QUL السابق (recitation 20/112) أُزيل بقرار المالك في 2026-12-05 لأنه بلا ترخيص ومقاس على ملف صوتي مختلف؛ القياسات في `docs/approved-019/APPROVED-019.md`. لا يعيد runtime تقسيم التوقيتات العادية. عند cue أول/أخير قصير جداً مع فجوة كبيرة، يستخدم `TimingWordMapper` تقديراً edge محدوداً من حدود الجار لتجنب تشغيل الصمت أو tail القصير، ولا يستخدم توقيت Alafasy بديلاً لتسجيل Husary.

مجلد MP3 المصدر الخارجي الذي لا يدخل Git ولا APK هو:

```text
../quran-husary-mp3-source/*.mp3
```

أما M4A المشتقة التي تدخل Offline APK عند البناء فهي:

```text
app/src/offline/assets/quran/audio/husary_aac/*.m4a
```

تدقيق 2026-08-27 أثبت وجود 6236 MP3 و6236 M4A، وإمكانية `ffprobe` لكل ملف. سجل التدقيق الكامل هو `docs/HUSARY_AUDIO_BOUNDARY_AUDIT_2026-08-27.json`. ظهرت مخالفات metadata في 228 صفاً عند مقارنة آخر QUL cue بمدة M4A، وفي 140 صفاً بمدة MP3، كما ظهرت 114 آية يبدأ أول cue فيها بعد 1000ms. هذه ليست دليلاً وحدها على نقص النطق؛ لذلك لم تُعدّل التوقيتات بصمت.

فحص ASR محدود موثق في `docs/HUSARY_AUDIO_SAMPLE_ASR_2026-08-27.md`: `001001.mp3` أعاد «بسم الله الرحمن الرحيم» من بداية الملف تقريباً، و`002015.mp3` أعاد أول كلمة مع بداية صوتية قبل cue الأول البالغ 1330ms. هذه العينة تدعم إصلاح offset، لكنها لا تثبت اكتمالاً لغوياً لكل 6236 آية.

## 6. دورة التسميع والحكم

`OnlineSpeechSession` يعيد contract النسخة العاملة السابقة: partial لا ينهي الجلسة، وfinal يُضاف إلى `committedText`، وبعد النتائج أو أخطاء provider العابرة يعاد فتح segment تلقائياً. `value` هو النص التراكمي الخام الذي يمر إلى state machine، و`providerText` هو أحدث candidate خام للعرض؛ لا تُضاف canonical spelling إلى observed text. وضع الكتابة لا ينشئ جلسة SpeechRecognizer، بل يصنع `RecognitionUpdate.Text` نهائياً ويمرره إلى نفس handler والمتعقب. لم تُضف extras جديدة خارج extras النسخة العاملة السابقة؛ يلزم اختبار الهاتف لإثبات سلوك provider الحقيقي.

`RecitationProgressTracker` يطابق الكلمة في موضعها لا بمجرد وجودها في الجملة. عند missing أو skipped word يثبت correction barrier، وتبقى الكلمات اللاحقة `UNCERTAIN` حتى تُصحح الكلمة الأولى الخاطئة. pause أو partial غير النهائي لا ينهي جلسة الحكم. سجل الأخطاء يحفظ عبر `LocalRecitationErrorStore`.

البِسملة الافتتاحية عنصر مستقل لكل سورة ما عدا الفاتحة والتوبة وفق `QuranPresentation`. لا تُضاف إلى `allAyahs`. عند الاشتباه ببداية البسملة، تمر النتيجة إلى `OpeningBasmalaProgressTracker` الذي يستخدم صف 1:1 كمصدر كلمات فقط ويعيد ترميز سجل الخطأ على السورة الفعلية. اختبار `omittedMiddleWordCreatesBarrierAndLeavesLaterWordUncertain` يثبت أن `بسم الله الرحيم` ينتج `الرحمان=MISSING` و`الرحيم=UNCERTAIN` ولا يمرر الرحيم إلى الآية.

## 7. دورة تشغيل الصوت

`TimingWordMapper.wholeAyah()` يعيد window كاملة تبدأ عند `0`، مع نهاية آخر cue المتاح. `QuranViewModel` يرسل `startMs=0` في queue الخاصة بقراءة الآية/السورة/القرآن والبِسملة؛ لا يُستخدم first word cue لقص القراءة الكاملة. تصحيح كلمة منفردة يستخدم cue الخاص بالكلمة وpadding gap-aware بحد أقصى 120ms داخل الصمت ولا يعبر كلمة مجاورة. `TimingWordMapper` يصلح فقط cue أول/أخير أصغر من 120ms إذا كانت الفجوة إلى الجار 600ms أو أكثر، وإلا يحافظ على cue الأصلي.

`ReferenceAudioPlayer` يقرأ مدة `MediaPlayer` بعد prepare ويقيد start/end إليها. هذا يعالج فروق حاوية AAC وQUL integer cues مثل نهاية 1:1 التي تتجاوز مدة الملف ببضعة milliseconds، من دون تعديل JSON. Offline للبِسملة يمرر `assetPath` إلى M4A المضمّن، بينما Online يستخدم cache/URL.

## 8. إصلاحات الأداء والـrace

تمت معالجة المصادر المحددة من الكود كما يلي:

| المشكلة | الإجراء | حدود الإثبات |
|---|---|---|
| إعادة parsing أو انتظار كل الأصول قبل ظهور UI | preview pages 1–5 أولاً على `Dispatchers.IO`، ثم full load | يلزم قياس هاتف فعلي |
| قراءة full assets بالتتابع | allAyahs، metadata، layout، pronunciation، وtiming مستقلة داخل `coroutineScope`/`async(Dispatchers.IO)` ثم validation قبل UI | الاختبارات تثبت compile فقط |
| `flatMap` لكل 77430 كلمة في كل callback | `QuranUiState.totalWordCount` يحسب أثناء التحميل ويستخدم في cursor bounds | لا يوجد benchmark device بعد |
| بحث `allAyahs.firstOrNull` لكل Word line | خرائط `ayahsByKey` وindex وoffset تُبنى مرة في `MushafPageSurface` وتُمرر إلى السطور | يحافظ على line.text |
| إنشاء خرائط كبيرة داخل كل line | أزيل من `WordReferenceLineView`؛ الصفحة هي مالكة cache | يلزم profile Compose |
| race بين preview وfull load | `loadAssets` ينتظر `previewLoadJob` ويضع full state بعد validation؛ jobs السابقة تُلغى عند تغيير mode | يلزم اختبار lifecycle على الهاتف |

لا يصح وصف الأداء بأنه مُثبت 100% على جهاز المستخدم: لا توجد في هذه الجولة نتيجة ADB أو benchmark startup أو profile frame-time. المثبت هو إزالة عمليات O(n) الواضحة ونقل القراءة الثقيلة خارج Main حسب المصدر والاختبارات.

## 9. Git ونقطة quran V1

HEAD الحالي: `52e6d1a8` «Tarteelak 1.0.75 (versionCode 115)» (2027-01-02)؛ أضاف كود Quran Lab واختباراته و`docs/ARCHITECTURE.md`/`CODE_REFERENCE.md`/دليل التنفيذ، وحدّث `QuranViewModel`/`RecitationProgressTracker`/`ReferenceAudioPlayer`/`RecognitionUpdate`.

النقطة المرجعية المحلية المطلوبة محفوظة باسم tag annotated `quran-v1` وتشير إلى commit `1c7d2dd` برسالة `quran V1 snapshot before audio boundary fixes`. المرشح السابق محفوظ باسم `quran-v1-postfix` ويشير إلى `50eb22e`، ولا يمثل العقد الحالي. الإصدار السابق لعقد الكتابة محفوظ في tag annotated `quran-v1-writing-mode`. الإصلاح الحالي محفوظ في tag annotated مستقل `quran-v1-writing-mode-fix` ويشير إلى commit `2d73c53727a44001443aa5e1deb6cb4a19c17bbc`، مع GitHub prerelease مستقل. MP3 المصدر خارج repository وM4A ignored. لا يُستبدل أي tag تاريخي.

قبل أي push يجب تشغيل:

```bash
git status --short
git log -3 --oneline --decorate
git show --stat quran-v1
git ls-tree -r --name-only quran-v1 | grep 'husary_aac/.*\.m4a' || true
git rev-list --objects --all > /tmp/quran-reachable-objects.txt
# ثم افحص أحجام objects، ولا تدفع إذا ظهرت blobs صوتية ضخمة في refs القابلة للدفع.
```

لا تُخزن MP3/M4A أو APK داخل Git history. التوزيع الكبير، إن سمحت الحقوق، يكون Release asset خارجي لا commit.

## 10. الاختبارات والبوابات

الأوامر التالية هي بوابات المصدر الحالية، وتُشغّل من جذر المستودع مع `JAVA_HOME` و`ANDROID_SDK_ROOT` أعلاه:

```bash
python3 scripts/validate_word_reference_content.py --reference app/src/main/assets/quran/word_reference_ayahs.json
python3 scripts/validate_word_reference_layout.py
python3 scripts/validate_pronunciation_reference.py --reference app/src/main/assets/quran/pronunciation_reference.json
python3 scripts/verify_word_reference_preview.py
python3 scripts/validate_full_quran_assets.py --mp3-dir ../quran-husary-mp3-source
python3 scripts/verify_offline_audio_bundle.py
python3 scripts/audit_husary_audio_boundaries.py \
  --canonical app/src/main/assets/quran/word_reference_ayahs.json \
  --mp3-dir ../quran-husary-mp3-source \
  --m4a-dir app/src/offline/assets/quran/audio/husary_aac \
  --json-output docs/HUSARY_AUDIO_BOUNDARY_AUDIT_2026-08-27.json \
  --markdown-output docs/HUSARY_AUDIO_BOUNDARY_AUDIT_2026-08-27.md
python3 scripts/check_quranlab_word_alignment.py <quran-g2p>
/home/ubuntu/tools/gradle-8.10.2/bin/gradle :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest --no-daemon
git diff --check
```

الاختبارات الآن 641 `@Test` في 132 ملفاً اختبارياً (131 ملفاً فيها `@Test`؛ `WordReferenceFixtures.kt` ملف مساعد بلا اختبارات)، بما فيها متجهات Quran Lab: `EngineVectorsTest`، `FusionVectorsTest`، `FeedbackEngineTest`، `TakeWindowTest`، `TextMismatchTest`، `TrackerOnDeviceTest`). اختبار متجهات المحرّك يقرأ ملفات `engine-vectors` المُقيَّدة، لا الشبكة. `check_quranlab_word_alignment.py` يحتاج ملف quran-g2p خارجياً؛ ليس جزءاً من البناء الافتراضي.

بعد البناء يجب استعمال `aapt dump permissions` و`unzip -l` للتحقق من: Online يحتوي `INTERNET` و`RECORD_AUDIO` ولا يحتوي M4A أو MP3 أو model أو Sherpa؛ Offline يحتوي `INTERNET` و`RECORD_AUDIO` ويحتوي 6236 M4A، ولا يحتوي MP3 أو model أو Sherpa أو ONNX. في هذه الجولة: Online هو 23,415,576 bytes وSHA-256 `d39c19f778ef6135591b4d3ee390e58f6b67e6137defc09466c11966181aab5e`، وOffline هو 1,300,252,702 bytes وSHA-256 `94aa4c3432a62f6191f3f5ac97637c1b12f9e0e8bdb9dd39c084e788e88df88c`. يجب حفظ SHA-256 وحجم APK بعد البناء النهائي فقط. الأرقام أعلاه من قبل 1.0.75 (الإصدار 1.0.12/العقد السابق) ولم تُعِد قياسها بعد إضافة Quran Lab؛ لا تُستخدم كحالة 1.0.75.

## 11. ما هو مثبت وما هو مؤجل

| الحالة | النطاق | الدليل |
|---|---|---|
| مثبت | source compile/unit tests Online | نجح في جولة 1.0.75 السابقة؛ لم يُعيد تشغيله في هذه الجولة (docs-only) |
| مثبت | source compile/unit tests Offline | نجح في جولة 1.0.75 السابقة؛ لم يُعيد تشغيله هنا |
| مثبت | كود Quran Lab وواجهته ومساراته (Heard/Mismatch/Findings) | اختبارات `data/quranlab/*` + `BoundaryFlowTest`/`CorrectionAudioTest` (JVM) |
| مثبت | متجهات المحرّك (نموذجان) | `EngineVectorsTest` و`FusionVectorsTest`؛ ملفات `engine-vectors/` بSHA256 مُدقَّق |
| مثبت في CI | فلب `offline`: وحدات + APK debug/release، وتحقق من خلونه بلا صوت ومع NPL-1.3/CREDITS | `.github/workflows/build.yml` job `offline-apk` — https://github.com/ysrg2003/tarteelak/actions/runs/53271024263 (all jobs green; offline debug APK 30,976,627 bytes / SHA-256 `81ddecc220d04eda8b59f07f57acc64469ebf03839d37a768d222ae697e80db0`; online release 10,627,711 bytes / SHA-256 `62846597703299114d3fd5f782d26707342a9ff353e3aa5bb07baaf41de989f3`) |
| مثبت (كود) | ربط تحديثات المحرّك في `QuranViewModel` | التعليق القديم صُحّح؛ الـ handlers تُستدعى فعلاً (1329-1408) — https://github.com/ysrg2003/tarteelak/actions/runs/53271024263 (all jobs green; offline debug APK 30,976,627 bytes / SHA-256 `81ddecc220d04eda8b59f07f57acc64469ebf03839d37a768d222ae697e80db0`; online release 10,627,711 bytes / SHA-256 `62846597703299114d3fd5f782d26707342a9ff353e3aa5bb07baaf41de989f3`) |
| غير مُفعَّل | ظهور الحكم المحكَّم/تصحيحه | `FindingGate.FINDINGS_TO_PAGE = false` (قرار المالك) — الكود يُنفّذ والعرض معطّل |
| مثبت | 6236 audio containers present/probed | `HUSARY_AUDIO_BOUNDARY_AUDIT_2026-08-27.*` |
| مثبت | full-file reader starts at zero in source | `QuranViewModel` و`TimingWordMapperTest` |
| مثبت | omitted middle basmala word barrier | `OpeningBasmalaProgressTrackerTest` |
| مثبت | legal warning/internal-only wording | `app/src/main/assets/third_party_licenses/NOTICE.md` و`docs/source-lock.md` |
| deferred | ADB/hardware Online basmala and full-ayah test | لا يوجد جهاز ظاهر في هذه الجولة |
| verified (release device run) | Offline voice flow على هاتف متوافق مع Internet متاح لـSpeechRecognizer وتشغيل M4A محلي | release device run: model download/engine works; `/v1/setup/check` registered ok/verified true; sdk 4.1.2 current |
| deferred | full linguistic listening/ASR audit of all 6236 files | metadata audit + two controlled samples فقط |
| مثبت سابقاً (قبل 1.0.75) | final APK permissions/content/size/SHA | `docs/VERIFICATION_MATRIX.md` و`docs/RELEASE_NOTES_2026-08-27.md`؛ Online 23,415,576 bytes وOffline 1,300,252,702 bytes |
| مثبت سابقاً | Git object audit ورفع المرشح السابق | `docs/GIT_OBJECT_AUDIT_2026-08-27.md` وGitHub Release؛ بعد commit الجديد يجب إعادة الفحص قبل push |

## 12. بروتوكول agent قبل التعديل

ابدأ بقراءة هذا الملف و`README.md` و`docs/source-lock.md` و`docs/VERIFICATION_MATRIX.md`. ابحث عن الاستدعاءات والاختبارات قبل تعديل contract. لا تغيّر `line.text` أو Word canonical. لا تخلط standalone basmala مع ayah list. لا تستبدل الحصري أو QUL لتجميل نتيجة. لا تغيّر SpeechRecognizer extras/lifecycle إلا مع دليل regression معزول. كل تعديل يجب أن يضيف أو يربط اختباراً، ثم يشغل variantين، ثم يحدّث مصفوفة verified/deferred. أي ادعاء بسلامة جهاز أو صوت حي أو ADB يجب أن يستند إلى سجل فعلي لا إلى build ناجح.

قبل تعديل Quran Lab: اقرأ `data/quranlab/*` و`QuranViewModel` (مسار `Heard`/`Mismatch`/`Findings`) و`FindingGate` أولاً. لا تُدخل نصاً مستحدثاً من المحرّك (يُرجع مواضع فقط)، ولا تفتح جلسة ثانية على نفس النموذج (`SessionGuard`)، ولا تُفعّل `FINDINGS_TO_PAGE` أو افتراض المحرّك كافتراضي بcommit واحد؛ كل قرار منفصل مع اختباره. أي تغيير في واجهة الإعدادات أو في سلوك الاحتياط يجب أن يُثبت أن التطبيق يبقى قابلاً للتسميع بلا نموذج وبلا إنترنت.

## المراجع

[1]: https://github.com/ysrg2003/quran-memorization-online "مستودع التطبيق الخاص"
[2]: https://qul.tarteel.ai/resources/recitation/112 "Quranic Universal Library — recitation source"
[3]: https://github.com/GovarJabbar/Quran-PNG/tree/master "Quran-PNG external visual reference"
[4]: https://github.com/quran/quran.com-images/tree/master "quran.com-images external reference"
[5]: https://developer.android.com/reference/android/speech/SpeechRecognizer "Android SpeechRecognizer documentation"
