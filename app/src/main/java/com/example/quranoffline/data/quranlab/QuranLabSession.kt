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
    private val experimental: () -> Boolean,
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

    /** One take, up to the first pause. Returns the (ayah, word) the next take starts from. */
    private suspend fun take(
        reference: ReferenceAdapter, audio: Channel<FloatArray>, first: Int, firstWord: Int,
    ): Pair<Int, Int> = coroutineScope {
        val session = model.session(
            TajweedSessionOptions(context = "c16_l64", sampleRate = Microphone.sampleRate),
        )
        val covered = mutableListOf(first)
        var expected = reference.units(ayahs[first])
        var reported = firstWord
        var silence = false

        val events = launch {
            session.events.collect { if (it is TajweedEvent.SpeechEnded) silence = true }
        }
        val chunks = launch {
            session.chunks.collect { chunk ->
                val d = chunk.decoded
                val tokens = d.tokens.take(d.settled).map { it.id }.toIntArray()
                val position = PhonemeFollower.follow(expected, tokens, d.isFinal, fromWord = firstWord)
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
                if (reported > firstWord) spoke = true
                if (silence && spoke) break
                silence = false
            }
            val heads = session.finish()
            chunks.join()
            // Only an ayah recited from its first word in this take is judged.
            if (JUDGE_ENABLED && firstWord == 0) judge(heads, covered, reference, reported)
            // الآية التالية هي أول آية لم تُسمع كل كلماتها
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

    private suspend fun judge(heads: TajweedHeads, covered: List<Int>, reference: ReferenceAdapter, heard: Int) {
        val json = model.calibration?.json ?: return
        val cal = CalibrationJson.parse(json, "c16_l64") ?: return
        val final = heads.head("log_probs") ?: return
        val inter = heads.head("inter1_log_probs") ?: return
        val timing = heads.head("timing_log_probs") ?: return
        val parts = covered.map { reference.units(ayahs[it]) }
        // لا نحكم إلا على آية سُمعت كاملة
        val complete = covered.indices.takeWhile { i -> parts.take(i + 1).sumOf { it.wordCount } <= heard }
        if (complete.isEmpty()) return
        val all = complete.map { parts[it] }.reduce(AyahUnits::plus)
        val found = ArrayList<Finding>()
        found += FeedbackEngine.sounds(all, final, inter, cal)
        FeedbackEngine.spans(all, timing)?.let { found += FeedbackEngine.madd(all, it, cal) }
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
        is Finding.Skipped -> Finding.Skipped(unit, word - by, score)
    }

    companion object {
        /** Keep false until the engine passes Quran Lab's engine vectors (implementation guide, step 11). */
        const val JUDGE_ENABLED = false
        private val gate = Mutex()
    }
}
