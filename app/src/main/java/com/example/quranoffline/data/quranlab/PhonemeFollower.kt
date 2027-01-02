package com.example.quranoffline.data.quranlab

/**
 * Live position from decoded tokens. It only reveals words that were heard; it never calls a word wrong.
 * [heardWords] is the length of the unbroken run of heard words; [skippedWord] is a candidate only.
 */
object PhonemeFollower {
    /**
     * [heardWords] is the run of words matched from the start; [reachedWord] is the word of the last unit the alignment
     * reached. When [reachedWord] is past [heardWords], the expected word was not matched while the recitation went on
     * past it: that word failed, and the take is cut there.
     */
    data class Position(
        val heard: Set<Int>,
        val heardWords: Int,
        val skippedWord: Int?,
        val reachedWord: Int = -1,
        /** The tokens the alignment consumed, in the order they were heard; bars and blanks dropped. */
        val heardTokens: IntArray = IntArray(0),
        /** For each heard token, the expected word the alignment put it on, or -1 when it was an insertion. */
        val alignedWord: IntArray = IntArray(0),
    ) {
        /**
         * The text heard for [word]: the tokens the alignment put on it, in order. Empty when nothing was heard for it,
         * which is a word the recitation skipped or never reached.
         */
        fun heardTextFor(word: Int): IntArray {
            var count = 0
            for (k in alignedWord.indices) if (alignedWord[k] == word) count++
            if (count == 0) return IntArray(0)
            val out = IntArray(count)
            var at = 0
            for (k in alignedWord.indices) if (alignedWord[k] == word) { out[at++] = heardTokens[k] }
            return out
        }
    }

    /**
     * The word he started again from, judged on the tokens of the last few chunks.
     *
     * The online path decides this from a stable token: any earlier word of the same ayah that matches what he said rolls
     * the cursor back to it (RecitationProgressTracker.acceptStableToken, the rollbackMatch branch), everything from that
     * word on is cancelled and everything before it kept. The device path had no counterpart, and the window's alignment
     * cannot supply one: the run from the ayah's first word is complete as well, so a furthest-back search takes a word
     * he meant to keep.
     *
     * Two things decide it, and both are measured facts about this corpus rather than guesses:
     * - [recent] is the tokens of the last several chunks, not one chunk. A chunk is 320 ms and the median word of the
     *   reference recitation is 1070 ms, with only 3% of words under 320 ms, so a word almost never fits in a single
     *   chunk: deciding on one chunk means the feature fires for about one word in thirty.
     * - the word must END at the end of [recent]: it is the last thing he said, not a word that happens to sit somewhere
     *   in the buffer from earlier recitation. Without that anchor a normal recitation would restart on every chunk,
     *   because the words he has just said correctly are all in the buffer.
     *
     * Every ambiguous case resolves to NO restart, because a restart he did not ask for wipes words he said correctly:
     * - [frontierInProgress] means the alignment is inside the frontier word, so he is reciting it and nothing below it
     *   may reopen - this is the bound that protects continuous recitation, and it is the alignment's own evidence rather
     *   than a single matching phoneme;
     * - the newest chunk opening with two or more units of the frontier word's tail is the same statement on the raw
     *   tokens, for the case where a chunk boundary falls inside the frontier word;
     * - a single token is not evidence of a word, either as a target or as a guard;
     * - an earlier word whose units sit inside the frontier word's units (identical spelling included) never counts,
     *   because the Quran repeats the same spelling constantly.
     */
    fun restartFrom(
        expected: AyahUnits,
        recent: IntArray,
        opening: IntArray,
        frontier: Int,
        frontierInProgress: Boolean,
    ): Int? {
        if (frontier <= 0 || frontierInProgress) return null
        val got = recent.filter { it != Tok.BAR && it != Tok.BLANK }.toIntArray()
        if (got.isEmpty()) return null
        val head = opening.filter { it != Tok.BAR && it != Tok.BLANK }.toIntArray()
        // No new real token since the last chunk: nothing was said that a restart could be, and the buffer's tail is
        // whatever was accepted before it. A pause on a word boundary is exactly this - the frontier has moved on, the
        // buffer still ends at the word he finished, the suffix guard has nothing to test, the alignment has nothing to
        // align, and without this the anchor matches the word he just said and cancels it. Blunt, and first, so no later
        // branch can reach past it.
        if (head.isEmpty()) return null
        val frontierUnits = expected.unitsFor(frontier)
        // The newest audio opens with a real part of the word he is on: he is reciting forward.
        if (frontierUnits.size >= 2 && head.isNotEmpty()) {
            for (from in 0..(frontierUnits.size - 2)) {
                val tail = frontierUnits.copyOfRange(from, frontierUnits.size)
                val len = minOf(tail.size, head.size)
                if (len >= 2 && head.copyOf(len).contentEquals(tail.copyOf(len))) return null
            }
        }
        // Nearest earlier word that ENDS at the end of what he has just said. The whole ayah, since he asked for any
        // earlier word in it and ayat longer than eight words are ordinary.
        for (w in (frontier - 1) downTo 0) {
            val want = expected.unitsFor(w)
            if (want.size < 2 || got.size < want.size) continue
            if (frontierUnits.isNotEmpty() && sitsInside(want, frontierUnits)) continue
            if (got.copyOfRange(got.size - want.size, got.size).contentEquals(want)) return w
        }
        return null
    }

    /** True when [needle] appears contiguously in [haystack]. */
    private fun sitsInside(needle: IntArray, haystack: IntArray): Boolean {
        if (needle.isEmpty() || needle.size > haystack.size) return false
        for (at in 0..(haystack.size - needle.size)) {
            if (haystack.copyOfRange(at, at + needle.size).contentEquals(needle)) return true
        }
        return false
    }

    /** The rule a word before the one being spoken has always had: every unit of a short word, 70% of a long one. */
    fun enough(size: Int, hits: Int, threshold: Double = 0.7): Boolean =
        if (size <= 3) hits == size else hits >= size * threshold

    /**
     * The one definition of "this word was heard", for the word he is speaking: every unit of it, or every CONSONANT of
     * it with at most one unit missing. One unit of give is what a madd needs - held longer its extra tokens arrive as
     * insertions, held shorter or cut by one count it leaves one unit unmatched. Anything more - a wrong or dropped
     * consonant, two units off, a word that is not this word - still fails.
     *
     * [follow] accepts the word being spoken with this, and [TakeWindow.failure] refuses to convict a word with it, so
     * the two cannot disagree. That is what was broken: the follower accepted a word with tolerance and the failure
     * rule re-decided it with exact equality, and the conviction won because it paints.
     *
     * WHAT IT COSTS, stated where the rule lives: at the unit level a madd held one count short and a madd dropped
     * altogether are the same one missing unit, so a word whose only error is one missing vowel passes, and a two-unit
     * word with a single consonant (ما, لا) passes on that consonant alone.
     */
    fun wordHeard(size: Int, hits: Int, consonants: Int, consonantsHit: Int): Boolean {
        if (size <= 0) return false
        if (hits == size) return true
        return consonants > 0 && consonantsHit == consonants && hits >= size - 1
    }

    /**
     * The units of [want] matched by [got], in the order they were heard - the pairing the alignment's traceback makes -
     * and how many of those matched units are consonants. Shared by the per-word readers of [wordHeard] so the numbers a
     * verdict is made on are the numbers the diagnostic prints.
     */
    fun counts(want: IntArray, got: IntArray): Pair<Int, Int> {
        val hit = BooleanArray(want.size)
        var at = 0
        var hits = 0
        for (token in got) {
            var k = at
            while (k < want.size && want[k] != token) k++
            if (k < want.size) {
                hit[k] = true
                hits++
                at = k + 1
            }
        }
        var consonantsHit = 0
        for (k in want.indices) if (hit[k] && Tok.isConsonant(want[k])) consonantsHit++
        return hits to consonantsHit
    }

    fun consonantsIn(want: IntArray): Int = want.count { Tok.isConsonant(it) }

    /**
     * The same definition, measured on the tokens the alignment put on one word: [Position.heardTextFor] against the
     * word's own units. It is the failure rule's reader of [wordHeard]; the numbers it measures are the numbers the
     * follower measured.
     */
    fun wordHeard(expected: AyahUnits, position: Position, word: Int): Boolean {
        val want = expected.unitsFor(word)
        if (want.isEmpty()) return false
        val (hits, consonantsHit) = counts(want, position.heardTextFor(word))
        return wordHeard(want.size, hits, consonantsIn(want), consonantsHit)
    }

    fun follow(expected: AyahUnits, decoded: IntArray, takeIsOver: Boolean = false, threshold: Double = 0.7): Position {
        val got = decoded.filter { it != Tok.BAR && it != Tok.BLANK }.toIntArray()
        val want = expected.units
        val n = got.size
        val m = want.size
        if (n == 0 || m == 0) return Position(emptySet(), 0, null)
        // Edit distance; all of `got` is consumed, `want` may end anywhere (the reciter is mid-ayah).
        val d = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) d[i][0] = i
        for (j in 0..m) d[0][j] = j
        for (i in 1..n) for (j in 1..m) {
            d[i][j] = minOf(
                d[i - 1][j - 1] + if (got[i - 1] == want[j - 1]) 0 else 1,
                d[i - 1][j] + 1,
                d[i][j - 1] + 1,
            )
        }
        var end = 0
        for (j in 1..m) if (d[n][j] < d[n][end]) end = j
        val hit = BooleanArray(m)
        // Which expected word each heard token was put on, so the text of a single word can be compared on its own.
        val aligned = IntArray(n) { -1 }
        var i = n
        var j = end
        while (i > 0 && j > 0) {
            val same = got[i - 1] == want[j - 1]
            when {
                d[i][j] == d[i - 1][j - 1] + (if (same) 0 else 1) -> {
                    if (same) hit[j - 1] = true
                    aligned[i - 1] = expected.wordOf[j - 1]
                    i--
                    j--
                }
                d[i][j] == d[i - 1][j] + 1 -> i--
                else -> j--
            }
        }
        val words = expected.wordCount
        val size = IntArray(words)
        val hits = IntArray(words)
        for (k in 0 until m) {
            size[expected.wordOf[k]]++
            if (hit[k]) hits[expected.wordOf[k]]++
        }
        // Every consonant of a word, and how many of them the alignment matched. Vowels are deliberately not counted
        // here: a madd held longer or shorter changes how many vowel units the decoder produces, so an exact unit count
        // is unreachable for a correctly recited madd - which is the last word of Al-Fatiha, and the last word of every
        // ayah after it. A wrong consonant still fails, and that is the part of the word that carries it.
        val consonants = IntArray(words)
        val consonantsHit = IntArray(words)
        for (k in 0 until m) {
            if (Tok.isConsonant(want[k])) {
                consonants[expected.wordOf[k]]++
                if (hit[k]) consonantsHit[expected.wordOf[k]]++
            }
        }
        val lastWordReached = if (end == 0) -1 else expected.wordOf[end - 1]
        // The word being spoken is judged by [wordHeard] alone. A word before it keeps the 70% rule it always had, plus
        // the same tolerance - so a madd word heard while he was on it is still heard once he has moved past it. That
        // second, stricter judgement of the same word is what turned «غير» pink one word after it had been accepted.
        val heard = (0 until words).filter { w ->
            val one = wordHeard(size[w], hits[w], consonants[w], consonantsHit[w])
            if (takeIsOver || w < lastWordReached) one || enough(size[w], hits[w], threshold) else one
        }.toSet()
        var run = 0
        while (run in heard) run++
        val skipped = run.takeIf { it < words && hits[it] == 0 && (it + 1) in heard && (it + 2) in heard }
        return Position(heard, run, skipped, lastWordReached, got, aligned)
    }
}
