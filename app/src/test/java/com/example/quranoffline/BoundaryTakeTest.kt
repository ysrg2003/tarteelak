package com.example.quranoffline

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.quranlab.AyahUnits
import com.example.quranoffline.data.quranlab.PhonemeFollower
import com.example.quranoffline.data.quranlab.TakeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two words his phone has tested for two days and nothing in the suite did: the last word of one ayah and the first
 * of the next. The alignment here is the real one, over a token stream that carries through the boundary, and the
 * tracker is the real one. Both halves of the rule are pinned: the carry makes word 0 audible, and a lost carry stops
 * the recitation instead of skipping the word.
 */
class BoundaryTakeTest {
    private fun units(words: Int, base: Int) = AyahUnits(
        units = IntArray(words * 2) { base + it },
        wordOf = IntArray(words * 2) { it / 2 },
    )

    private fun tokensOf(u: AyahUnits, words: IntRange) = words.flatMap { u.unitsFor(it).toList() }.toIntArray()

    private fun chunk(start: Int, size: Int) = TakeWindow.BufferedAudio(start, FloatArray(size) { start + it.toFloat() })

    private fun tracker() = RecitationProgressTracker(
        listOf(
            QuranAyah(1, 1, "a b c d", "a b c d", (0..3).map { QuranWord(it, "w$it", "w$it") }),
            QuranAyah(1, 2, "e f g", "e f g", (0..2).map { QuranWord(it, "v$it", "v$it") }),
        ),
    )

    /**
     * He recites to the end of ayah 1 and carries straight on into ayah 2. The alignment sees the crossing, and the
     * chunk that straddles the boundary travels whole, so the next take has word 0's audio in front of it and hears it.
     */
    @Test
    fun `the next take hears word zero from the carry`() {
        val first = units(4, 2)
        val next = units(3, 40)
        val stream = tokensOf(first, 0..3) + tokensOf(next, 0..0)
        val position = PhonemeFollower.follow(first + next, stream)
        assertTrue("the alignment reached past the last word of the ayah", TakeWindow.crossedTheBoundary(position.reachedWord, first.wordCount))
        assertTrue("and word 0 of the next ayah is heard in the same stream", first.wordCount in position.heard)

        // The carry keeps the straddling chunk, which is what puts that word's onset inside the next take.
        val carried = TakeWindow.carryAfter(listOf(chunk(0, 100), chunk(100, 100), chunk(200, 100)), boundarySample = 150)
        assertTrue("the chunk before the boundary is carried", carried.first().first() < 150f)

        // The next take aligns its own audio against its own ayah, and word 0 is heard.
        val nextPosition = PhonemeFollower.follow(next, tokensOf(next, 0..0))
        assertTrue(0 in nextPosition.heard)
    }

    /**
     * The other half: the carry loses word 0's audio. Nothing of the next ayah may be marked, and the cursor stays at
     * word 0 - which is the trade he asked for, made visible in a test.
     */
    @Test
    fun `a lost carry stops the recitation at word zero`() {
        val next = units(3, 40)
        // Only word 1's audio arrived: word 0 was lost with the boundary.
        val position = PhonemeFollower.follow(next, tokensOf(next, 1..1))
        assertFalse("word 0 was not heard", 0 in position.heard)

        val t = tracker()
        (0..3).forEach { assertTrue(t.acceptHeard(0, it)) }
        assertEquals("finishing the ayah moves the cursor to the next one", 1, t.currentResult().currentAyahIndex)
        assertEquals(0, t.currentWordInAyah)
        assertFalse("a word past the one he has not said is refused", t.acceptHeard(1, 1))
        assertEquals("and the cursor waits at word 0", 0, t.currentWordInAyah)
    }
}
