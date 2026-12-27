package com.example.quranoffline.data.quranlab

/**
 * Live position from decoded tokens. It only reveals words that were heard; it never calls a word wrong.
 * [heardWords] is the length of the unbroken run of heard words; [skippedWord] is a candidate only.
 */
object PhonemeFollower {
    /** [silent]: words before the furthest heard one with none of their sounds decoded. */
    data class Position(
        val heard: Set<Int>, val heardWords: Int, val silent: Set<Int> = emptySet(),
        /** The word the alignment has got to (-1: none), and how many expected units it covers. */
        val reachedWord: Int = -1, val unitsReached: Int = 0,
    )

    fun follow(
        expected: AyahUnits, decoded: IntArray, takeIsOver: Boolean, threshold: Double = 0.7, fromWord: Int = 0,
    ): Position {
        val got = decoded.filter { it != Tok.BAR && it != Tok.BLANK }.toIntArray()
        val want = expected.units
        val n = got.size
        val m = want.size
        if (n == 0 || m == 0) return Position(emptySet(), fromWord)
        // A substitution costs as much as a deletion plus an insertion, so matching sounds wins over position.
        // Edit distance; all of `got` is consumed, `want` may end anywhere, and may start late when resuming mid-ayah.
        val d = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) d[i][0] = i
        for (j in 0..m) d[0][j] = if (fromWord > 0) 0 else j
        for (i in 1..n) for (j in 1..m) {
            d[i][j] = minOf(
                d[i - 1][j - 1] + if (got[i - 1] == want[j - 1]) 0 else 2,
                d[i - 1][j] + 1,
                d[i][j - 1] + 1,
            )
        }
        var end = 0
        // Equal costs take the furthest end: a skipped word must not hide the words recited after it.
        for (j in 1..m) if (d[n][j] <= d[n][end]) end = j
        val hit = BooleanArray(m)
        var i = n
        var j = end
        while (i > 0 && j > 0) {
            val same = got[i - 1] == want[j - 1]
            when {
                d[i][j] == d[i - 1][j - 1] + (if (same) 0 else 2) -> { if (same) hit[j - 1] = true; i--; j-- }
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
        val lastWordReached = if (end == 0) -1 else expected.wordOf[end - 1]
        val heard = (0 until words).filter { w ->
            val enough = if (size[w] <= 3) hits[w] == size[w] else hits[w] >= size[w] * threshold
            // The word still being spoken is held back until it is complete or the take ends.
            enough && (takeIsOver || w < lastWordReached || hits[w] == size[w])
        }.toSet()
        var run = fromWord
        while (run in heard) run++
        val last = heard.maxOrNull() ?: -1
        return Position(heard, run, (0 until last).filter { hits[it] == 0 }.toSet(), lastWordReached, end)
    }
}
