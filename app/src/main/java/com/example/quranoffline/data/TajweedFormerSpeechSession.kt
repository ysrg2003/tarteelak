package com.example.quranoffline.data

import ai.quranlab.tajweedformer.RecitedOutcome
import ai.quranlab.tajweedformer.TajweedClient
import ai.quranlab.tajweedformer.TajweedError
import ai.quranlab.tajweedformer.TajweedModel
import ai.quranlab.tajweedformer.TajweedSession
import ai.quranlab.tajweedformer.TajweedSessionOptions
import android.content.Context
import android.util.Log
import com.example.quranoffline.BuildConfig
import com.example.quranoffline.data.feedback.TajweedFeedbackEngine
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * On-device tasmee: Quran Lab TajweedFormer V4 through its Android SDK.
 *
 * The first take downloads the model once (about 57 MB, needs a connection);
 * after that recitation is heard on the device with no Internet. The SDK
 * hears and reports what it heard: while a take runs the heard words are
 * shown so the learner can follow their place, and nothing is marked right
 * or wrong. When the take ends, the calibrated feedback engine
 * ([TajweedFeedbackEngine]) judges the whole take against the ayah the
 * learner is reciting and the flagged words are reported. Without the
 * model's calibration or reference, the take is shown as heard and judged
 * not at all.
 */
class TajweedFormerSpeechSession(
    context: Context,
    private val onUpdate: (RecognitionUpdate) -> Unit,
    /** The ayah being recited now (surah to ayah), as the app knows it. */
    private val ayahProvider: () -> Pair<Int, Int>? = { null },
) : SpeechEngine {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val active = AtomicBoolean(false)
    private var job: Job? = null
    @Volatile private var session: TajweedSession? = null
    @Volatile private var heardText = ""

    override fun start() {
        if (!active.compareAndSet(false, true)) return
        heardText = ""
        onUpdate(RecognitionUpdate.Started)
        job = scope.launch { runTakes() }
    }

    override fun stop() {
        if (!active.getAndSet(false)) return
        runCatching { session?.cancel() }
        session = null
        job?.cancel()
        job = null
        onUpdate(RecognitionUpdate.Stopped)
    }

    private suspend fun runTakes() {
        try {
            val client = TajweedClientHolder.client(appContext)
            val model = client.model()
            while (active.get() && scope.isActive) {
                val take = model.listen(
                    TajweedSessionOptions(
                        context = model.defaultContext,
                        heads = HEADS,
                        endOnSilenceMs = END_SILENCE_MS,
                    ),
                )
                session = take
                heardText = ""
                take.chunks.collect { chunk ->
                    val text = PhonemeText.fromWords(
                        chunk.decoded.words.map { word -> word.tokens.map { it.name } },
                    )
                    if (text.isNotBlank() && text != heardText) {
                        heardText = text
                        onUpdate(
                            RecognitionUpdate.Text(
                                value = text,
                                timestamps = FloatArray(0),
                                isFinal = false,
                                segmentCompleted = false,
                                providerText = text,
                                endOfUtterance = false,
                            ),
                        )
                    }
                }
                session = null
                if (active.get()) {
                    judgeTake(client, model, take)
                    delay(RESTART_DELAY_MS)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TajweedError) {
            fail(e)
        } catch (e: Exception) {
            if (active.getAndSet(false)) {
                onUpdate(RecognitionUpdate.Failed("تعذر تشغيل محرك التسميع على الجهاز: ${e.message ?: "خطأ غير معروف"}"))
            }
        }
    }

    /** After a take ends: the feedback engine on the whole take, then report what was recited. */
    private suspend fun judgeTake(client: TajweedClient, model: TajweedModel, take: TajweedSession) {
        val ayah = ayahProvider()
        val heard = heardText
        if (ayah == null || heard.isBlank()) return
        val (surah, ayahNumber) = ayah
        try {
            val heads = take.finish()
            val calibration = model.calibration
            val reference = model.reference
            if (calibration == null || reference == null) {
                take.reportRecited(surah, ayahNumber, ayahNumber)
                onUpdate(RecognitionUpdate.TakeFeedback(surah, ayahNumber, emptySet(), 0, heard, judged = false))
                return
            }
            if (!reference.isDownloaded) reference.fetch()
            val units = reference.units(surah, ayahNumber).toList()
            val words = ArrayList<Int>(units.size)
            var word = 0
            for (unit in units) {
                words += word
                if (unit == 1) word++
            }
            val headData = HEADS.associateWith { name ->
                val head = heads[name]
                    ?: error("missing head $name")
                TajweedFeedbackEngine.HeadData(head.frames, head.classes, head.values)
            }
            val result = TajweedFeedbackEngine.run(
                heads = headData,
                calibrationJson = calibration.json,
                context = model.defaultContext,
                units = units,
                words = words,
                lengthening = emptyList(),
                geminate = emptyList(),
                optIn = emptySet(),
            )
            val flaggedWords = sortedSetOf<Int>()
            val flaggedRules = ArrayList<String>()
            for (site in result.sites) {
                val siteClass = site.flagged["strict"]?.second ?: continue
                flaggedWords += site.word
                flaggedRules += siteClass
            }
            for (item in result.madd) {
                if (item.flagged["strict"] == true) {
                    flaggedWords += result.pathWord[item.i]
                    flaggedRules += "madd"
                }
            }
            for (wordResult in result.words) {
                if (wordResult.flagged["strict"] == true) flaggedWords += wordResult.word
            }
            val wordCount = (result.pathWord.maxOrNull() ?: -1) + 1
            take.reportRecited(
                surah,
                ayahNumber,
                ayahNumber,
                if (flaggedWords.isEmpty()) {
                    RecitedOutcome.correct()
                } else {
                    RecitedOutcome.incorrect(flaggedWords.size, flaggedRules.distinct())
                },
            )
            runCatching {
                client.analytics.reportChecks("sites", result.sites.size, flaggedRules.size)
            }
            onUpdate(
                RecognitionUpdate.TakeFeedback(
                    surah = surah,
                    ayah = ayahNumber,
                    flaggedWords = flaggedWords,
                    wordCount = wordCount,
                    heardText = heard,
                    judged = true,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "feedback engine failed for $surah:$ayahNumber", e)
            runCatching { take.reportRecited(surah, ayahNumber, ayahNumber) }
            onUpdate(RecognitionUpdate.TakeFeedback(surah, ayahNumber, emptySet(), 0, heard, judged = false))
        }
    }

    private fun fail(error: TajweedError) {
        if (!active.getAndSet(false)) return
        val message = when (error.code) {
            "needs_connection" ->
                "محرك التسميع على الجهاز يحتاج اتصالًا مرة واحدة لتنزيل النموذج (نحو 57 ميغابايت)، وبعدها يعمل بلا إنترنت."
            "microphone_denied" ->
                "يحتاج التسميع إلى صلاحية الميكروفون."
            "invalid_key", "server_rejected" ->
                "مفتاح محرك التسميع على الجهاز غير مقبول في هذا الإصدار."
            "runtime_unsupported" ->
                "هذا الجهاز لا يدعم محرك التسميع على الجهاز."
            else ->
                "تعذر تشغيل محرك التسميع على الجهاز (${error.code})."
        }
        onUpdate(RecognitionUpdate.Failed(message, noNetwork = error.code == "needs_connection"))
    }

    companion object {
        private const val TAG = "TarteelakEngine"
        /** Silence that ends a take; long madd must not be cut by a breath pause. */
        private const val END_SILENCE_MS = 2_000
        private const val RESTART_DELAY_MS = 280L
        private val HEADS = listOf(
            "log_probs",
            "inter1_log_probs",
            "timing_log_probs",
            "attr_qalqalah",
            "gem",
        )

        /** Downloads the model ahead of first use when the on-device engine is chosen. */
        fun prefetch(context: Context) {
            if (BuildConfig.QURANLAB_KEY.isBlank()) return
            CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                runCatching { TajweedClientHolder.client(context).prefetch() }
            }
        }
    }
}

/** One TajweedClient per process, as the SDK requires. The key ships via BuildConfig, never in the repository. */
internal object TajweedClientHolder {
    @Volatile private var client: TajweedClient? = null

    fun client(context: Context): TajweedClient = client ?: synchronized(this) {
        client ?: TajweedClient(context.applicationContext, BuildConfig.QURANLAB_KEY).also { client = it }
    }
}
