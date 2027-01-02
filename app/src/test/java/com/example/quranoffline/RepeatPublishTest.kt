package com.example.quranoffline

import com.example.quranoffline.data.quranlab.AyahUnits
import com.example.quranoffline.data.quranlab.PhonemeFollower
import com.example.quranoffline.data.quranlab.TakeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A word said again after the take has published past it. The repeat is what tells the tracker that a convicted word
 * has been said correctly, so it must carry that word and never a word ahead of the frontier. Every test takes its
 * input from the alignment itself, which is what produces the heard set in the app.
 */
class RepeatPublishTest {
    private fun ayah(words: Int = 6) = AyahUnits(
        units = IntArray(words * 2) { 2 + it },
        wordOf = IntArray(words * 2) { it / 2 },
    )

    private fun tokensOf(full: AyahUnits, words: IntRange) = words.flatMap { full.unitsFor(it).toList() }.toIntArray()

    /**
     * A word the alignment hears for the first time after the take has already published past it: that is a repeat, and
     * it is the only thing that can tell the tracker a convicted word has been said correctly.
     */
    @Test
    fun `a word heard below the frontier is a repeat`() {
        val full = ayah()
        val before = PhonemeFollower.follow(full, tokensOf(full, 0..1)).heard
        val after = PhonemeFollower.follow(full, tokensOf(full, 0..1) + tokensOf(full, 2..2)).heard
        assertEquals("the word was not heard before", false, 2 in before)
        assertEquals(listOf(2), TakeWindow.repeatsBelow(after - before, reported = 5))
    }

    /** Nothing below the frontier was newly heard: no repeat is published. */
    @Test
    fun `no new word below the frontier means no repeat`() {
        val full = ayah()
        val before = PhonemeFollower.follow(full, tokensOf(full, 0..4)).heard
        val after = PhonemeFollower.follow(full, tokensOf(full, 0..5)).heard
        assertTrue(TakeWindow.repeatsBelow(after - before, reported = 5).isEmpty())
    }

    /** A word at or above the frontier is not a repeat: it goes through the ordinary publish. */
    @Test
    fun `a word at the frontier is not a repeat`() {
        val full = ayah()
        val before = PhonemeFollower.follow(full, tokensOf(full, 0..3)).heard
        val after = PhonemeFollower.follow(full, tokensOf(full, 0..4)).heard
        assertTrue(TakeWindow.repeatsBelow(after - before, reported = 4).isEmpty())
    }
}
