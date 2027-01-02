package com.example.quranoffline

import com.example.quranoffline.data.quranlab.AyahUnits
import com.example.quranoffline.data.quranlab.PhonemeFollower
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Starting again from an earlier word with nothing wrong - the online path's rollback, on the device path.
 *
 * The measured facts these tests are built on: a chunk is 320 ms, the median word of the reference recitation is
 * 1070 ms, and only 3% of its words are shorter than one chunk. So a word is normally split across chunks, and the
 * decision is made on the last few chunks' tokens, anchored on the word ENDING at the end of them. Every ambiguous case
 * resolves to no restart, because a restart he did not ask for wipes words he said correctly.
 */
class RestartFromTest {
    // Words of two units each, every word with its own units so a token says which word was said.
    private fun ayah(words: Int = 6) = AyahUnits(
        units = IntArray(words * 2) { 2 + it },
        wordOf = IntArray(words * 2) { it / 2 },
    )

    private fun tokensOf(full: AyahUnits, words: IntRange) = words.flatMap { full.unitsFor(it).toList() }.toIntArray()

    private fun restart(full: AyahUnits, recent: IntArray, opening: IntArray = recent, frontier: Int, inProgress: Boolean = false) =
        PhonemeFollower.restartFrom(full, recent, opening, frontier, inProgress)

    /** His case: on the third word, he starts again from the second. */
    @Test
    fun `he starts again from the second word`() {
        val full = ayah()
        assertEquals(1, restart(full, tokensOf(full, 1..1), frontier = 2))
    }

    /** And from the first, however far back that is. */
    @Test
    fun `he starts again from the first word`() {
        val full = ayah()
        assertEquals(0, restart(full, tokensOf(full, 0..0), frontier = 3))
    }

    /**
     * The reason for the buffer: an ordinary word does not fit inside one chunk. Here the word he starts again with is
     * split across two chunks, and the decision still finds it because it looks at the last few chunks together.
     */
    @Test
    fun `a word split across two chunks is still found`() {
        val full = ayah()
        val word = full.unitsFor(1)
        val firstChunk = word.copyOfRange(0, 1)
        val secondChunk = word.copyOfRange(1, word.size)
        // The second chunk on its own does not contain the word...
        assertNull(restart(full, secondChunk, frontier = 2))
        // ...but the two chunks together do.
        assertEquals(1, restart(full, firstChunk + secondChunk, secondChunk, frontier = 2))
    }

    /** The word has to END at the end of what he has said: a word from earlier recitation in the buffer is not a restart. */
    @Test
    fun `a word from earlier in the buffer is not a restart`() {
        val full = ayah()
        // The buffer holds word 1 and then the frontier word 2 in progress; nothing ends with an earlier word.
        val recent = tokensOf(full, 1..1) + full.unitsFor(2).copyOfRange(0, 1)
        assertNull(restart(full, recent, frontier = 2))
    }

    /**
     * A pause on a word boundary mid-ayah. The frontier has moved past the word he just finished, the buffer still ends
     * at it, and the chunk that arrives carries no new tokens: that must not restart him, or a pause cancels a word he
     * said correctly. This is the test that fails on 109 and passes on 110.
     */
    @Test
    fun `a pause on a word boundary fires no restart`() {
        val full = ayah()
        val recent = tokensOf(full, 1..1)
        assertNull(restart(full, recent, IntArray(0), frontier = 2))
        // And with markers only, which are stripped: still nothing new.
        assertNull(restart(full, recent, intArrayOf(0, 1), frontier = 2))
    }

    /** Steady recitation forward is never a restart, whatever the frontier. */
    @Test
    fun `reciting forward is not a restart`() {
        val full = ayah()
        for (frontier in 1..5) {
            assertNull(
                "frontier $frontier",
                restart(full, tokensOf(full, frontier..frontier), frontier = frontier),
            )
        }
    }

    /**
     * The one that protects 96: reciting steadily across an ayah boundary. The next ayah's words carry their own units
     * here, and the session clears the buffer when the ayah changes, so the words of the ayah he has left are never
     * matched against the one he is in.
     */
    @Test
    fun `reciting across an ayah boundary is not a restart`() {
        val full = ayah()
        val next = AyahUnits(units = IntArray(12) { 40 + it }, wordOf = IntArray(12) { it / 2 })
        val lastWord = full.wordCount - 1
        val across = tokensOf(full, lastWord..lastWord) + tokensOf(next, 0..0)
        assertNull(restart(full, across, tokensOf(next, 0..0), frontier = lastWord))
    }

    /** The alignment says the frontier word is being spoken: that is the guard, on the alignment's own evidence. */
    @Test
    fun `the frontier word being spoken suppresses the restart`() {
        val full = ayah()
        // He says word 1 again, but the alignment reports the frontier word (2) as in progress: no restart.
        assertNull(restart(full, tokensOf(full, 1..1), frontier = 2, inProgress = true))
    }

    /** A chunk that opens with two units of the frontier word's tail is him still reciting it. */
    @Test
    fun `a chunk that opens with the tail of the frontier word is not a restart`() {
        // Word 1 is four units (10,11,12,13); the chunk opens with its last two and then carries an earlier word.
        val full = AyahUnits(
            units = intArrayOf(2, 3, 10, 11, 12, 13),
            wordOf = intArrayOf(0, 0, 1, 1, 1, 1),
        )
        val tailOfFrontier = intArrayOf(12, 13, 2, 3)
        assertNull(restart(full, tailOfFrontier, tailOfFrontier, frontier = 1))
    }

    /** An earlier word spelled exactly like the frontier word never restarts him. */
    @Test
    fun `an earlier word spelled the same as the frontier word is not a restart`() {
        val units = intArrayOf(2, 3, 4, 5, 2, 3, 6, 7)
        val full = AyahUnits(units = units, wordOf = intArrayOf(0, 0, 1, 1, 2, 2, 3, 3))
        assertNull(restart(full, intArrayOf(2, 3), frontier = 2))
    }

    /** A short earlier word contained inside the frontier word is not a restart either. */
    @Test
    fun `a short earlier word inside the frontier word is not a restart`() {
        val nested = AyahUnits(units = intArrayOf(5, 6, 4, 5, 6, 7), wordOf = intArrayOf(0, 0, 1, 1, 1, 1))
        assertNull(restart(nested, intArrayOf(5, 6), frontier = 1))
    }

    /** An earlier word that overlaps the frontier word without sitting inside it is still a restart. */
    @Test
    fun `an earlier word that overlaps the frontier word without sitting inside it is a restart`() {
        val overlapping = AyahUnits(units = intArrayOf(4, 5, 6, 7, 5, 6, 8, 9), wordOf = intArrayOf(0, 0, 0, 0, 1, 1, 1, 1))
        assertEquals(0, restart(overlapping, intArrayOf(4, 5, 6, 7), frontier = 1))
    }

    /** One token is not evidence of a word. */
    @Test
    fun `a single unit is not evidence`() {
        val full = AyahUnits(units = intArrayOf(2, 3, 4, 5), wordOf = intArrayOf(0, 1, 1, 1))
        assertNull(restart(full, intArrayOf(2, 3), frontier = 1))
    }

    /** A long ayah: on word 12, restarting from word 2, and the forward check at that same frontier. */
    @Test
    fun `a long ayah restarts from a word more than eight back`() {
        val full = ayah(words = 14)
        assertEquals(2, restart(full, tokensOf(full, 2..2), frontier = 12))
        assertNull(restart(full, tokensOf(full, 12..12), frontier = 12))
    }
}
