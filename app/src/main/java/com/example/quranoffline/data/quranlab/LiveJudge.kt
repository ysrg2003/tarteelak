package com.example.quranoffline.data.quranlab

/** A head of the take so far, built from the chunks' own heads. */
class HeadBuffer {
    private var values = FloatArray(0)
    var frames = 0
        private set
    private var classes = 0
    /** A chunk was dropped, so the take so far has a hole: no live checking for this take. */
    var broken = false
        private set

    fun put(firstFrame: Int, chunkFrames: Int, chunkClasses: Int, chunk: FloatArray) {
        if (firstFrame > frames) broken = true
        if (broken) return
        classes = chunkClasses
        val end = (firstFrame + chunkFrames) * classes
        if (end > values.size) values = values.copyOf(maxOf(end, values.size * 2))
        chunk.copyInto(values, firstFrame * classes, 0, chunkFrames * classes)
        frames = firstFrame + chunkFrames // a redone chunk replaces everything from its first frame
    }

    fun head() = Head(frames, classes, values.copyOf(frames * classes))
}

/**
 * Checks words while the take is still running: a word is checked once the reciter is into a later one (or
 * paused after it). The vendor's thresholds were fitted on whole takes, so live use is our extension: the
 * caller reports only what two checks in a row agree on.
 */
object LiveJudge {
    /**
     * [position] is the follower's. Words from [startWord] up to (not including) `position.reachedWord` are checked,
     * the reached word too when [paused]. Words before [from] were already passed by an earlier check.
     */
    fun check(
        expected: AyahUnits, position: PhonemeFollower.Position, startWord: Int, from: Int,
        final: Head, inter: Head, cal: Calibration, paused: Boolean,
    ): List<Finding> {
        val reached = position.reachedWord
        if (reached < startWord) return emptyList()
        val upTo = if (paused) reached + 1 else reached
        if (upTo <= maxOf(from, startWord)) return emptyList()
        val first = expected.wordOf.indexOfFirst { it >= startWord }
        // Only what has been said so far: the whole reached word after a pause, else its matched part.
        val end = if (paused) expected.wordOf.indexOfLast { it <= reached } + 1 else position.unitsReached
        if (first < 0 || end <= first) return emptyList()
        val said = AyahUnits(
            expected.units.copyOfRange(first, end),
            IntArray(end - first) { expected.wordOf[first + it] - startWord },
        )
        if (said.units.size.toLong() * final.frames > TakeJudge.MAX_CELLS) return emptyList()

        val window = maxOf(from, startWord) - startWord until upTo - startWord
        val suspects = window.filter { it + startWord !in position.heard && (paused || reached >= it + startWord + 2) }
        val skipped = FeedbackEngine.skipped(said, final, suspects).map { it.word }.toSet()
        val findings = ArrayList<Finding>()
        skipped.forEach { findings += Finding.Skipped(0, it + startWord, 0.0) }
        FeedbackEngine.sounds(said, final, inter, cal) { it in window }.forEach { f ->
            val opening = startWord > 0 && f.unit == 0 // a resumed take opens differently from the reference
            if (f.word !in skipped && f.word - 1 !in skipped && f.word + 1 !in skipped && !opening) {
                findings += Finding.Sound(f.unit, f.word + startWord, f.status, f.cls, f.score, f.expected, f.heard)
            }
        }
        return findings.sortedBy { it.word }
    }

    /** What both checks say about the same word, in the same way. */
    fun confirmed(previous: List<Finding>, now: List<Finding>) = now.filter { n ->
        previous.any { p -> p.word == n.word && p.javaClass == n.javaClass && (p as? Finding.Sound)?.cls == (n as? Finding.Sound)?.cls }
    }
}
