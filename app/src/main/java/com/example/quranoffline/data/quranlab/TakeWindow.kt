package com.example.quranoffline.data.quranlab

/**
 * One ayah per take: the judgement is about the ayah the reciter is in, and nothing else.
 *
 * The calibrated check runs over the whole take's heads, so its reference must be the text the take was spoken against.
 * Building that reference from several ayat is what made a mistake in the middle of the second ayah come back as an
 * accusation on the first word of the first: the reference was not the text of what was said. So a take covers exactly
 * one ayah, and it ends when that ayah's last word has been heard — no silence needed, no waiting, and the next take
 * starts on the next ayah.
 */
object TakeWindow {

    /** The take is over: every word of this ayah has been heard. The next take starts on the next ayah. */
    fun completed(heard: Int, ayahWords: Int): Boolean = ayahWords > 0 && heard >= ayahWords

    /**
     * Whether a finding counts: only on a word that was actually said. A word past the last one heard was never recited,
     * so it is not a mistake and nothing is shown for it.
     */
    fun counts(word: Int, heard: Int): Boolean = word in 0 until heard

    /**
     * The same rule against the words actually heard. A take that began at a boundary can have heard the second word
     * and not the first, so the heard words are a set, not a run, and a word that was never heard is never a finding.
     */
    fun counts(word: Int, heard: Set<Int>): Boolean = word in heard

    /**
     * A take also ends when the recitation has moved past a word it never matched: the follower reports that word as
     * skipped once the words after it are heard. Ending there means the verdict, the shade and the correction arrive at
     * that word instead of at the end of the ayah — which is the point, since the learner has to be able to carry on
     * after the mistake.
     *
     * This is a deliberate departure from the vendor's "one ayah, start to stop": a take cut short at the first word the
     * text does not match is outside the thresholds' fit, and its flags are unmeasured on real recordings. It is here
     * because waiting for the end of the ayah made the correction useless, and it is recorded as a risk rather than
     * presented as measured.
     */
    fun endsAtFailure(skippedWord: Int?): Boolean = skippedWord != null

    /**
     * The second failure signal, and the one that needs no timing: the text has moved past the expected word. If a word
     * after it was heard while it was not, then it failed — whether it was mispronounced, skipped or replaced — and the
     * take ends there so the verdict and the correction arrive at that word.
     */
    fun textMovedPast(expectedWord: Int, heardWords: Set<Int>): Boolean = heardWords.any { it > expectedWord }

    /**
     * The failure the follower itself sees: the alignment has reached a word past the run of words that matched from
     * the start. That is the state in which the app refuses to go on, and it is the moment to cut the take — the word
     * failed, so its verdict and its correction belong there, not at the end of the ayah.
     */
    fun expectedWordFailed(heardWords: Int, reachedWord: Int): Boolean = reachedWord > heardWords

    /**
     * The recitation has moved through the whole of this ayah's reference and into what follows it: the alignment
     * consumed the ayah's last unit, so the words arriving now are the next ayah's, not words past the end of this one.
     *
     * That is a boundary, not a mistake. The take ends here and the next one starts on the next ayah at its first word,
     * so the boundary is never judged against the ayah he has just finished. A word that really did differ is still
     * reported by [failure] in the same chunk, so a boundary can never hide a mismatch.
     */
    /** Where this take's own audio begins, in the engine's own clock: the carry's length in milliseconds. */
    fun carryMs(preRollSamples: Int, sampleRate: Int): Long = preRollSamples * 1000L / sampleRate

    /**
     * The take's own position, with everything the carry put into it taken back out.
     *
     * A take opened with a carry contains the finished ayah's tail, and the aligner matches that tail to the first
     * word of this ayah for free - a match costs nothing where an insertion costs one, so it always does. A word heard
     * that way was not said in this ayah, and it must reach no verdict either: not the heard set, not the run of words
     * heard from the start, not the word the alignment reached, not the text compared for a single word. So the carry
     * is removed once, here, and everything downstream reads this position instead of the raw one.
     *
     * The test is on the token's END, not its start. Engine times are quantised to 40 ms frames, and a token that
     * begins just before the boundary and ends after it carries his own audio inside the take; the measured end is
     * exact evidence where a frame of slack would be a guess. A word survives when any token matched to it survives,
     * which is what keeps the word the carry was added for: the carry exists so that a word whose onset fell in the
     * previous take is still heard here.
     *
     * [tokenEndMs] has one entry per token of [position.alignedWord], bars and blanks already dropped, and [preRollMs]
     * is where this take's own audio begins.
     */
    fun withoutCarried(
        position: PhonemeFollower.Position,
        tokenEndMs: LongArray,
        preRollMs: Long,
    ): PhonemeFollower.Position {
        if (preRollMs <= 0L || position.alignedWord.isEmpty()) return position
        val aligned = position.alignedWord.copyOf()
        var dropped = false
        for (k in aligned.indices) {
            if (aligned[k] < 0) continue
            if (tokenEndMs.getOrElse(k) { Long.MAX_VALUE } >= preRollMs) continue
            aligned[k] = -1
            dropped = true
        }
        if (!dropped) return position
        val heard = HashSet<Int>()
        var reached = -1
        for (w in aligned) {
            if (w < 0) continue
            heard.add(w)
            if (w > reached) reached = w
        }
        // The alignment's own verdict on a word still wins: nothing is made heard here, only taken away.
        heard.retainAll(position.heard)
        var run = 0
        while (run in heard) run++
        val skipped = position.skippedWord?.takeIf { it == run && (it + 1) in heard && (it + 2) in heard }
        return PhonemeFollower.Position(heard, run, skipped, reached, position.heardTokens, aligned)
    }

    /**
     * The same removal, from the chunk as the session receives it: the chunk's token ids and token ends, bars and blanks
     * included, and the carry's length in samples. The session calls this and nothing else, so the rule and the mapping
     * that feeds it are one function, and a test can hand it the chunk the engine actually produces.
     */
    fun ownAudio(
        position: PhonemeFollower.Position,
        tokenIds: IntArray,
        tokenLastMs: LongArray,
        preRollSamples: Int,
        sampleRate: Int,
    ): PhonemeFollower.Position {
        val preRollMs = carryMs(preRollSamples, sampleRate)
        if (preRollMs <= 0L) return position
        val ends = LongArray(tokenIds.count { it != Tok.BAR && it != Tok.BLANK })
        var at = 0
        for (k in tokenIds.indices) {
            if (tokenIds[k] == Tok.BAR || tokenIds[k] == Tok.BLANK) continue
            ends[at++] = tokenLastMs.getOrElse(k) { Long.MAX_VALUE }
        }
        val own = withoutCarried(position, ends, preRollMs)
        // Nothing of the take's own audio was put on a word: the whole chunk was the carry. The filtered position then
        // holds no tokens at all, which is the truth about this take's own audio and stops any verdict being built on
        // the finished ayah's tail - failure() returns nothing when there is nothing heard.
        return if (own.alignedWord.isNotEmpty() && own.alignedWord.none { it >= 0 }) own.copy(heardTokens = IntArray(0)) else own
    }

    /**
     * Words the take has already published past, that the alignment has just heard again. Only words below the
     * frontier, so this can never carry a word forward and can never be a first hearing: a word below the frontier has
     * been through the tracker already. The tracker acts on it only when that word is currently convicted, so a repeat
     * of a word that is merely unheard changes nothing, and the rule that no word is passed unheard still holds.
     */
    fun repeatsBelow(newlyHeard: Set<Int>, reported: Int): List<Int> =
        newlyHeard.filter { it in 0 until reported }.sorted()

    fun crossedTheBoundary(reachedWord: Int, ayahWords: Int): Boolean = ayahWords > 0 && reachedWord >= ayahWords

    /**
     * The last word of the ayah, judged at the one moment it can be: he has stopped speaking and the word was reached
     * but never heard.
     *
     * Every other failure rule looks forward - the skipped word needs two words after it, the reached word needs to be
     * past the heard run, the moved text needs a heard word above the run - and the last word has nothing after it, so
     * none of them can ever fire there. This is that judgement and nothing else: it does not decide that the ayah has
     * ended, which stays the tracker's.
     */
    fun lastWordUnheard(expected: AyahUnits, position: PhonemeFollower.Position): Boolean {
        val words = expected.wordCount
        if (words <= 0) return false
        val last = words - 1
        val reached = position.reachedWord >= last || position.alignedWord.any { it == last }
        if (!reached || last in position.heard) return false
        // Not convicted when the word's own tokens make it heard. The alignment ends its prefix at the FIRST minimum of
        // the edit distance, so when the cost ties it never takes the longer prefix, and the last unit of a word he stops
        // on is left as an insertion. His own audio still holds it: the tokens from the first one put on this word to the
        // end of the take are the word as he said it, so the same definition of heard is asked of them.
        return !heardOnItsOwnTokens(expected, position, last)
    }

    /**
     * Whether [word] is heard by [PhonemeFollower.wordHeard] measured on its own audio: the tokens the alignment put on
     * it, plus the trailing tokens it discarded as insertions, against the word's own units. Read-only: it changes no
     * position and no verdict of its own.
     *
     * The tail is the word's because this is the last word: nothing follows it in this ayah, so a trailing insertion can
     * only be the part of it the alignment failed to place.
     */
    fun heardOnItsOwnTokens(expected: AyahUnits, position: PhonemeFollower.Position, word: Int): Boolean {
        val want = expected.unitsFor(word)
        if (want.isEmpty()) return false
        val first = position.alignedWord.indexOfFirst { it == word }
        if (first < 0 || first >= position.heardTokens.size) return false
        val own = position.heardTokens.copyOfRange(first, position.heardTokens.size)
        val (hits, consonantsHit) = PhonemeFollower.counts(want, own)
        return PhonemeFollower.wordHeard(want.size, hits, PhonemeFollower.consonantsIn(want), consonantsHit)
    }


    /**
     * Whether the tokens a take opened with are a later word of this ayah rather than its first. That is the signature
     * of a boundary that fell inside a word and took the first word's audio with it: the follower then sees the second
     * word as the take's opening. It is the only evidence the app has for that, and it is enough to tell a lost opening
     * from a wrong one, because a wrong first word does not come out as the text of a later word.
     */
    /**
     * Whether this take's opening audio was truncated at a boundary, on the evidence of the tokens themselves: they are
     * the beginning of a longer later word (the take opened inside a later word), or they are the tail of the ayah's
     * first word (the take opened inside that word, which is the common shape, since the audio lost at a boundary is the
     * beginning of the next ayah's first word).
     *
     * Accepted trade, stated so it is not discovered: a genuinely wrong first word that happens to be the tail of the
     * right one comes back uncertain rather than red.
     */
    fun openingWasLost(expected: AyahUnits, position: PhonemeFollower.Position): Boolean =
        openingIsALaterWord(expected, position) || openingIsTheTailOfTheFirstWord(expected, position)

    /**
     * The tokens heard are the end of the first word with its beginning gone with the boundary.
     *
     * A chunk is a third of a second, so what arrives at a boundary is usually the tail of the first word AND the word
     * after it, not a strict tail. What a lost opening leaves is therefore one exact shape: the heard tokens BEGIN with
     * a proper suffix of the word, and may run on past the word's end into the next one. So there must be an s above 0
     * with heard[0 until size - s] equal to first[s until size].
     *
     * This is deliberately not "the word's last unit is somewhere in what was heard": a first word said with a wrong
     * opening phoneme and the right ending is a learner's everyday error on the first word of every new ayah, and it
     * has to come back red. The one trade: a wrong word that happens to equal a suffix of the right word is excused,
     * which is the trade already stated for the boundary.
     */
    private fun openingIsTheTailOfTheFirstWord(expected: AyahUnits, position: PhonemeFollower.Position): Boolean {
        val heard = position.heardTokens
        val first = expected.unitsFor(0)
        if (heard.isEmpty() || first.size < 2) return false
        for (s in 1 until first.size) {
            val suffix = first.size - s
            if (heard.size < suffix) continue
            if (heard.copyOfRange(0, suffix).contentEquals(first.copyOfRange(s, first.size))) return true
        }
        return false
    }

    /**
     * Where the finished ayah ends and the next one begins, in the engine's milliseconds.
     *
     * The onset of the first unit the follower aligned PAST the ayah is the boundary: that unit belongs to the next
     * ayah, so the audio from there is the next ayah's own opening. The end of the last token inside the ayah is not
     * the boundary, because the model settles late and that token's last frame comes before the end of the word's
     * audio: carrying from there hands the next take the tail of the finished ayah in front of its first word, and the
     * calibrated check then convicts that word on audio that is not its own.
     *
     * When no token has been aligned past the ayah yet, the end of the last token inside it is the best evidence there
     * is; when there is no token at all, the chunk's own start.
     */
    fun boundaryMs(
        alignedWord: IntArray,
        firstMs: LongArray,
        lastMs: LongArray,
        ayahWords: Int,
        chunkStartMs: Long,
    ): Long {
        var firstPast = -1L
        var lastInside = -1L
        for (i in alignedWord.indices) {
            val word = alignedWord[i]
            if (word >= ayahWords) {
                if (firstPast < 0) firstPast = firstMs.getOrElse(i) { -1L }
            } else if (word >= 0) {
                lastInside = maxOf(lastInside, lastMs.getOrElse(i) { -1L })
            }
        }
        return when {
            firstPast >= 0 -> firstPast
            lastInside >= 0 -> lastInside
            else -> chunkStartMs
        }
    }

    /**
     * The words a publish carries, split at the ayah boundary: the ones that belong to the take's own ayah, and the
     * ones the alignment reached in the next ayah, already renumbered to that ayah's own word indices.
     *
     * With the lookahead on, one take can hear past its ayah's end, and those words belong to the next ayah, not to
     * this one. Handing them to the tracker under this ayah's index would put them out of range, and dropping them is
     * how the first word of the next ayah stopped being heard.
     */
    fun splitHeard(words: List<Int>, ownWords: Int): Pair<List<Int>, List<Int>> {
        if (ownWords <= 0) return emptyList<Int>() to words
        val own = words.filter { it in 0 until ownWords }
        val next = words.filter { it >= ownWords }.map { it - ownWords }
        return own to next
    }

    /** A chunk of microphone audio with the absolute index of its first sample in this session's stream. */
    data class BufferedAudio(val startSample: Int, val samples: FloatArray)

    /**
     * The audio a take has pushed, in the session's own sample timeline, so the boundary can be cut out of it.
     *
     * The timeline starts at the audio the take was handed when it opened, which is the carry from the boundary
     * before it. That carry is real audio and the engine's milliseconds count it, so the window starts at the carry's
     * length and not at zero: starting at zero would put every boundary that many samples too late, in this take and in
     * every take after it, because each one inherits the offset from the last.
     */
    class AudioWindow(originSamples: Int, private val maxSamples: Int) {
        private val entries = ArrayDeque<BufferedAudio>()

        /** The absolute index the next pushed sample will have. */
        var pushed = originSamples
            private set

        fun add(samples: FloatArray) {
            entries.addLast(BufferedAudio(pushed, samples))
            pushed += samples.size
            while (entries.size > 1 && pushed - entries.first().startSample > maxSamples) entries.removeFirst()
        }

        /** The audio at or after [boundarySample], cut out of the chunks that straddle it. */
        fun carryAfter(boundarySample: Int): List<FloatArray> = TakeWindow.carryAfter(entries.toList(), boundarySample)
    }

    /** The engine reports milliseconds; the buffer counts samples. */
    fun sampleForMs(ms: Long, sampleRate: Int): Int =
        ((ms.coerceAtLeast(0L) * sampleRate) / 1000L).toInt()

    /**
     * The audio from the boundary onwards, plus the whole chunk that straddles it.
     *
     * The boundary is an estimate from the token times, and the next ayah's first word can begin before it: the onset
     * of that word is then in audio that a clean cut would throw away, and the take that has to hear the word would
     * never receive it. So the straddling chunk is carried whole. The finished ayah's tail that comes with it is not a
     * danger: the alignment sees it in front of word 0 as insertions, and an insertion never counts as a word heard, so
     * it cannot mark anything. The cost is at most one chunk of audio, and the thing it buys is that the first word of
     * the next ayah is audible at all.
     */
    fun carryAfter(buffer: List<BufferedAudio>, boundarySample: Int): List<FloatArray> {
        if (buffer.isEmpty() || boundarySample < 0) return emptyList()
        val out = ArrayList<FloatArray>(buffer.size)
        for (entry in buffer) {
            val end = entry.startSample + entry.samples.size
            if (end <= boundarySample) continue
            // Whole, never cut: the word that follows the boundary may start inside this chunk.
            out.add(entry.samples)
        }
        return out
    }

    fun openingIsALaterWord(expected: AyahUnits, position: PhonemeFollower.Position): Boolean {
        val heard = position.heardTokens
        if (heard.isEmpty()) return false
        // Bounded on purpose. Quranic Arabic repeats words inside an ayah and many words share an opening, so a later
        // word of the same length as what was heard proves nothing and is not considered at all: that is the case in
        // which a wrong first word would otherwise be excused by a word it merely resembles. Only the earliest later
        // word that runs longer than what was heard, and whose beginning is exactly what was heard, counts: that is a
        // take which opened inside a word and cannot speak for the word before it.
        for (word in 1 until expected.wordCount) {
            val want = expected.unitsFor(word)
            if (want.isEmpty() || want.size <= heard.size) continue
            if (want.copyOf(heard.size).contentEquals(heard)) return true
        }
        return false
    }

    /**
     * The word the next take starts at. After a crossing it is the new ayah's first word, so nothing between the
     * boundary and where the tracker happens to be is left unjudged; after a take cut by silence it is the word the
     * reciter stopped at, in the same ayah, and he carries on from there rather than repeating the ayah.
     */
    fun startWordForTake(crossed: Boolean, trackerWord: Int): Int =
        if (crossed) 0 else trackerWord.coerceAtLeast(0)

    /**
     * When the take ends. With the experimental option off it ends at the ayah's last word, as it always has. With it on
     * it ends after every word, so a verdict arrives at the word — at the cost the option's own warning names.
     */
    /** Whether the take closes now, or stays open one more chunk so the next ayah's onset can arrive. */
    enum class TakeEnd { STAY_OPEN, CLOSE }

    /**
     * The take must not close on its own last word when the next ayah is in the alignment: the next ayah's first word
     * begins in the audio just after that word, and closing there throws that audio away, so the crossing can never be
     * heard and the next take opens inside the word. So it stays open for exactly one more chunk, which is the audio
     * the onset can be in, and closes on the next one whether or not it arrived: the verdict waits one chunk at most,
     * and the word he just said is already coloured, because words are published as they are heard.
     */
    fun takeEnd(ownWordsHeard: Boolean, crossed: Boolean, chunksSinceLastWord: Int, lookahead: Boolean): TakeEnd = when {
        crossed -> TakeEnd.CLOSE
        !ownWordsHeard -> TakeEnd.STAY_OPEN
        !lookahead -> TakeEnd.CLOSE
        chunksSinceLastWord < 1 -> TakeEnd.STAY_OPEN
        else -> TakeEnd.CLOSE
    }

    fun endsAfterThisWord(perWord: Boolean, heard: Int, ayahWords: Int): Boolean =
        (perWord && heard > 0) || completed(heard, ayahWords)

    /**
     * Whether [word] failed, by the one definition of "heard" the follower itself uses.
     *
     * This used to compare the tokens heard for the word with its units for exact equality, and that was a second,
     * stricter gate on the same question: the follower accepted a word with tolerance, the failure rule re-decided it
     * with byte equality, and the conviction won because it paints. A word that is heard is never convicted here.
     */
    fun wordFailed(expected: AyahUnits, position: PhonemeFollower.Position, word: Int): Boolean {
        val want = expected.unitsFor(word)
        if (want.isEmpty()) return false
        return !PhonemeFollower.wordHeard(expected, position, word)
    }

    /**
     * The word the text comparison failed at, or null. One decision, in one place, so the rule that runs is the rule
     * the owner stated: the alignment's movement only says when to look — it moves for a repeated word too — and the
     * comparison of the two texts decides.
     *
     * Nothing heard is not a mismatch: with no tokens there is nothing to compare, the take is not cut, and no signal
     * is sent. A take that ends in silence with no word heard keeps listening instead of restarting behind a still page.
     */
    fun failure(
        expected: AyahUnits,
        position: PhonemeFollower.Position,
        /**
         * Whether the take's opening tokens are this ayah's opening words. After a boundary they may not be: the audio
         * of the first word can have gone to the take that was finishing, so the tokens the follower sees first belong
         * to a later word. The first word of such a take can be uncertain, but it can never be convicted on that.
         */
        judgeFirstWord: Boolean = true,
        /**
         * The carry supplied the words the alignment heard from the start and the filter took them back out, so this
         * take never heard its own opening. The first word cannot be convicted on audio that belonged to the ayah he
         * had just finished.
         */
        openingOnlyFromCarry: Boolean = false,
        /**
         * The take opened with a carry, so the first word is decided on his own tokens alone. The carry can only supply
         * the beginning of that word - the audio before the boundary - so what he said himself must be the end of it.
         * Matching the end is the word, said, whatever the carry's tail did in front of it; matching nothing that ends
         * the word is a failure; and his own tokens missing altogether means the word cannot be judged at all.
         */
        openingOnOwnAudioOnly: Boolean = false,
    ): Int? {
        if (position.heardTokens.isEmpty()) return null
        if (openingOnOwnAudioOnly) {
            val want = expected.unitsFor(0)
            val own = position.heardTextFor(0)
            if (want.isEmpty() || own.isEmpty()) return null
            // Any contiguous run of the word's units, not only its end: the take can close while he is still inside the
            // word, and then what he said is the beginning of it. A run of it anywhere is the word, being said; a run of
            // nothing that is in the word is a failure; and none of his audio on it at all is not judged.
            for (at in 0..(want.size - own.size)) {
                if (own.contentEquals(want.copyOfRange(at, at + own.size))) return null
            }
            return 0
        }
        val moved = endsAtFailure(position.skippedWord) ||
            expectedWordFailed(position.heardWords, position.reachedWord) ||
            textMovedPast(position.heardWords, position.heard)
        val openingTruncated = !judgeFirstWord && openingWasLost(expected, position)
        if (moved) {
            val word = position.heardWords
            if (word !in 0 until expected.wordCount) return null
            // The opening word of a take that began at a boundary cannot be convicted when the audio of this ayah's
            // first word went to the take that was finishing and the tokens seen first belong to a later word. Uncertain
            // is the honest answer there. When the tokens are not a later word, the first word was heard and it is
            // judged like any other: a wrong word at the boundary is still a wrong word.
            if (word == 0 && (openingTruncated || openingOnlyFromCarry)) return null
            return if (wordFailed(expected, position, word)) word else null
        }
        return if (openingTruncated || openingOnlyFromCarry) null else firstWordFailure(expected, position)
    }

    /**
     * The first word of the take, when the recitation opened on a different word: the alignment drops the tokens that
     * match nothing, so on that one word it has nothing to say and the tokens themselves do. A word still being spoken
     * is the beginning of the expected word and is left alone; a whole different word there is a mismatch at the first
     * word — the owner's rule, which has no exception for the word he starts on.
     */
    private fun firstWordFailure(expected: AyahUnits, position: PhonemeFollower.Position): Int? {
        if (position.heardWords != 0 || expected.wordCount == 0) return null
        val want = expected.unitsFor(0)
        if (want.isEmpty()) return null
        val heard = position.heardTokens
        // Less than a word's worth heard is him inside the word, not past it.
        if (heard.size < want.size) return null
        // The same definition of heard the follower uses, not an exact comparison of the opening tokens: a first word
        // recited with its madd held long puts its extra vowel token inside the word, and comparing the first size
        // tokens against the word convicted it for the extra token.
        return if (PhonemeFollower.wordHeard(expected, position, 0)) null else 0
    }

    /** What a finished take reports. */
    sealed interface Verdict {
        /** The text comparison failed at [word]: the word is shaded and the expected word is played. */
        data class TextMismatch(val word: Int) : Verdict

        /** The calibrated check over the take that just ended. */
        object Calibrated : Verdict
    }

    /**
     * What the take reports, in the order it reports it. The order is the rule: the page plays one correction at a
     * time, so the mismatch goes first and keeps the slot. Reported the other way round, a calibrated correction would
     * take it and the mismatch — the one the owner asked for — would be dropped.
     */
    fun verdicts(mismatchWord: Int?): List<Verdict> =
        if (mismatchWord == null) listOf(Verdict.Calibrated)
        else listOf(Verdict.TextMismatch(mismatchWord), Verdict.Calibrated)
}
