package com.example.quranoffline.data

import ai.quranlab.tajweedformer.TajweedClient
import ai.quranlab.tajweedformer.TajweedError
import ai.quranlab.tajweedformer.TajweedSession
import ai.quranlab.tajweedformer.TajweedSessionOptions
import android.content.Context
import com.example.quranoffline.BuildConfig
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
 * On-device recognizer: Quran Lab TajweedFormer V4 through its Android SDK.
 *
 * The first take downloads the model once (about 57 MB, needs a connection);
 * after that recitation is heard on the device with no Internet. The model
 * reports phonemes, converted to word text by [PhonemeText] for the existing
 * judge. Takes end on silence and restart automatically, mirroring
 * [OnlineSpeechSession]'s segment behaviour and accumulated text contract.
 */
class TajweedFormerSpeechSession(
    context: Context,
    private val onUpdate: (RecognitionUpdate) -> Unit,
) : SpeechEngine {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val active = AtomicBoolean(false)
    private var job: Job? = null
    @Volatile private var session: TajweedSession? = null
    @Volatile private var committedText = ""
    @Volatile private var currentTakeText = ""
    @Volatile private var lastEmittedCombinedText = ""

    override fun start() {
        if (!active.compareAndSet(false, true)) return
        committedText = ""
        currentTakeText = ""
        lastEmittedCombinedText = ""
        onUpdate(RecognitionUpdate.Started)
        job = scope.launch { runTakes() }
    }

    override fun stop() {
        if (!active.getAndSet(false)) return
        if (currentTakeText.isNotBlank()) {
            onUpdate(
                RecognitionUpdate.Text(
                    value = joinTexts(committedText, currentTakeText),
                    timestamps = FloatArray(0),
                    isFinal = true,
                    segmentCompleted = true,
                    providerText = currentTakeText,
                    endOfUtterance = true,
                ),
            )
        }
        runCatching { session?.cancel() }
        session = null
        job?.cancel()
        job = null
        onUpdate(RecognitionUpdate.Stopped)
    }

    private suspend fun runTakes() {
        try {
            val model = TajweedClientHolder.client(appContext).model()
            while (active.get() && scope.isActive) {
                val take = model.listen(TajweedSessionOptions(endOnSilenceMs = END_SILENCE_MS))
                session = take
                currentTakeText = ""
                take.chunks.collect { chunk ->
                    val text = PhonemeText.fromWords(
                        chunk.decoded.words.map { word -> word.tokens.map { it.name } },
                    )
                    emit(text, isFinal = chunk.decoded.isFinal)
                }
                // The take ended on silence (or background/interruption):
                // commit what was heard and listen again, like the online
                // engine's segment restart.
                if (currentTakeText.isNotBlank()) {
                    committedText = joinTexts(committedText, currentTakeText)
                    currentTakeText = ""
                }
                session = null
                if (active.get()) delay(RESTART_DELAY_MS)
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

    private fun emit(text: String, isFinal: Boolean) {
        if (!active.get() || text.isBlank()) return
        currentTakeText = text
        val combined = joinTexts(committedText, currentTakeText)
        if (!isFinal && combined == lastEmittedCombinedText) return
        lastEmittedCombinedText = combined
        onUpdate(
            RecognitionUpdate.Text(
                value = combined,
                timestamps = FloatArray(0),
                isFinal = isFinal,
                segmentCompleted = isFinal,
                providerText = text,
                endOfUtterance = isFinal,
            ),
        )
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

    private fun joinTexts(first: String, second: String): String = listOf(first.trim(), second.trim())
        .filter(String::isNotBlank)
        .joinToString(" ")

    companion object {
        /** Silence that ends a take; long madd must not be cut by a breath pause. */
        private const val END_SILENCE_MS = 2_000
        private const val RESTART_DELAY_MS = 280L
    }
}

/** One TajweedClient per process, as the SDK requires. The key ships via BuildConfig, never in the repository. */
private object TajweedClientHolder {
    @Volatile private var client: TajweedClient? = null

    fun client(context: Context): TajweedClient = client ?: synchronized(this) {
        client ?: TajweedClient(context.applicationContext, BuildConfig.QURANLAB_KEY).also { client = it }
    }
}
