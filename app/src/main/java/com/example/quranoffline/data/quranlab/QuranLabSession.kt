package com.example.quranoffline.data.quranlab

import ai.quranlab.tajweedformer.Microphone
import ai.quranlab.tajweedformer.TajweedEvent
import ai.quranlab.tajweedformer.TajweedHeads
import ai.quranlab.tajweedformer.TajweedModel
import ai.quranlab.tajweedformer.TajweedSessionOptions
import ai.quranlab.tajweedformer.TajweedError
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.RecognitionUpdate
import com.example.quranoffline.data.SpeechEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The on-device engine: the microphone fills a channel, one consumer pushes the audio to the model, and a take ends on
 * silence. Nothing is ever lost waiting for the consumer, which is what an unbounded channel buys.
 *
 * Two rules the vendor's own documentation sets, and this class follows both:
 * - The calibrated check runs on `session.finish()`'s heads, over a whole take, and never on a chunk's heads while the
 *   take runs: "the thresholds were fitted on whole takes, and a chunk read alone gives other numbers".
 * - Greedy text is never evidence that a word was wrong. The live path only reveals what was heard
 *   ([PhonemeFollower]); everything that could accuse a word comes from the calibrated check after the take.
 */
class QuranLabSession(
    private val model: TajweedModel,
    private val ayahs: List<QuranAyah>,
    private val startAyah: () -> Int,
    private val startWord: () -> Int,
    /** The ayah the tracker is in, so a take that follows a crossing starts where the recitation actually reached. */
    private val trackerAyah: () -> Int = { -1 },
    private val experimental: () -> Boolean,
    private val instantAlert: () -> Boolean = { false },
    onUpdate: (RecognitionUpdate) -> Unit,
) : SpeechEngine {

    /**
     * Where this session's updates go. It is re-bound on every start, because this object outlives the recitation that
     * created it: the page reuses one on-device session and starts it again for the next recitation, with a new
     * generation. A sink fixed at construction kept the first generation's check alive for ever, so every failure the
     * reused session raised afterwards - the engine's own "this model already has an open session", and the guard's
     * refusal - was dropped on the floor and he saw a dead microphone instead. A run that has been superseded is still
     * kept out: start() cancels and joins the previous run before the new one opens, and a cancelled coroutine cannot
     * deliver through emit().
     */
    @Volatile
    var onUpdate: (RecognitionUpdate) -> Unit = onUpdate

    /** Set once, so a failure that repeats cannot loop the report back into the handler. */
    private val unexpectedReported = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * The second belt. Everything the engine and the reference can do is caught below, on the coroutine's own
     * dispatcher, and reported as [RecognitionUpdate.Failed]; this handler is left for what escapes even that, and it
     * reports rather than letting the process die.
     *
     * The report goes out the same way every other update does — [emit], which hops to the main thread — because the
     * page writes Compose state and must never be written from a background thread.
     */
    private val reportScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ ->
            if (unexpectedReported.compareAndSet(false, true)) {
                reportScope.launch {
                    runCatching {
                        emit(
                            RecognitionUpdate.Failed(
                                "توقف التسميع على الجهاز بسبب خطأ غير متوقع. أوقف التسميع وأعد المحاولة.",
                                noNetwork = false,
                            ),
                        )
                    }
                }
            }
        },
    )
    private var job: Job? = null
    /**
     * Set when something outside wants the recitation re-pointed at the tracker's current position - a tap to an
     * earlier word, a basmala correction, a resume. It is handled inside the running session, because opening a new one
     * is the one thing that must not happen: the engine allows one open session per model.
     */
    private val resync = java.util.concurrent.atomic.AtomicBoolean(false)
    /** Counts the takes of this session: a verdict is only ever about the take whose audio produced it. */
    private val takeCounter = java.util.concurrent.atomic.AtomicLong(0)

    override fun start() {
        // Exactly one session at a time. The engine refuses a second one - "Finish or cancel the open session before
        // starting the next take" - and a restart that only cancels is a race: cancellation is not completion, so the
        // new session can be opened while the old one is still closing. This waits for the previous run to finish,
        // which includes the block that closes its engine session, before a new one is opened.
        val previous = job
        job = scope.launch {
            previous?.cancelAndJoin()
            try {
                run()
            } catch (e: CancellationException) {
                throw e
            } catch (e: TajweedError) {
                emit(RecognitionUpdate.Failed(e.fix, noNetwork = e.code == "needs_connection"))
            } catch (e: Exception) {
                // Nothing the engine or the reference throws may take the app down: it is reported and the session ends.
                emit(
                    RecognitionUpdate.Failed(
                        "توقف التسميع على الجهاز بسبب خطأ غير متوقع: ${e.message ?: e.javaClass.simpleName}. أوقف التسميع وأعد المحاولة.",
                        noNetwork = false,
                    ),
                )
            }
        }
    }

    /** True while a run of this session is alive. Used to choose between re-pointing it and starting it again. */
    fun isRunning(): Boolean = job?.isActive == true

    /** Re-point at the tracker's position in place. Never opens a session; the running one is reused. */
    fun resync() {
        resync.set(true)
    }

    override fun stop() {
        // The job is cancelled but NOT forgotten: start() joins it, and that join is what guarantees the engine session
        // is closed before the next one is opened. Forgetting it here is what made a stop-then-start open a second
        // session while the first was still closing.
        job?.cancel()
        // An explicit stop also frees the slot at once, so a start on a *new* session object is not made to wait out a
        // close that may never return. The reuse path still joins, so the normal case is ordered by the join.
        SessionGuard.abandon()
    }

    private suspend fun emit(update: RecognitionUpdate) = withContext(Dispatchers.Main) { onUpdate(update) }

    private suspend fun run() = coroutineScope {
        val reference = ReferenceAdapter(model.reference ?: run {
            emit(RecognitionUpdate.Failed("المرجع غير منزّل بعد. اتصل مرة واحدة لتنزيله.", noNetwork = true))
            return@coroutineScope
        })
        val audio = Channel<FloatArray>(Channel.UNLIMITED)
        val mic = launch { Microphone.samples().collect { audio.send(it) } }
        emit(RecognitionUpdate.Started)
        try {
            recite(reference, audio)
        } finally {
            mic.cancel()
        }
    }

    /**
     * One running session for the whole recitation.
     *
     * The engine is never aimed at an ayah: it yields tokens and nothing else, so the ayah is a property of where the
     * tracker's cursor is, exactly as it is on the online path. This loop therefore never decides that an ayah has
     * ended. It asks the tracker which ayah it is on, and when that answer changes it moves its reference and its token
     * window to the new ayah and keeps reading the same stream. There is no carry, no boundary sample, no pre-roll and
     * no take-end pass, because there is no seam for any of them to protect.
     */
    private suspend fun recite(reference: ReferenceAdapter, audio: Channel<FloatArray>) = coroutineScope {
        val takeStartAyah = startAyah()
        var takeId = takeCounter.incrementAndGet()
        var ayah = takeStartAyah
        /** Whether this run's take has been reported to the SDK (the range below). */
        var takeReported = false
        var startWord = startWord().coerceAtLeast(0)
        // The word this take was opened at. The window can move back over it (a rewind rebases the reference), but it can
        // never move behind it: the words before it belong to audio this take never tracked, and publishing from there
        // would mark a word against a reference and a position that do not belong together.
        var windowStart = startWord
        /** How many of the take's tokens the previous chunk ended at: the boundary of what just arrived. */
        var lastDecodedCount = 0
        /**
         * The tokens of the last several chunks, newest last. A word almost never fits inside one 320 ms chunk - the
         * median word of the reference recitation is over a second - so the restart decision needs the last few chunks
         * and not just the one that arrived.
         */
        var recentTokens = IntArray(0)
        // The reference for the opening ayah can fail exactly as a later one can: the engine's word count and the app's
        // text disagree on a handful of ayat. Reported here with the ayah named, instead of thrown into the generic
        // handler where it reads as "an unexpected error".
        val opening = runCatching { reference.units(ayahs[ayah]) }.getOrElse {
            emit(RecognitionUpdate.Failed(ReferenceFailure.message(ayahs.getOrNull(ayah)), noNetwork = false))
            return@coroutineScope
        }
        var full = opening
        var units = full.fromWord(startWord)
        // The first token of the current ayah in the session's own stream. Everything before it belongs to the ayahs he
        // has already finished, and is never aligned against this one.
        var tokenFrom = 0
        var lastPosition: PhonemeFollower.Position? = null
        var reported = 0
        // The last word already convicted in this ayah, so a second pause does not report it twice. A word, not a flag:
        // it clears when he says that word and when the ayah changes, so the correction stays possible.
        var lastWordConvicted = -1
        var publishedAnything = false
        var previousHeard: Set<Int> = emptySet()
        var lastTokens: IntArray = IntArray(0)
        val heardWords = HashSet<Int>()
        var openingPosition: PhonemeFollower.Position? = null
        // The experimental option: a verdict at the word rather than at the ayah's end.
        val perWord = instantAlert()

        /**
         * Where the alignment put the last token of the ayah that has just been completed, in the stream's own indexing:
         * the first token of the next ayah is the one after it. That index comes from the alignment over settled tokens,
         * so it is exact; it is not an estimate from a sample or a silence.
         */
        fun placedEnd(): Int {
            val p = lastPosition ?: return tokenFrom
            var end = tokenFrom + p.alignedWord.size
            for (k in p.alignedWord.indices) if (p.alignedWord[k] == units.wordCount - 1) end = tokenFrom + k + 1
            return end
        }

        /** Move the reference and the window to the ayah the tracker is now on, and reset what belongs to the old one. */
        suspend fun moveTo(next: Int, word: Int): Boolean {
            val built = runCatching { reference.units(ayahs[next]) }.getOrElse {
                emit(RecognitionUpdate.Failed(ReferenceFailure.message(ayahs.getOrNull(next)), noNetwork = false))
                return false
            }
            full = built
            units = full.fromWord(word)
            ayah = next
            startWord = word
            windowStart = word
            // The buffer never spans two ayat: the words of the ayah he has left would otherwise be matched against the
            // reference of the one he is in.
            recentTokens = IntArray(0)
            reported = 0
            publishedAnything = false
            previousHeard = emptySet()
            lastTokens = IntArray(0)
            heardWords.clear()
            openingPosition = null
            lastPosition = null
            lastWordConvicted = -1
            return true
        }

        // The one place a session is opened, and the one place the rule is enforced: if something else already holds the
        // engine's single session, this refuses and says so instead of opening a second one and going silent.
        if (!SessionGuard.acquire(SESSION_CLOSE_WAIT_MS)) {
            emit(
                RecognitionUpdate.Failed(
                    "لم يُغلق التسميع السابق. أوقف التطبيق وأعد فتحه.",
                    noNetwork = false,
                ),
            )
            return@coroutineScope
        }
        val session = try {
            model.session(
                TajweedSessionOptions(
                    context = CONTEXT,
                    sampleRate = Microphone.sampleRate,
                    heads = HEADS,
                ),
            )
        } catch (e: Throwable) {
            SessionGuard.closed()
            throw e
        }
        // Silence does not end anything here, and it does not move the reference: it only says that he has stopped
        // speaking, which is the moment the ayah's last word can be judged.
        var silence = false
        val events = launch { session.events.collect { if (it is TajweedEvent.SpeechEnded) silence = true } }
        val feeder = launch {
            // The audio never stops being pushed for an ayah boundary, because there is no boundary here: the same
            // stream is read against a moving reference.
            for (samples in audio) session.push(samples)
        }
        val chunks = launch {
            session.chunks.collect { chunk ->
                val d = chunk.decoded
                val tokensInChunk = d.tokens.take(d.settled)
                val tokens = tokensInChunk.map { it.id }.toIntArray()
                // The take's tokens are re-decoded whole on every chunk, so what is new is what arrived past the count the
                // previous chunk ended at. A restart is judged on those alone: on the whole stream every word he has said
                // is "earlier", which is the confusion the search back suffers from.
                val freshFrom = lastDecodedCount.coerceIn(0, tokens.size)
                lastDecodedCount = tokens.size
                val freshTokens = tokens.copyOfRange(freshFrom, tokens.size)
                if (freshTokens.isNotEmpty()) {
                    recentTokens = recentTokens + freshTokens
                    // The window is the whole current ayah, not a time budget: he may restart from its first word, and
                    // a long ayah may need more tokens than a short one. The buffer is reset on every ayah change, so
                    // it can never pull words from the previous ayah into the search.
                    val ayahTokenBudget = units.wordCount * 16
                    if (recentTokens.size > ayahTokenBudget) recentTokens = recentTokens.copyOfRange(recentTokens.size - ayahTokenBudget, recentTokens.size)
                }
                if (tokens.isNotEmpty()) lastTokens = tokens
                // The tracker is the only cursor. If it has moved to another ayah, this session follows it before a
                // single word of this chunk is published against the old one.
                if (resync.getAndSet(false)) {
                    // Everything this ayah published is re-read from the tracker's position: the frontier, the heard
                    // set and the repeat memory go back to the start of the ayah's window, and the window begins at the
                    // tokens that arrive from here on. No engine session is opened or closed.
                    reported = 0
                    heardWords.clear()
                    previousHeard = emptySet()
                    publishedAnything = false
                    lastWordConvicted = -1
                    // A pause raised before the re-point says nothing about the position after it, and on a one-word
                    // ayah the fresh position is already at the last word, where that stale flag would convict at once.
                    silence = false
                    // A new take for the tracker: the words cleared by the re-point are protected by the take that
                    // cleared them, and that is not this one.
                    takeId = takeCounter.incrementAndGet()
                    tokenFrom = tokens.size
                    val nowAyah = trackerAyah()
                    if (nowAyah in ayahs.indices && !moveTo(nowAyah, startWord().coerceAtLeast(0))) {
                        // The message has been emitted. The recitation ends here rather than retrying this ayah on every
                        // chunk: the reference cannot be built, so nothing this session does afterwards can be right.
                        return@collect
                    }
                }
                val at = trackerAyah()
                if (at != ayah && at in ayahs.indices) {
                    val next = at
                    val from = placedEnd()
                    if (!moveTo(next, startWord().coerceAtLeast(0))) return@collect
                    tokenFrom = from.coerceIn(0, tokens.size)
                }
                var window = if (tokenFrom <= 0) tokens else tokens.copyOfRange(minOf(tokenFrom, tokens.size), tokens.size)
                var position = PhonemeFollower.follow(units, window, d.isFinal)
                if (openingPosition == null && position.heardTokens.isNotEmpty()) openingPosition = position
                // He went back: the window holds a complete run from an earlier word of this ayah. Only the follower's
                // own alignment can say so, and the window's reference starts at [startWord], so the alignment alone can
                // never produce the earlier word: the search back re-aligns the same tokens against the whole ayah.
                // The word this ayah is waiting at, in the AYAH's own indexing: the window's frontier is [reported] from
                // [startWord], and the two only coincide while the take's base is the ayah's first word. After a
                // correction the take is reopened at the word he got wrong, so [reported] is 0 while the ayah waits at
                // that word, and with the window's frontier the rewind could never fire at all - which is what pinned
                // every correction to the word he got wrong.
                val waiting = startWord + reported
                if (waiting > 0) {
                    // He started again from an earlier word: the online path's rollback, decided on the tokens that just
                    // arrived. It is the ONLY decision on this path. The search back used to run behind it and its answer
                    // was taken whenever this one found nothing, which brought back the furthest-back run - the behaviour
                    // that cancels words he meant to keep - through the back door. When this decision finds nothing, the
                    // answer here is no restart.
                    // The alignment is inside the frontier word: he is reciting it, so nothing below it reopens.
                    val frontierInProgress = position.alignedWord.any { it == reported }
                    val restart = PhonemeFollower.restartFrom(full, recentTokens, freshTokens, waiting, frontierInProgress)
                    // Clamped to the word the take was opened at: the restart search looks up to eight words below the
                    // frontier and knows nothing about where this take began, so without the clamp a restart could land
                    // on a word outside the window and the session would publish from a position it never tracked.
                    val back = restart?.coerceAtLeast(windowStart)
                    if (back != null && back < waiting) {
                        // The window is rebased on the word he went back to and the reference moves with it, so every
                        // word from there on is judged again from his own audio. The tokens already in the window are
                        // kept: the words he has just said are published from the new base in this same chunk, which is
                        // what carries the cursor forward again once the tracker has taken the move back.
                        startWord = back
                        units = full.fromWord(back)
                        reported = 0
                        heardWords.clear()
                        previousHeard = emptySet()
                        publishedAnything = false
                        lastWordConvicted = -1
                        // A new take for the tracker, for the same reason the resync opens one: the words this move
                        // clears are protected by the take that cleared them, and that is not the one before it.
                        takeId = takeCounter.incrementAndGet()
                        // A restart is judged on the chunk's own tokens, so the window begins where they begin: the
                        // audio from before it belongs to the recitation he has just cancelled and must not be aligned
                        // against the new base.
                        if (restart != null) {
                            tokenFrom = freshFrom
                            // The audio that produced this move is spent: keeping it would restart him again on the
                            // next chunk from the same words.
                            recentTokens = IntArray(0)
                        }
                        window = if (tokenFrom <= 0) tokens else tokens.copyOfRange(minOf(tokenFrom, tokens.size), tokens.size)
                        position = PhonemeFollower.follow(units, window, d.isFinal)
                        if (openingPosition == null && position.heardTokens.isNotEmpty()) openingPosition = position
                        emit(
                            RecognitionUpdate.Heard(
                                ayah,
                                listOf(back),
                                adoptGap = false,
                                opening = false,
                                rewindFrom = back,
                                takeId = takeId,
                            ),
                        )
                        // The pause that was heard on this chunk is spent: the position it referred to has just moved
                        // back, and carrying the flag forward would convict a word against audio that no longer
                        // belongs to the frontier.
                        silence = false
                    }
                }
                lastPosition = position
                val heardNow = position.heard
                // The correction he answers by saying the word again.
                val repeats = TakeWindow.repeatsBelow(heardNow - previousHeard, reported)
                if (repeats.isNotEmpty()) {
                    emit(RecognitionUpdate.Heard(ayah, repeats.map { it + startWord }, opening = false, takeId = takeId))
                }
                previousHeard = heardNow
                val fresh = heardNow.filter { it >= reported }
                if (fresh.isNotEmpty()) {
                    publish(ayah, reported, heardNow, startWord, opening = !publishedAnything, ownWords = units.wordCount, takeId = takeId)
                    reported = heardNow.max() + 1
                    heardWords.addAll(heardNow)
                    publishedAnything = true
                }
                // The word the text comparison failed at, reported at the word rather than at the end of the ayah.
                TakeWindow.failure(units, position)
                    ?.let { word -> emit(RecognitionUpdate.Mismatch(ayah, word + startWord)) }
                // The last word of the ayah has nothing after it, and every failure rule in the app looks forward: the
                // skipped word needs two words after it, the reached word needs to be past the heard run, the moved text
                // needs a heard word above the run. So a wrong last word can never be convicted by them, and before this
                // the pass that judged it ran when the take ended - which no longer exists. It is judged here instead,
                // on the one signal that says the word is finished rather than still being said: he has stopped
                // speaking. Judging only: the tracker still owns whether the ayah has ended.
                if (units.wordCount > 0 && (units.wordCount - 1) in position.heard) lastWordConvicted = -1
                if (silence) {
                    silence = false
                    // ONLY the last word of the ayah is judged here, as it was before 104c. 104c extended this rule to
                    // every word - it convicted the first word that did not match on a pause alone, with no requirement
                    // that he had reached it - and a red mark on a word he has not said is worse than a verdict that
                    // arrives late. Every other word is convicted only by evidence that he has moved past it: the
                    // skipped word, the alignment past the run, or the text moved past.
                    if (TakeWindow.lastWordUnheard(units, position)) {
                        val last = units.wordCount - 1
                        if (lastWordConvicted != last) {
                            lastWordConvicted = last
                            emit(RecognitionUpdate.Mismatch(ayah, last + startWord))
                        }
                    }
                }
            }
        }
        try {
            feeder.join()
            val heads = session.finish()
            chunks.join()
            // The calibrated check runs once, after the take has ended, on the final heads. The thresholds come from
            // the loaded model's calibration (never from code); only the current ayah is judged, because the engine is
            // defined for one ayah start-to-stop and the app's normal recitation is one ayah. A take that crossed
            // ayahs is judged on its last ayah, matching that definition.
            runCatching { judge(heads, ayah, full, heardWords, startWord, startWord > 0, takeId) }
            takeReported = true
            runCatching {
                session.reportRecited(
                    surah = ayahs[takeStartAyah].surah,
                    ayahFrom = ayahs[takeStartAyah].ayah,
                    ayahTo = ayahs[ayah].ayah,
                )
            }
        } finally {
            events.cancel()
            feeder.cancel()
            chunks.cancel()
            // Finish before cancelling, and do it outside cancellation: the engine will not open another session while
            // this one is still open, and a bare cancel() does not wait for it to close. Bounded, because a close that
            // never returns must not hold the microphone for ever. A cancelled take still reports its range (the user
            // stopped the recitation); it just has no final heads for the engine.
            withContext(NonCancellable) {
                if (!takeReported) {
                    takeReported = true
                    runCatching {
                        session.reportRecited(
                            surah = ayahs[takeStartAyah].surah,
                            ayahFrom = ayahs[takeStartAyah].ayah,
                            ayahTo = ayahs[ayah].ayah,
                        )
                    }
                }
                runCatching { withTimeoutOrNull(2_000) { session.finish() } }
                session.cancel()
                SessionGuard.closed()
            }
        }
    }

    /** Reveals the words heard in this ayah. Positions only, never text. */
    private suspend fun publish(
        ayahIndex: Int,
        from: Int,
        heard: Set<Int>,
        startWord: Int,
        opening: Boolean,
        ownWords: Int,
        takeId: Long,
    ) {
        // Nothing outside this ayah is ever published, whatever the alignment reaches. The lookahead still runs, but
        // only so a crossing can be detected and the boundary cut exactly: its words are never marked here or anywhere
        // else, and the next ayah is entered only when the tracker itself finishes this one.
        val words = heard.filter { it in 0 until ownWords && it >= from }.sorted().map { it + startWord }
        if (words.isEmpty()) return
        emit(RecognitionUpdate.Heard(ayahIndex, words, opening = opening, takeId = takeId))
    }

    /**
     * The calibrated check, over the take that just ended. Only complete ayat are judged, and the joining words between
     * two ayat are left alone: the vendor describes per-ayah use, and the concatenation is our extension.
     */
    private suspend fun judge(
        heads: TajweedHeads,
        ayahIndex: Int,
        units: AyahUnits,
        heard: Set<Int>,
        startWord: Int,
        openingLost: Boolean,
        takeId: Long,
    ) {
        val json = model.calibration?.json ?: return
        // The context the take actually ran in: the calibration is keyed by it, and a wrong key means no thresholds at
        // all, which would silently judge nothing.
        val cal = CalibrationJson.parse(json, CONTEXT) ?: return
        val final = heads.headOf(LOG_PROBS) ?: return
        val inter = heads.headOf(INTER1) ?: return
        val timing = heads.headOf(TIMING) ?: return
        val found = ArrayList<Finding>()
        found += FeedbackEngine.sounds(units, final, inter, cal, experimental())
        FeedbackEngine.spans(units, timing)?.let { found += FeedbackEngine.madd(units, it, cal, experimental()) }
        // Only what was actually said counts, and the word numbers go back to the ayah's own numbering: the tracker
        // knows nothing about where this take resumed.
        // Only words he actually said can be findings, and a take that lost its opening word cannot convict it: the
        // heads cover audio that began in the middle of it, and that is the one thing the check is not fitted for.
        val mine = found
            .filter { TakeWindow.counts(it.word, heard) && !(openingLost && it.word == 0) }
            .map { it.shifted(-startWord) }
        // Always, even when nothing was found: this is the take's verdict, and it is what turns the words he recited
        // correctly green. Silence here would leave a clean ayah colourless.
        emit(RecognitionUpdate.Findings(ayahIndex, mine, takeId))
    }

    private fun TajweedHeads.headOf(name: String): Head? = this[name]?.let { Head(it.frames, it.classes, it.values) }

    private fun Finding.shifted(by: Int): Finding = when (this) {
        is Finding.Sound -> Finding.Sound(unit, word - by, status, cls, score, expected, heard)
        is Finding.MaddLength -> Finding.MaddLength(unit, word - by, status, heardCount, allowed)
    }

    private companion object {
        /** How much audio a boundary may carry into the next take: two seconds of microphone samples. */
        const val PRE_ROLL_MS = 2000
        val PRE_ROLL_SAMPLES: Int get() = Microphone.sampleRate / 1000 * PRE_ROLL_MS
        /** The context is fixed so the thresholds read are the thresholds the take was run under. */
        const val CONTEXT = "c16_l64"
        /** How long a new run waits for a previous one to close its engine session before it gives up and says so. */
        const val SESSION_CLOSE_WAIT_MS = 2_500L
        const val LOG_PROBS = "log_probs"
        const val INTER1 = "inter1_log_probs"
        const val TIMING = "timing_log_probs"
        val HEADS = listOf(LOG_PROBS, INTER1, TIMING, "attr_qalqalah", "gem")
    }
}
