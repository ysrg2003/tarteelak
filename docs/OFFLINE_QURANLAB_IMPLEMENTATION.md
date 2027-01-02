# دليل التنفيذ: وضع الأوفلاين (Quran Lab) خطوة بخطوة

المرجع النظري: [OFFLINE_QURANLAB_SPEC.md](OFFLINE_QURANLAB_SPEC.md). هذا الملف يقول ماذا تكتب وأين وبأي ترتيب.

## حالة الكود (حدّثتها 2027-01-02)

| الجزء | الحالة الآن |
|---|---|
| `data/quranlab/` (الوحدات، المتابع، محرّك الحكم، قارئ المعايرة) + دوال المتتبّع | **مكتوب ومُدمج** في `QuranViewModel`؛ `Heard`/`Mismatch`/`Findings` تُستقبل وتُطبَّق (مع قناة العرض المعطّلة) |
| الاعتماد `ai.quranlab:tajweedformer:4.1.2` | مُضاف في `app/build.gradle.kts`، ومفتاحه `BuildConfig.QURANLAB_KEY` (فلب `online` فقط) |
| متجهات المحرّك | **مُختبرة**: `EngineVectorsTest`/`FusionVectorsTest` تقرأ `app/src/test/resources/engine-vectors/` (نموذجان: 89+109 حالة، 29 حالة live لكل نموذج) |
| طبقة العرض/التصحيح | **موجودة وموصولة**: `FindingGate.FINDINGS_TO_PAGE = true`، و`QuranLabSession` يشغّل المحرّك بعد نهاية التلاوة ويرسل `Findings`، و`reportRecited` بنطاق التلاوة. العرض عدّاد/تصحيح عبر `FindingPolicy` (لا أسماء فئات) |
| الافتراضي | `SYSTEM_SPEECH`؛ المواصفة اقترح «على الجهاز» ولم يُقلَّب |
| بناء جهاز/تشغيل حقيقي | **لم يُنجز** في هذه الجولة (docs-only)؛ اختبارات JVM فقط، ولا يثبت ذلك تشغيل SDK على جهاز |

هذا الدليل يبقى مرجع خطوة بخطوة؛ الخطوات 1-9 أدناه تصف ما كُتب، والخطوات 10-11 قائمة ما يفتحه لاحقاً (البسملة، الوقف، التخطي، القلقلة/الشدّة كاختيارات، والاعتماد الافتراضي).

## قبل البدء

1. وافق على النقاط D1 إلى D6 في المواصفة (أهمها: طلب مشاركة التسجيلات، والإحصاءات الدائمة).
2. من sdk.quranlab.ai: مفتاح تطوير ومفتاح إنتاج لـ `com.tarteelak`، وسجّل بصمة SHA-256 لشهادة التوقيع.
3. أنشئ فرعًا: `git checkout -b feature/quranlab`.

## الخطوة 1: Gradle والمفتاح

`app/build.gradle.kts`:

```kotlin
android {
    defaultConfig {
        buildConfigField("String", "QURANLAB_KEY", "\"${System.getenv("QURANLAB_KEY") ?: ""}\"")
    }
    buildTypes {
        release { ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") } }
    }
}
dependencies {
    implementation("ai.quranlab:tajweedformer:4.1.2")
    implementation("ai.quranlab:tajweedformer-compose:4.1.2")
}
```

محليًا: `export QURANLAB_KEY=qlk_v1_...` (مفتاح التطوير). في GitHub Actions أضف السر ثم في خطوة البناء:

```yaml
env:
  QURANLAB_KEY: ${{ secrets.QURANLAB_KEY }}
```

**تحقّق:** `./gradlew :app:assembleOnlineDebug` ينجح، وقارن حجم APK قبل وبعد.

## الخطوة 2: المنطق الأساسي (موجود)

| الملف | وظيفته |
|---|---|
| `AyahUnits.kt` | وحدات الآية المتوقعة وربطها بكلمات التطبيق (يدمج الحروف المقطعة) |
| `PhonemeFollower.kt` | يكشف الكلمات المسموعة فقط، ولا يحكم بالخطأ |
| `FeedbackEngine.kt` | CTC وبدائل الأصوات وأزمنة المدود |
| `CalibrationJson.kt` | العتبات من `model.calibration.json` |
| `RecitationProgressTracker` | `acceptHeard` و`applyFinding` و`currentResult` |

المحرّك يغطي الآن `words()` (قراءة الكلمة)، `madd()`، والبدائل عبر `SiteClass` (بما فيها القلقه/التضعيف)؛ والرصد/العرض/ربط التصحيح موصول الآن عبر `QuranLabSession` و`FindingGate` (على) و`FindingPolicy`. الباقي: تجربة الجهاز/live check وربط نطاق `reportRecited` في التشغيل الفعلي.

**تحقّق:** `./gradlew :app:testOnlineDebugUnitTest`

## الخطوة 3: إدارة النموذج — `data/quranlab/ModelManager.kt`

```kotlin
package com.example.quranoffline.data.quranlab

import ai.quranlab.tajweedformer.*
import android.content.Context
import android.net.ConnectivityManager
import com.example.quranoffline.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface ModelState {
    data object Unsupported : ModelState
    data object Absent : ModelState
    data object AwaitingConsent : ModelState
    data class Downloading(val done: Long, val total: Long) : ModelState
    data class Ready(val model: TajweedModel) : ModelState
    data class Failed(val code: String, val needs: String?) : ModelState
}

/** عميل واحد لكل عملية: إنشاء ثانٍ يعطي client_exists. */
object ModelManager {
    private var client: TajweedClient? = null
    private val lock = Mutex()
    private val _state = MutableStateFlow<ModelState>(ModelState.Absent)
    val state = _state.asStateFlow()

    fun client(context: Context): TajweedClient? {
        if (BuildConfig.QURANLAB_KEY.isBlank()) return null
        return client ?: synchronized(this) {
            client ?: TajweedClient(context.applicationContext, BuildConfig.QURANLAB_KEY).also { client = it }
        }
    }

    // ملاحظة على نقطة الدخول: `TajweedClient(context, key)` أعلاه هي دالة مصنع عليا (top-level)، وليست البانية
    // (constructor) الخاصة بالفئة `TajweedClient`؛ البانيتان في الفئة نفسها وفي `TajweedClients` داخليتان
    // (internal) ولا تُستدعيان من التطبيق. الاستدعاء من Kotlin يبدو كأنه بانية، ولذلك يُقرأ خطأً كأنه كذلك.
    // كذلك `TajweedSharing.isOn/setOn` هي بوابة التطبيق المضيف لطلب المشاركة، و`TajweedAnalytics` لا يوفّر سوى
    // `reportChecks`، و`Telemetry.setEnabled` غير متاح إلا عبر وصول داخلي: لا مفتاح عام لتعطيل القياس.

    private fun onDisk(c: TajweedClient) = (c.storage["models"] as? List<*>).orEmpty().isNotEmpty()

    /** allowMetered = true فقط بعد موافقة المستخدم الصريحة. */
    suspend fun prepare(context: Context, allowMetered: Boolean = false) = lock.withLock {
        if (_state.value is ModelState.Ready) return@withLock
        try {
            val c = client(context) ?: run { _state.value = ModelState.Unsupported; return@withLock }
            if (!onDisk(c)) {
                val network = context.getSystemService(ConnectivityManager::class.java)
                if (network.isActiveNetworkMetered && !allowMetered) {
                    _state.value = ModelState.AwaitingConsent; return@withLock
                }
                c.prefetch { done, total -> _state.value = ModelState.Downloading(done, total) }
            }
            val model = c.model()
            model.reference?.fetch()
            _state.value = ModelState.Ready(model)
        } catch (e: TajweedError) {
            _state.value = ModelState.Failed(e.code, e.errorCause?.needs)
        }
    }

    suspend fun remove(context: Context) = lock.withLock {
        client(context)?.removeModels()
        _state.value = ModelState.Absent
    }
}
```

ملاحظة: إذا كانت الشبكة غير موجودة فإن `isActiveNetworkMetered` يعيد `true`، فيظهر طلب الموافقة؛ اعرض حينها «يلزم اتصال».

## الخطوة 4: المرجع — `data/quranlab/ReferenceAdapter.kt`

```kotlin
package com.example.quranoffline.data.quranlab

import ai.quranlab.tajweedformer.*
import com.example.quranoffline.data.QuranAyah
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReferenceAdapter(private val reference: TajweedReference) {
    suspend fun units(ayah: QuranAyah): AyahUnits = withContext(Dispatchers.IO) {
        val madd = HashMap<Int, Madd>()
        val geminate = HashSet<Int>()
        reference.words(ayah.surah, ayah.ayah).forEach { w ->
            w.flags.forEachIndexed { i, f -> if (f.geminate) geminate += w.offset + i }
            w.madd.forEach { m ->
                // unit: فهرس داخل الآية مع احتساب فواصل الكلمات
                madd[m.unit] = Madd(MaddClass.valueOf(m.maddClass.name), m.accepted.toSet())
            }
        }
        AyahUnits.from(reference.units(ayah.surah, ayah.ayah), ayah.words.size, madd, geminate)
    }
}
```

## الخطوة 5: أنواع التحديث الجديدة — `RecognitionUpdate.kt`

أضف داخل الواجهة (مع `import com.example.quranoffline.data.quranlab.Finding`):

```kotlin
data class Heard(val ayahIndex: Int, val words: List<Int>) : RecognitionUpdate
data class Findings(val ayahIndex: Int, val items: List<Finding>) : RecognitionUpdate
```

## الخطوة 6: الجلسة — `data/quranlab/QuranLabSession.kt`

فكرتها: الميكروفون يملأ قناة غير محدودة، ومستهلك واحد يدفع الصوت للنموذج. عند السكوت ينهي المقطع ويفتح جلسة جديدة، فلا يضيع صوت لأنه ينتظر في القناة.

```kotlin
package com.example.quranoffline.data.quranlab

import ai.quranlab.tajweedformer.*
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.RecognitionUpdate
import com.example.quranoffline.data.SpeechEngine
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

class QuranLabSession(
    private val model: TajweedModel,
    private val ayahs: List<QuranAyah>,
    private val startAyah: () -> Int,
    private val experimental: () -> Boolean,
    private val onUpdate: (RecognitionUpdate) -> Unit,
) : SpeechEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    override fun start() {
        job = scope.launch {
            try { run() }
            catch (e: CancellationException) { throw e }
            catch (e: TajweedError) { emit(RecognitionUpdate.Failed(e.fix)) }
        }
    }

    override fun stop() { job?.cancel() }

    private suspend fun emit(u: RecognitionUpdate) = withContext(Dispatchers.Main) { onUpdate(u) }

    private suspend fun run() = coroutineScope {
        val reference = ReferenceAdapter(requireNotNull(model.reference))
        val audio = Channel<FloatArray>(Channel.UNLIMITED)
        val mic = launch { Microphone.samples().collect { audio.send(it) } }
        var ayah = startAyah()
        emit(RecognitionUpdate.Started)
        try {
            while (isActive && ayah in ayahs.indices) ayah = take(reference, audio, ayah)
        } finally { mic.cancel() }
    }

    /** مقطع واحد حتى أول سكوت. يعيد فهرس الآية التي يبدأ منها المقطع التالي. */
    private suspend fun take(reference: ReferenceAdapter, audio: Channel<FloatArray>, first: Int): Int = coroutineScope {
        val session = model.session(
            TajweedSessionOptions(context = "c16_l64", sampleRate = Microphone.sampleRate),
        )
        val covered = mutableListOf(first)
        var expected = reference.units(ayahs[first])
        var reported = 0
        var silence = false

        val events = launch {
            session.events.collect { if (it is TajweedEvent.SpeechEnded) silence = true }
        }
        val chunks = launch {
            session.chunks.collect { chunk ->
                val d = chunk.decoded
                val tokens = d.tokens.take(d.settled).map { it.id }.toIntArray()
                val position = PhonemeFollower.follow(expected, tokens, d.isFinal)
                if (position.heardWords > reported) {
                    publish(covered, position.heardWords, reported)
                    reported = position.heardWords
                }
                // وصل القارئ للآية التالية دون وقف
                val next = covered.last() + 1
                if (position.heardWords >= expected.wordCount - 1 && next in ayahs.indices && covered.size < 3) {
                    expected += reference.units(ayahs[next])
                    covered += next
                }
            }
        }
        try {
            var spoke = false
            for (samples in audio) {
                session.push(samples)
                if (reported > 0) spoke = true
                if (silence && spoke) break
                silence = false
            }
            val heads = session.finish()
            chunks.join()
            judge(heads, covered, reference, reported)
            // الآية التالية هي أول آية لم تُسمع كل كلماتها
            var words = reported
            var next = first
            while (next in ayahs.indices && words >= ayahs[next].words.size) {
                words -= ayahs[next].words.size
                next++
            }
            next
        } finally {
            events.cancel(); chunks.cancel(); session.cancel()
        }
    }

    private suspend fun publish(covered: List<Int>, upTo: Int, from: Int) {
        var base = 0
        for (index in covered) {
            val size = ayahs[index].words.size
            val words = (from until upTo).filter { it >= base && it < base + size }.map { it - base }
            if (words.isNotEmpty()) emit(RecognitionUpdate.Heard(index, words))
            base += size
        }
    }

    private suspend fun judge(heads: TajweedHeads, covered: List<Int>, reference: ReferenceAdapter, heard: Int) {
        val json = model.calibration?.json ?: return
        val cal = CalibrationJson.parse(json, "320ms") ?: return
        val final = heads.head("log_probs") ?: return
        val inter = heads.head("inter1_log_probs") ?: return
        val timing = heads.head("timing_log_probs") ?: return
        val parts = covered.map { reference.units(ayahs[it]) }
        // لا نحكم إلا على آية سُمعت كاملة
        val complete = covered.indices.takeWhile { i -> parts.take(i + 1).sumOf { it.wordCount } <= heard }
        if (complete.isEmpty()) return
        val all = complete.map { parts[it] }.reduce(AyahUnits::plus)
        val found = ArrayList<Finding>()
        found += FeedbackEngine.sounds(all, final, inter, cal, experimental())
        FeedbackEngine.spans(all, timing)?.let { found += FeedbackEngine.madd(all, it, cal, experimental()) }
        var offset = 0
        for (i in complete) {
            val size = parts[i].wordCount
            val mine = found.filter { it.word in offset until offset + size }
                // كلمتا الوصل بين آيتين: لا حكم عليهما
                .filterNot { i > complete.first() && it.word == offset }
                .filterNot { i < complete.last() && it.word == offset + size - 1 }
            if (mine.isNotEmpty()) emit(RecognitionUpdate.Findings(covered[i], mine.map { it.shifted(offset) }))
            offset += size
        }
    }

    private fun TajweedHeads.head(name: String) = this[name]?.let { Head(it.frames, it.classes, it.values) }

    private fun Finding.shifted(by: Int): Finding = when (this) {
        is Finding.Sound -> Finding.Sound(unit, word - by, status, cls, score, expected, heard)
        is Finding.MaddLength -> Finding.MaddLength(unit, word - by, status, heardCount, allowed)
    }
}
```

حدود هذه النسخة الأولى: البسملة، والوقف داخل الآية، وتخطّي الكلمات. أضفها في الخطوة 10.

## الخطوة 7: اختيار المحرّك

`SpeechEngineFactory` يبقى كما هو للنظام. في `QuranViewModel.kt`:

```kotlin
enum class RecitationEngine { QURANLAB_ON_DEVICE, SYSTEM_SPEECH }
```

احفظ الاختيار بجانب `CorrectionSettings`: أضف الحقل `engine` وفي `LocalCorrectionSettingsStore`:

```kotlin
// current()
engine = runCatching {
    RecitationEngine.valueOf(preferences.getString("engine", "").orEmpty())
}.getOrDefault(RecitationEngine.QURANLAB_ON_DEVICE),
// save()
.putString("engine", normalized.engine.name)
```

استبدل `setEngine`، وغيّر القيمة الابتدائية `engine = RecitationEngine.ONLINE` إلى `correctionSettingsStore.current().engine`:

```kotlin
fun setEngine(engine: RecitationEngine) {
    updateCorrectionSettings { it.copy(engine = engine) }
    state.value = state.value.copy(engine = engine)
    if (engine == RecitationEngine.QURANLAB_ON_DEVICE) downloadModel()
}

fun downloadModel(allowMetered: Boolean = false) {
    viewModelScope.launch { ModelManager.prepare(getApplication(), allowMetered) }
}

private fun onDeviceModel(): TajweedModel? =
    if (state.value.engine != RecitationEngine.QURANLAB_ON_DEVICE) null
    else (ModelManager.state.value as? ModelState.Ready)?.model
```

في بداية `startRecognitionOrSilent()` (قبل فحص الإنترنت):

```kotlin
if (onDeviceModel() != null) { silentTasmee = false; startRecognitionSession(); return }
if (state.value.engine == RecitationEngine.QURANLAB_ON_DEVICE) downloadModel()
```

في `startRecognitionSession()` استبدل سطر الإنشاء:

```kotlin
val model = onDeviceModel()
onlineSession = if (model != null) QuranLabSession(
    model, state.value.allAyahs,
    startAyah = { state.value.currentAyahIndex },
    experimental = { false },
    onUpdate = guardedUpdate,
) else SpeechEngineFactory.create(getApplication(), guardedUpdate)
```

`finishCorrectionPlayback` يستدعي `startRecognitionSession` فيمرّ بالاختيار نفسه.

## الخطوة 8: استقبال النتائج — داخل `when (update)`

```kotlin
is RecognitionUpdate.Heard -> {
    val tracker = progressTracker ?: return
    var moved = false
    update.words.forEach { moved = tracker.acceptHeard(update.ayahIndex, it) || moved }
    if (moved) applyProgress(tracker, tracker.currentResult())
}
is RecognitionUpdate.Findings -> {
    val tracker = progressTracker ?: return
    val ayah = state.value.allAyahs.getOrNull(update.ayahIndex) ?: return
    // المدّ يُعرض ولا يُشغَّل تصحيحه تلقائيًا
    val first = update.items.filterIsInstance<Finding.Sound>()
        .filter { it.status == CheckStatus.VALIDATED }.minByOrNull { it.word }
    val correction = first?.let { tracker.applyFinding(update.ayahIndex, it.word, it.cls.key) }
    if (correction != null) applyProgress(tracker, tracker.currentResult(correction))
    state.value = state.value.copy(
        notice = "لوحظ ${update.items.size} موضع في الآية ${ayah.ayah}. الملاحظة الآلية قد تخطئ.",
    )
}
```

`applyProgress` دالة جديدة: انقل إليها من `handleRecognitionUpdateInner` الجزء الذي يأتي بعد `tracker.update(...)` (تغيير الصفحة، البسملة عند سورة جديدة، `state.value = ...copy(...)`، حفظ الأخطاء ونقطة الاستئناف، ثم `pauseRecognitionForCorrection` و`playCorrection` إن وُجد تصحيح). اجعل معاملاتها `(tracker, result)`، واجعل قيم النص الخام (`rawTranscript`, `transcript`, `currentSpokenWord`) اختيارية وفارغة في مسار الجهاز. هذا النقل هو أدق خطوة: نفّذه في commit مستقل وشغّل كل الاختبارات قبل إضافة أي شيء.

## الخطوة 9: الواجهة

أضف في `SettingsScreen` بجانب `CorrectionSettingsCard`:

```kotlin
@Composable
fun EngineCard(engine: RecitationEngine, onSelect: (RecitationEngine) -> Unit, onDownload: (Boolean) -> Unit, onDelete: () -> Unit) {
    val model by ModelManager.state.collectAsState()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("محرّك التسميع", style = MaterialTheme.typography.titleMedium)
            listOf(
                RecitationEngine.QURANLAB_ON_DEVICE to "على الجهاز (بدون إنترنت بعد التنزيل)",
                RecitationEngine.SYSTEM_SPEECH to "التعرّف الصوتي للنظام",
            ).forEach { (value, label) ->
                Row(Modifier.fillMaxWidth().clickable { onSelect(value) }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = engine == value, onClick = { onSelect(value) })
                    Text(label)
                }
            }
            if (engine == RecitationEngine.QURANLAB_ON_DEVICE) when (val s = model) {
                is ModelState.Ready -> OutlinedButton(onClick = onDelete) { Text("حذف النموذج") }
                is ModelState.Downloading ->
                    LinearProgressIndicator(progress = { if (s.total > 0) s.done.toFloat() / s.total else 0f }, modifier = Modifier.fillMaxWidth())
                ModelState.AwaitingConsent -> Button(onClick = { onDownload(true) }) { Text("تنزيل 56 MB ببيانات الهاتف") }
                ModelState.Unsupported -> Text("غير متاح في هذه النسخة")
                is ModelState.Failed -> {
                    Text("تعذّر تجهيز النموذج (${s.code})")
                    Button(onClick = { onDownload(false) }) { Text("إعادة المحاولة") }
                }
                ModelState.Absent -> Button(onClick = { onDownload(false) }) { Text("تنزيل النموذج") }
            }
        }
    }
}
```

وأضف إعدادات المشاركة (إلزامية بحسب SDK):

```kotlin
ModelManager.client(LocalContext.current)?.let { SharingSettings(it) }
```

وفي جذر `setContent`: `ModelManager.client(this)?.let { SharingSheetHost(it) }`.

## الخطوة 10: ما يُضاف بعد أن تعمل النسخة الأولى

1. **البسملة:** ابدأ `expected` بوحدات 1:1 عندما يكون `openingBasmalaRequired`، واطرح كلماتها الأربع من العدّ، ولا تعرض ملاحظات عليها.
2. **الوقف داخل الآية:** ولّد صيغ الوقف من `TajweedReferenceWord.forms` (فيها `end = WAQF`) واحكم حتى آخر كلمة مسموعة.
3. **التخطّي:** `Position.skippedWord` مرشّح فقط؛ قِس نسبة خطئه قبل ربطه بالتصحيح.
4. **القلقلة والشدّة** بالصيغة في صفحة engine، مغلقة افتراضيًا.

## الخطوة 11: الاختبار قبل جعله الافتراضي

| الاختبار | الأمر أو الطريقة | النجاح |
|---|---|---|
| الوحدات | `./gradlew :app:testOnlineDebugUnitTest` | كلها |
| متجهات المحرّك | نزّل `https://sdk.quranlab.ai/engine-vectors/index.json` وملفاته في CI واكتب اختبار JVM يقارن | أعلام ومواضع مطابقة |
| تطابق الكلمات | `python3 scripts/check_quranlab_word_alignment.py <quran-g2p>` | 27 فرقًا متوقعًا فقط |
| وضع الطيران | جلسة كاملة بعد التنزيل | تعمل |
| أول تشغيل بلا شبكة / بيانات هاتف / مفتاح خاطئ | يدويًا | رجوع لمحرّك النظام ولا تبقى الصفحة مخفية |
| الإنذارات الخاطئة | تلاوات صحيحة من هواتف حقيقية | نحو 0.5% أو أقل في `strict` |

إلى أن تنجح كلها، اجعل القيمة الافتراضية في الخطوة 7 `SYSTEM_SPEECH`، ثم اقلبها في commit منفصل. وحدّث `PRIVACY.md` قبل أي إصدار يحوي SDK.

## ترتيب الـ commits

1. المنطق الأساسي (جاهز) ← 2. Gradle ← 3. `ModelManager` والإعدادات ← 4. استخراج `applyProgress` ← 5. الجلسة والمتابعة ← 6. الحكم والمتجهات ← 7. الخصوصية ← 8. قلب الافتراضي.
