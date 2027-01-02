package com.example.quranoffline

import com.example.quranoffline.data.quranlab.AyahUnits
import com.example.quranoffline.data.quranlab.PhonemeFollower
import com.example.quranoffline.data.quranlab.TakeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two things he asked for twice each: the last word of the ayah is judged like any other word, and a word he goes
 * back to in the FIRST ayah can be re-heard. The first was impossible because every failure rule looks forward and the
 * last word has nothing after it; the second because the re-hear branch was gated on a word that is only written when
 * the session starts or the ayah changes, so in the first ayah it was always 0.
 */
class LastWordAndRewindTest {
    private fun ayah(words: Int, base: Int = 2) = AyahUnits(
        units = IntArray(words * 2) { base + it },
        wordOf = IntArray(words * 2) { it / 2 },
    )

    private fun position(
        heard: Set<Int>,
        heardWords: Int,
        reached: Int,
        tokens: IntArray,
        aligned: IntArray,
    ) = PhonemeFollower.Position(heard, heardWords, null, reached, tokens, aligned)

    /** The last word said wrong: reached by the alignment, never heard, and he has stopped. That is a failure. */
    @Test
    fun `the last word reached but not heard is judged`() {
        val full = ayah(3)
        val p = position(setOf(0, 1), 2, 2, intArrayOf(90, 91), intArrayOf(2, 2))
        assertTrue(TakeWindow.lastWordUnheard(full, p))
    }

    /** A last word he said: nothing to report, and the ayah completes as before. */
    @Test
    fun `a last word he said is not judged`() {
        val full = ayah(3)
        val p = position(setOf(0, 1, 2), 3, 2, full.unitsFor(2), intArrayOf(2, 2))
        assertFalse(TakeWindow.lastWordUnheard(full, p))
    }

    /** He is still inside the ayah: the rule must not fire on a word the alignment never reached. */
    @Test
    fun `a last word he never reached is not judged`() {
        val full = ayah(3)
        val p = position(setOf(0, 1), 2, 1, full.unitsFor(1), intArrayOf(1, 1))
        assertFalse(TakeWindow.lastWordUnheard(full, p))
    }

}
