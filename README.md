# Quran Memorization Online / Offline

الموقع الرسمي للتطبيق: https://tarteelak-site.vercel.app/

## ما هذا المشروع؟

هذا تطبيق Android عربي لقراءة المصحف بالنص العثماني المحفوظ من ملف Word المرجعي، ولحفظ وتسميع الآيات مع تصحيح محافظ على ترتيب الكلمات. العرض لا يستخدم صور المصحف داخل APK؛ بل يعرض `line.text` من Word مع خط KFGQPC المضمّن في المشروع. توجد في Gradle نكهتان، `online` و`offline`. النسخة `offline` تعمل افتراضياً بمحرّك Quran Lab على الجهاز بعد تنزيل النموذج مرة واحدة (بلا إنترنت للتسميع بعد ذلك)، والنسخة `online` تستخدم Android `SpeechRecognizer`، ومحرّك Quran Lab اختياري فيها. النسخة المنشورة هي `online`، وإصدار المستودع الحالي 1.0.75 / versionCode 115، بلا صوت مضمَّن؛ حزمة البناء تستخدم `com.tarteelak`. أما `offline` فبناء حقيقي في المستودع: يحمل مفتاح Quran Lab من `local.properties` (git-ignored) أو secret الـ CI، ويشغّل المحرّك افتراضياً، ويصوغ النتائج من المحرّك بعد التلاوة، ويتصل بـ `reportRecited` بنطاق التلاوة. مجلد أصولها `app/src/offline/assets/quran/audio/` يحمل ملفَي manifest فقط، ولا توجد ملفات صوت مصدرية في المستودع؛ فالتسميع يعتمد على صوت المتعلم، وليس على صوت مصحف مضمّن.

> **مهم:** التطبيق مجاني، ولا يُباع، وبلا إعلانات. بيان التراخيص الكامل لما هو مضمَّن وما يُطلب من الشبكة في [`app/src/main/assets/third_party_licenses/CREDITS.md`](app/src/main/assets/third_party_licenses/CREDITS.md)، ونسخة عامة منه: https://tarteelak-site.vercel.app/licences.html . لا تُضمَّن أي بيانات توقيت من QUL أو Tarteel. ولا توجد موافقة مكتوبة من مجمع الملك فهد لخط KFGQPC أو لنص المصحف: يُعتمد على نص الرخصة داخل ملف الخط، وعلى أن التطبيق مجاني ولا يُباع.

الملفات الخارجية في هذا المستودع، ومصدر كل واحد منها وشروطه وما إذا كانت لدينا موافقة مكتوبة: [docs/THIRD_PARTY_FILES.md](docs/THIRD_PARTY_FILES.md).

ودليل كامل لتشغيل خادم محتوى خاص بك (التخطيط، مهمة المزامنة، جدول التحديث، ربط التطبيق به، ومفتاح الوصول): [docs/CONTENT_SERVER.md](docs/CONTENT_SERVER.md).

## التوثيق الهندسي

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): طبقات التطبيق والعلاقات بينها ودورة التسميع.
- [docs/CODE_REFERENCE.md](docs/CODE_REFERENCE.md): فهرس كل صنف ودالة ورقم سطرها.
- [docs/OFFLINE_QURANLAB_IMPLEMENTATION.md](docs/OFFLINE_QURANLAB_IMPLEMENTATION.md): دليل التنفيذ خطوة بخطوة — والكود المنفَّذ يتبع خطواته.
- [docs/OFFLINE_QURANLAB_SPEC.md](docs/OFFLINE_QURANLAB_SPEC.md): مواصفة المحرّك على الجهاز؛ الافتراضي المقترح فيها (على الجهاز) **لم يُقلَّب**، والافتراضي الفعلي نظامي.

## ماذا ستحقق في أول تشغيل؟

بعد بناء APK مناسب، ستظهر صفحات Word الأولى 1–5 سريعاً من preview، ثم يكتمل تحميل النص والتخطيط والتوقيتات في الخلفية. يمكنك فتح السورة، التنقل RTL، إخفاء النص للتسميع، تشغيل الآية/السورة، واستخدام البسملة الافتتاحية كجملة مستقلة. في المنشور (`online`) يحتاج صوت القراءة وSpeechRecognizer إلى الإنترنت. توثيق `offline` أدناه تاريخي: لا صوت مضمَّن في المستودع.

## المتطلبات

| المتطلب | Online | Offline |
|---|---|---|
| JDK | 17+؛ الاختبارات الأخيرة استُخدمت مع JDK 21 | نفسه |
| Android SDK | platform/build tools 35 | نفسه |
| جهاز Android | مطلوب للتجربة الحية، مع Internet للتعرف/الصوت | مطلوب للتجربة الحية؛ Internet للتعرف فقط، ولا يحتاج Internet لتشغيل الصوت المحلي |
| صلاحية runtime | `RECORD_AUDIO` للتسميع الصوتي؛ `INTERNET` معلنة لـSpeechRecognizer والصوت | `RECORD_AUDIO` للتسميع الصوتي؛ `INTERNET` معلنة لـSpeechRecognizer فقط |
| حجم الأصول | صغير: لا صوت مضمَّن | لا صوت مضمَّن في المستودع؛ التوثيق تاريخي |

## خريطة المشروع

| المسار | وظيفته |
|---|---|
| `app/src/main/assets/quran/word_reference_ayahs.json` | Word canonical: 6236 آية و77430 كلمة |
| `app/src/main/assets/quran/word_reference_layout.json` | تخطيط 604 صفحة و9048 سطراً |
| `app/src/main/assets/quran/word_reference_preview*.json` | preview للصفحات 1–5، وعددها 36 آية |
| `app/src/main/assets/quran/pronunciation_reference.json` | expected spoken tokens وmadd وربط الصوت |
| `app/src/main/assets/quran/quran-meta-data.xml` | metadata تنظيم السور والصفحات والأجزاء |
| `app/src/main/res/font/kfgqpc_hafs_uthmanic_script.ttf` | الخط المرئي المضمّن |
| `app/src/main/java/.../data/` | repository، matcher، trackers، sessions، audio player |
| `app/src/offline/assets/quran/audio/` | ملفا manifest فقط (`husary_manifest.json` و`husary_aac_manifest.json`)؛ لا ملفات صوت في المستودع |
| `scripts/` | توليد/تحقق Word وtiming وaudio manifests والتدقيق |
| `docs/` | provenance، حقوق، التقارير، matrix، release notes |
| `app/src/main/java/.../data/quranlab/` | محرّك Quran Lab على الجهاز (ModelManager، Session، TakeWindow، FeedbackEngine، PhonemeFollower) |
| `CLAUDE.md` / `AI_CONTEXT.md` | سياق الـagent و`/init` |
| `AI_CONTEXT.md` | السياق الهندسي الكامل للـagent/maintainer |

## البناء

دليل كامل للبناء والتوقيع ومتغيّرات البيئة والمفاتيح وما هو اختياري منها، مع ما يحدث عند غياب مفتاح المحتوى: [docs/BUILD-AND-SETUP.md](docs/BUILD-AND-SETUP.md).

كيف أُصلح صوت الكلمات التي عليها علامة وقف: المشكلة، والسبب في الـ API، والإصلاح على مرحلتين، والتحقق، وما بقي مفتوحًا: [docs/WAQF-WORD-AUDIO.md](docs/WAQF-WORD-AUDIO.md).

نفّذ من جذر المستودع. إذا كان المسار مختلفاً على Windows، استبدل قيمة `JAVA_HOME` و`ANDROID_SDK_ROOT` بمساري JDK وSDK لديك.

### Online

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_SDK_ROOT=/home/ubuntu/tools/android-sdk
/home/ubuntu/tools/gradle-8.10.2/bin/gradle :app:assembleOnlineDebug --no-daemon
```

المخرج المتوقع:

```text
app/build/outputs/apk/online/debug/app-online-debug.apk
BUILD SUCCESSFUL
```

### Offline

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_SDK_ROOT=/home/ubuntu/tools/android-sdk
/home/ubuntu/tools/gradle-8.10.2/bin/gradle :app:assembleOfflineDebug --no-daemon
```

هذا القسم تاريخي. المستودع لا يحمل ملفات صوت، و`app/src/offline/assets/quran/audio/` فيه ملفا manifest فقط. المنشور هو `online`. ولا يحتاج أي بناء إلى Sherpa أو FastConformer أو model.

إذا ظهر `SDK location not found`، تحقق من `ANDROID_SDK_ROOT` ووجود `platforms/android-35`. إذا ظهر خطأ `javac`، استخدم JDK كاملاً لا JRE. إذا ظهر نقص M4A في Offline، شغّل validators قبل إعادة البناء ولا تنشئ ملفات placeholder.

## Quran Lab: التسميع على الجهاز

Quran Lab محرّك تسميع على الجهاز (SDK `ai.quranlab:tajweedformer:4.1.2`) يُستدعى اختيارياً من إعدادات التطبيق ← «محرّك التسميع». الافتراضي ما زال التعرف الصوتي للنظام، ولا يمكن استخدامه في فلب `offline` (لا مفتاح فيه).

- **التحميل:** نموذج يُنزَّل مرة واحدة (نحو 56 ميجابايت بحسب المواصفة) مع موافقة صريحة؛ على بيانات هاتف يطلب التطبيق موافقة قبل البدء. بعد نجاحه يعمل التسميع بلا إنترنت.
- **الاحتياط:** إذا لم يُنزَّل النموذج أو فشل أو كان الجهاز غير مدعوم، يعود التطبيق تلقائياً إلى `SpeechRecognizer` ويبقى التسميع عملياً. لا تُترك الصفحة ولا الجلسة بلا مدخّل.
- **ما يفعله:** يحوّل الصوت إلى مواضع كلمات (لا نص مستحدث)، ويعيد المحاذاة عند الحدود والسحب الصوتي، ويقارن بالآية المتوقعة عبر متجهات مُدقَّقة. يدمج بيانات التجويد/المدود من المرجع (madd، التضعيف، القلقه) في المحرّك.
- **ما لا يظهره هذا البناء:** طبقة الحكم المحكَّم مُغذّاة ولكنها معطّلة عن العرض والتصحيح عبر `FindingGate.FINDINGS_TO_PAGE = false` (قرار المالك). لذلك يظل ما يراه المستخدم هو الكلمات التي سمعها التطبيق فقط، بلا تلوين أو تصحيح آلي من المحرّك. المحرّك واختباراته وتنفيذه موجودان؛ إعادة التفعيل بcommit منفصل مع اختبارات جهاز.
- **وضع تجريبي:** «تنبيه فوري» (حكم بعد كل كلمة) موجود لكنه يُترك مغلقاً لأنه ينتج إنذارات كاذبة على التلاوة الصحيحة.

التنفيذ والخطوات: [docs/OFFLINE_QURANLAB_IMPLEMENTATION.md](docs/OFFLINE_QURANLAB_IMPLEMENTATION.md) والمواصفة: [docs/OFFLINE_QURANLAB_SPEC.md](docs/OFFLINE_QURANLAB_SPEC.md). حالة الكود والاختبارات: `AI_CONTEXT.md` §5.3.

## السلوك المهم في التسميع

`RecognitionUpdate.value` هو النص التراكمي الخام القادم من Android SpeechRecognizer، و`providerText` أحدث candidate خام للعرض؛ لا يُستبدل observed بنص Word قبل الحكم. في وضع الكتابة (كود فقط، بلا شاشة في البناء الحالي) يصنع التطبيق نتيجة نهائية من النص الذي أدخله المستخدم ويمررها إلى نفس مسار المقارنة مع تفعيل قبول الرسم القرآني المطبّع، ولذلك تكون `الرحمن` و`الرحمان` صحيحتين للكلمة `ٱلرَّحۡمَٰنِ`. في وضع الصوت يبقى observed الخام مقابل مرجع النطق الصارم. المطابقة موضعية: إذا حُذفت كلمة وسطية، تكون الكلمة المفقودة `MISSING` وتبقى الكلمات التالية `UNCERTAIN` حتى التصحيح، ولا تنتقل الجلسة إلى آية لاحقة قبل إزالة barrier. الأخطاء تحفظ محلياً في `LocalRecitationErrorStore`.

البسملة الافتتاحية مستقلة في جميع السور التي تحتاجها، ولا تُضاف إلى `allAyahs`. الفاتحة لها صفها القرآني الخاص، والتوبة لا تُفتتح ببسملة مستقلة. ينطبق ذلك على الصوت والكتابة؛ `OpeningBasmalaProgressTrackerTest` يثبت أن `بسم الله الرحيم` لا يجعل `الرحيم` صحيحة عند حذف `الرحمان`.

عند تشغيل آية كاملة يبدأ المشغل من offset صفر، لا من أول cue للتوقيت؛ هذا يمنع قص بداية الآية عندما يبدأ أول cue متأخراً. التوقيتات تأتي من مقاطع Quran Foundation للتلاوة المختارة (`WordTimingRepository`)، وتُحفظ مع الصوت المنزَّل، ولا تُضمَّن في التطبيق. تصحيح كلمة منفردة يبقى مقيداً بنافذة التوقيت وبـgap-aware padding لا يتجاوز 120ms داخل الصمت. وإذا كان cue الأول أو الأخير قصيراً جداً وتفصله فجوة كبيرة عن جاره، يستخدم `TimingWordMapper` نافذة تقديرية آمنة من حدود الجار بدلاً من تشغيل صمت أو tail قصير. مدة `MediaPlayer` الفعلية تقيد النهاية إذا اختلفت مدة الملف الصوتي قليلاً عن cue integer. هذا تحسين آلي محدود وليس إثباتاً لاستماع بشري لكل الكلمات.

### ما يراه التسميع اليوم

مسار `SpeechRecognizer` (الافتراضي) يقارن الكلمات وترتيبها فقط، ولا يراعي التجويد ولا المدود: مدّ أطول أو أقصر من اللازم لا يُعدّ خطأً ولا يصدر التطبيق حكماً تجويدياً. مسار Quran Lab يملك بيانات التجويد/المدود، لكن في هذا البناء طبقة العرض والتصحيح معطّلة (`FindingGate`)، فلا يظهر للمستخدم حكم تجويد حتى الآن. أي ادعاء بأن التطبيق «يصحّح التجويد» يبقى غير صحيح لهذا البناء.

### وضع التسميع بالكتابة

> **غير متاح في البناء الحالي.** لهذا الوضع بطاقة واحدة فقط هي `RecitationCard` داخل `ReaderScreen`، و`ReaderScreen` لا يُركَّب منذ a477e3d (v20، القارئ بملء الشاشة) لأن التبويب 4 يفتح `ImmersiveReader` دائماً. الكود ما زال مدمجاً في الـAPK، لكن لا شاشة تصل إليه، ولا توجد في `ImmersiveReader` أي أداة إدخال بالكتابة. الوصف التالي يشرح سلوك الكود لا سلوكاً يمكن للمستخدم الوصول إليه، وأُزيلت جملة الإعدادات التي كانت تدّعي غير ذلك في 1.0.11 (commit 929e0a3، ونسخته المدمجة في البناء المنشور cc9507b). لإعادة الميزة يلزم بناء إدخال بالكتابة داخل `ImmersiveReader`، لا إعادة الجملة.

اختر «بالكتابة» داخل بطاقة «حفظ وتسميع القرآن» في تبويب الحفظ أو القراءة. اضغط «ابدأ التسميع» لتهيئة الموضع من دون طلب الميكروفون، ثم اكتب كلمة أو عدة كلمات أو آية واضغط «إرسال النص للتحقق». يستخدم التطبيق نفس `RecitationProgressTracker` المستخدم للصوت، ولذلك لا يسمح بالتخطي أو فتح آية لاحقة، ويحافظ على barrier والتصحيح وسجل الأخطاء. يمكن تبديل الوضع إلى «بالصوت» في أي وقت؛ عندها يطلب التطبيق `RECORD_AUDIO` ويستخدم Android SpeechRecognizer.

## التحقق من المصدر والأصول

> أوامر الصوت وM4A في هذا القسم تاريخية: لا ملفات صوت في المستودع. أوامر التحقق من النص والتخطيط ومرجع النطق هي المستخدمة.

نفّذ من جذر المشروع:

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export ANDROID_SDK_ROOT=/home/ubuntu/tools/android-sdk
/home/ubuntu/tools/gradle-8.10.2/bin/gradle :app:testOnlineDebugUnitTest :app:testOfflineDebugUnitTest --no-daemon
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
git diff --check
```

التدقيق الأخير فحص 6236 container وtiming rows. أثبت وجود 6236 MP3 و6236 M4A ونجاح `ffprobe` لكل ملف، لكنه وجد 228 صفاً تتجاوز فيها نهاية QUL مدة M4A و140 صفاً تتجاوز فيها مدة MP3، إضافة إلى 114 آية يبدأ أول cue فيها بعد 1000ms. هذه مخالفات metadata/حدود لا تثبت وحدها نقص النطق. فحص ASR محدود لـ`001001.mp3` و`002015.mp3` موثق في `docs/HUSARY_AUDIO_SAMPLE_ASR_2026-08-27.md`؛ لم يُستمع إلى كل الآيات.

## فحص APK والصلاحيات

```bash
AAPT=/home/ubuntu/tools/android-sdk/build-tools/35.0.0/aapt
$AAPT dump permissions app/build/outputs/apk/online/debug/app-online-debug.apk
unzip -l app/build/outputs/apk/online/debug/app-online-debug.apk | grep -E 'm4a|mp3|fastconformer|sherpa|libonnxruntime' || true
$AAPT dump permissions app/build/outputs/apk/offline/debug/app-offline-debug.apk
unzip -l app/build/outputs/apk/offline/debug/app-offline-debug.apk | grep -E 'm4a|mp3|fastconformer|sherpa|third_party_licenses'
```

المنشور (`online`) المتوقع أن يحتوي `INTERNET` و`RECORD_AUDIO` وألا يحتوي M4A أو MP3 أو model أو Sherpa. أما سطور `offline` أعلاه فتاريخية: المستودع لا يحمل ملفات صوت. لا تسجل SHA أو الحجم في Release Notes إلا بعد final assemble ناجح.

## Git ونقطة quran V1

النقطة المحلية المطلوبة محفوظة باسم tag annotated `quran-v1` على commit `1c7d2dd` برسالة `quran V1 snapshot before audio boundary fixes`. لا تُعدّل هذا tag ولا تدفعه قبل فحص reachable objects؛ الصوت ignored ولا يجوز أن يكون في Git history.

```bash
git status --short
git log -3 --oneline --decorate
git show --stat quran-v1
git ls-tree -r --name-only quran-v1 | grep 'husary_aac/.*\.m4a' || true
git rev-list --objects --all > /tmp/quran-reachable-objects.txt
```

إذا ظهر blob صوتي ضخم في refs القابلة للدفع، أوقف الرفع وأعد بناء history نظيفاً من `origin/main`. لا تضع token أو credential في الملفات.

## الحقوق والخصوصية

البيان الكامل والحديث: [`app/src/main/assets/third_party_licenses/CREDITS.md`](app/src/main/assets/third_party_licenses/CREDITS.md) و[`NOTICE.md`](app/src/main/assets/third_party_licenses/NOTICE.md)، ونسخة عامة على https://tarteelak-site.vercel.app/licences.html . ومجلد `third_party_notices/` في جذر المستودع سجل بحث قديم، حُدّث في 6 ديسمبر 2026 ليطابق البناء المنشور.

- الشيفرة: MIT (انظر `LICENSE`).
- نص المصحف وخط KFGQPC: لمجمع الملك فهد لطباعة المصحف الشريف، يُستخدمان دون تعديل، ولا توجد موافقة مكتوبة من المجمع؛ يُعتمد على نص الرخصة داخل ملف الخط وعلى أن التطبيق مجاني ولا يُباع.
- بيانات القرآن والتلاوات والتفسير: Quran Foundation وفق شروط المطورين. التطبيق لا يستضيف الصوت ولا يعيد توزيعه.
- توقيتات الكلمات في مرجع النطق: من quran-align لصاحبه Collin Fair، برخصة CC BY 4.0، مع إعادة ربط المقاطع بكلمات التطبيق وتسوية ست آيات (2:181، 8:6، 13:37، 15:7، 27:20، 36:22). لا كود من quran-align في التطبيق، بيانات التوقيت فقط.
- توقيتات الحصري: من مقاطع Quran Foundation للتلاوة 6، تُقرأ عند التشغيل. ولا تُضمَّن أي بيانات توقيت من QUL أو Tarteel.
- بيانات السور والأجزاء والصفحات (`app/src/main/assets/quran/quran-meta-data.xml`) من مشروع Tanzil، برخصة المشاع الإبداعي بالنسب 3.0 (CC BY 3.0)، والمصدر وشروطه: [tanzil.net](https://tanzil.net) — [شروط الاستخدام](https://tanzil.net/download). الملف يُستخدم كما هو دون تغيير.
- التعرف على الصوت: خدمة التعرف الخاصة بنظام أندرويد، وسياسة مزوّدها تنطبق على الصوت؛ لا نموذج مضمَّن.
- المكتبات المحزومة: Apache 2.0، باستثناء `ai.quranlab:tajweedformer:4.1.2` (محرّك Quran Lab) التي هي Quran-Lab No-Profit License 1.3 (NPL-1.3)؛ النص في `NPL-1.3.txt` والشكر في `CREDITS.md`.

## صدقة جارية

هَذَا التَّطْبِيقُ صَدَقَةٌ جَارِيَةٌ عَنِّي وَعَنْ أَبِي وَأُمِّي، وَمَا أَصَبْتُ بِهِ فِيهِ فَمِنَ اللَّهِ، وَمَا أَخْطَأْتُ بِهِ فَمِنْ نَفْسِي وَمِنَ الشَّيْطَانِ.

عَنْ أَبِي هُرَيْرَةَ رَضِيَ اللَّهُ عَنْهُ أَنَّ رَسُولَ اللَّهِ ﷺ قَالَ: «إِذَا مَاتَ الْإِنْسَانُ انْقَطَعَ عَنْهُ عَمَلُهُ إِلَّا مِنْ ثَلَاثَةٍ: إِلَّا مِنْ صَدَقَةٍ جَارِيَةٍ، أَوْ عِلْمٍ يُنْتَفَعُ بِهِ، أَوْ وَلَدٍ صَالِحٍ يَدْعُو لَهُ». رَوَاهُ مُسْلِمٌ (١٦٣١).

وَلَا تَنْسَوْنَا مِنْ صَالِحِ دُعَائِكُمْ.

شيفرة التطبيق كاملة مفتوحة المصدر: ليتعلم منها من شاء، ويصلح فيها من وجد خللًا، ويكمل المسيرة بعدي إن توقفت، فلا يتوقف التطبيق بتوقف صاحبه.

المستودع: https://github.com/ysrg2003/tarteelak ، والموقع: https://tarteelak-site.vercel.app/

## الحالة المثبتة والمؤجلة

| الحالة | الدليل |
|---|---|
| compile/unit tests للـOnline | نجحت `:app:testOnlineDebugUnitTest` بعد عقد الكتابة النهائي |
| compile/unit tests للـOffline | نجحت `:app:testOfflineDebugUnitTest` بعد عقد الكتابة النهائي |
| وضع الكتابة يستخدم نفس tracker والحاجز | `RecitationProgressTrackerTest` و`typedRecitationContractKeepsLaterWordsAndAyahUncertainAfterSkip` |
| tracker يمنع تخطي كلمة وسط البسملة | `OpeningBasmalaProgressTrackerTest` |
| whole-ayah يبدأ من صفر في المصدر | `TimingWordMapperTest` وqueue في `QuranViewModel` |
| تدقيق كل containers/timing | `docs/HUSARY_AUDIO_BOUNDARY_AUDIT_2026-08-27.*` |
| ADB/اختبار ميكروفون/MediaPlayer حي | مؤجل؛ لا يُدّعى نجاحه |
| SpeechRecognizer في Offline مع الشبكة متاحة | مؤجل؛ لا يوجد هاتف في هذه الجولة |
| final APK hashes/size/permissions (قِياس قبل 1.0.75) | مثبت سابقاً؛ Online `23,415,576` bytes وOffline `1,300,252,702` bytes؛ التفاصيل في `docs/APK_CONTENT_AUDIT_2026-08-27.md`. لم يُعِد بناء 1.0.75 في هذه الجولة، فلا أرقام جديدة |
| CI يبني ويشغّل `offline` (وحدات + debug/release) ويتحقق من خلونه بلا صوت ومع NPL-1.3/CREDITS | job `offline-apk` في `.github/workflows/build.yml` — [CI run 53271024263](https://github.com/ysrg2003/tarteelak/actions/runs/53271024263) (all jobs green; offline debug APK 30,976,627 bytes / SHA-256 `81ddecc220d04eda8b59f07f57acc64469ebf03839d37a768d222ae697e80db0`) |
| رخصة Quran Lab SDK (NPL-1.3) مضمّنة ومُعلنة في CREDITS/NOTICE/THIRD_PARTY_FILES | ملفات `NPL-1.3.txt` + الأقسام أعلاه |
| كود Quran Lab + اختباراته (JVM) | مُضاف في 1.0.75 (`52e6d1a8`)؛ `data/quranlab/*` و`BoundaryFlowTest`/… — بُني واختبر في CI؛ تشغيل release على جهاز (النموذج/المحرك/التسجيل) |
| GitHub push وRelease للإصلاح التصحيحي | تم النشر على [quran-v1-writing-mode-fix](https://github.com/ysrg2003/quran-memorization-online/releases/tag/quran-v1-writing-mode-fix) كـprerelease؛ لا يستبدل `quran-v1` أو `quran-v1-postfix` أو `quran-v1-writing-mode`. هذه الحالة تاريخية؛ حالة التراخيص الحالية في `CREDITS.md` |

## مراجع

[1]: https://qul.tarteel.ai/resources/recitation/112 "QUL Husary recitation source (مرجع تاريخي؛ لا تُضمَّن بيانات توقيت QUL في التطبيق)"
[2]: https://developer.android.com/reference/android/speech/SpeechRecognizer "Android SpeechRecognizer"
[3]: https://github.com/GovarJabbar/Quran-PNG/tree/master "Quran-PNG external reference"
[4]: https://github.com/quran/quran.com-images/tree/master "quran.com-images external reference"


## إعداد Quran Lab على الجهاز (offline)

- المفتاح: `QURANLAB_KEY` في `local.properties` (git-ignored) أو secret `QURANLAB_KEY` في GitHub Actions؛ يُقرأ في `app/build.gradle.kts` إلى `BuildConfig.QURANLAB_KEY`، ولا يُلتزم في المستودع. المفتاح مسجّل على حزمة `com.tarteelak.offline` فقط.
- الافتراضي: النسخة `offline` تبدأ بمحرّك Quran Lab على الجهاز (`ONDEVICE_ENGINE_DEFAULT=true`)، وتنزّل النموذج (حوالي 55.5 MB) عند أول تشغيل، ثم تعمل بلا إنترنت. النسخة `online` بلا مفتاح وبافتراض system speech.
- النتائج: `QuranLabSession` يشغّل المحرّك المُوثّق بعد نهاية التلاوة (`FeedbackEngine`/vectors في `app/src/test/resources/engine-vectors`)، ويُرسل النتائج للصفحة، ويتصل بـ `reportRecited` بنطاق التلاوة. أظهر التطبيق عدّاً/تصحيحاً، لا أسماء فئات المحرّك.
- المشاركة: لا يوجد `sharing.setOn(false)`؛ الـ SDK يطرح على كل متعلم اختيار مشاركة تسجيله، والاختيار له.
- التشخيص: في build debug فقط، ابدأ النشاط بـ `--ez quranlab_sample true` ليُشغّل أول sample clip ويكتب النص النهائي و`client.diagnose()` تحت وسم `QuranLab`.
- البناء/CI: job `offline-apk` يبني ويشترك النسخة debug/release ويشغّل الاختبارات ويعرض بصمة توقيع release من `signingReport`. التوقيع المسجّل في مفتاح Quran Lab هو صحة release CI.
- التشغيل الفعلي: شُغّل على جهاز بـ release `offline`؛ النموذج نزّل (~55.5 MB) والمحرّك شغّل؛ `/v1/setup/check` registered ok (`android:com.tarteelak.offline`) و`verified: true`، وSDK 4.1.2 حالي. التطبيق مش منشور على سوق بعد.
