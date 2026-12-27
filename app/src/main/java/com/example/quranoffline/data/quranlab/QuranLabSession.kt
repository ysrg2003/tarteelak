package com.example.quranoffline.data.quranlab

import ai.quranlab.tajweedformer.*
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.RecognitionUpdate
import com.example.quranoffline.data.SpeechEngine
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class QuranLabSession(
    private val model: TajweedModel,
    private val ayahs: List<QuranAyah>,
    private val startAyah: () -> Int,
    private val startWord: () -> Int,
    private val correct: () -> Boolean,
    private val onUpdate: (RecognitionUpdate) -> Unit,
) : SpeechEngine {
    // One thread at a time, so the collectors and the push loop can share plain variables.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private var job: Job? = null

    override fun start() {
        job = scope.launch {
            // A model runs one take at a time: wait until a stopped session has released it.
            try { gate.withLock { run() } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { emit(RecognitionUpdate.Failed((e as? TajweedError)?.fix ?: e.message.orEmpty())) }
        }
    }

    override fun stop() { job?.cancel() }

    private suspend fun emit(u: RecognitionUpdate) = withContext(Dispatchers.Main) { onUpdate(u) }

    private suspend fun run() = coroutineScope {
        val reference = ReferenceAdapter(requireNotNull(model.reference))
        val audio = Channel<FloatArray>(Channel.UNLIMITED)
        val mic = launch { Microphone.samples().collect { audio.send(it) } }
        var ayah = startAyah()
        var word = startWord()
        emit(RecognitionUpdate.Started)
        try {
            while (isActive && ayah in ayahs.indices) {
                val next = take(reference, audio, ayah, word)
                ayah = next.first
                word = next.second
            }
        } finally { mic.cancel() }
    }

    /** One take, up to a pause at the end of an ayah. Returns the (ayah, word) the next take starts from. */
    private suspend fun take(
        reference: ReferenceAdapter, audio: Channel<FloatArray>, first: Int, firstWord: Int,
    ): Pair<Int, Int> = coroutineScope {
        val session = model.session(
            TajweedSessionOptions(context = CONTEXT, sampleRate = Microphone.sampleRate, heads = HEADS),
        )
        val covered = mutableListOf(first)
        val parts = mutableListOf(reference.units(ayahs[first]))
        var expected = parts.first()
        var position = PhonemeFollower.Position(emptySet(), firstWord)
        var tokens = IntArray(0)
        var reported = firstWord
        var silence = false

        val events = launch {
            session.events.collect { if (it is TajweedEvent.SpeechEnded) silence = true }
        }
        val chunks = launch {
            session.chunks.collect { chunk ->
                val d = chunk.decoded
                tokens = d.tokens.take(if (d.isFinal) d.tokens.size else d.settled).map { it.id }.toIntArray()
                position = PhonemeFollower.follow(expected, tokens, d.isFinal, fromWord = firstWord)
                if (position.heardWords > reported) {
                    publish(covered, position.heardWords, reported)
                    reported = position.heardWords
                }
                // The reciter reached the end of this ayah without stopping: follow into the next one too.
                val next = covered.last() + 1
                val furthest = position.heard.maxOrNull() ?: -1
                if (furthest >= expected.wordCount - 2 && next in ayahs.indices && covered.size < 2) {
                    val part = reference.units(ayahs[next])
                    parts += part
                    covered += next
                    expected += part
                }
            }
        }
        try {
            var atLastPause = -1
            for (samples in audio) {
                session.push(samples)
                if (!silence) continue
                silence = false
                val furthest = position.heard.maxOrNull() ?: continue
                // End at the end of an ayah, or at a second pause with no progress (its last words were not matched).
                if (TakeJudge.reached(parts, position.heard) > 0 || furthest == atLastPause) break
                atLastPause = furthest
            }
            val heads = session.finish()
            chunks.join()
            judge(heads, reference, covered, parts, position, tokens, firstWord)
            var words = reported
            var next = first
            while (next in ayahs.indices && words >= ayahs[next].words.size) {
                words -= ayahs[next].words.size
                next++
            }
            next to words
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

    private suspend fun judge(
        heads: TajweedHeads, reference: ReferenceAdapter, covered: List<Int>, parts: List<AyahUnits>,
        position: PhonemeFollower.Position, tokens: IntArray, firstWord: Int,
    ) {
        if (!correct()) return
        val json = model.calibration?.json ?: return
        // Checks the vendor has not validated yet only show because the learner left this setting on.
        val optIn = SiteClass.entries.map { it.key }.toSet()
        val cal = CalibrationJson.parse(json, CONTEXT, "strict", optIn) ?: return
        val final = heads.head("log_probs") ?: return
        val inter = heads.head("inter1_log_probs") ?: return

        val ayah = ayahs[covered.first()]
        val basmala = if (ayah.ayah == 1 && ayah.surah != 1 && ayah.surah != 9) {
            reference.basmala().takeIf { PhonemeFollower.follow(it, tokens, true).heardWords >= 3 }
        } else null
        val verdicts = TakeJudge.judge(parts, position.heard, position.silent, firstWord, final, inter, cal, basmala)
        if (verdicts == null) {
            emit(RecognitionUpdate.Unjudged(covered.first()))
            return
        }
        for (v in verdicts) {
            val index = covered[v.part]
            // Words with no finding pass, even where the live text missed them: the calibrated check decides.
            if (v.accepted.isNotEmpty()) emit(RecognitionUpdate.Heard(index, v.accepted))
            if (v.findings.isNotEmpty()) {
                emit(RecognitionUpdate.Findings(index, v.findings))
                return // the barrier: nothing after the first mistake is passed
            }
        }
    }

    private fun TajweedHeads.head(name: String) = this[name]?.let { Head(it.frames, it.classes, it.values) }

    private fun Finding.shifted(by: Int): Finding = when (this) {
        is Finding.Sound -> Finding.Sound(unit, word - by, status, cls, score, expected, heard)
        is Finding.MaddLength -> Finding.MaddLength(unit, word - by, status, heardCount, allowed)
        is Finding.Skipped -> Finding.Skipped(unit, word - by, score)
    }

    companion object {
        private const val CONTEXT = "c16_l64"
        private val HEADS = listOf("log_probs", "inter1_log_probs")
        private val gate = Mutex()
    }
}
