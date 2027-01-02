package com.example.quranoffline.data.quranlab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One definition of "heard", read by the follower and by the failure rule.
 *
 * Build 112 loosened the follower for the word being spoken and his screenshot did not change, because the loosening
 * could not fire: it sat behind a rule that already demanded every unit of a short word, and the failure rule re-decided
 * the same word by exact equality afterwards. These tests are the promise that the two now agree - a correctly recited
 * madd word is heard wherever it is, and a wrong consonant, a substituted consonant or two units short is still
 * convicted.
 */
class MaddVerdictTest {

    /**
     * Four words: 0 = [2,3], 1 = [2,35,3] (a consonant, a long vowel, a consonant - the shape of a madd word),
     * 2 = [7,8,9], 3 = [10,11].
     */
    private val ayah = AyahUnits(
        units = intArrayOf(2, 3, 2, 35, 3, 7, 8, 9, 10, 11),
        wordOf = intArrayOf(0, 0, 1, 1, 1, 2, 2, 2, 3, 3),
    )
    private val maddWord = 1

    @Test
    fun aMaddHeldOneCountShortIsNeverConvictedWhileHeIsOnIt() {
        // Word 0, then word 1 with its long vowel missing, and he stops there. Nothing is convicted here: the word he
        // is still saying is never the word a failure rule points at. (Whether the alignment has already put both of its
        // consonants on it at that instant is a separate question, and the diagnostic line prints it.)
        val position = PhonemeFollower.follow(ayah, intArrayOf(2, 3, 2, 3))
        assertNull("nothing to convict while he is on the word", TakeWindow.failure(ayah, position))
    }

    @Test
    fun theSameMaddWordIsStillHeardOnceHeMovesOn() {
        // The same recitation, carried one word further: the madd word is now an earlier word, and it must not be
        // re-judged by a stricter rule just because it is behind him.
        val position = PhonemeFollower.follow(ayah, intArrayOf(2, 3, 2, 3, 7, 8, 9))
        assertTrue("it stays heard when it becomes an earlier word", maddWord in position.heard)
        assertNull(TakeWindow.failure(ayah, position))
        assertEquals("the run of heard words goes through it", 3, position.heardWords)
    }

    @Test
    fun aDroppedConsonantIsStillConvicted() {
        // Word 2 said without its middle consonant: 7 9 instead of 7 8 9.
        val position = PhonemeFollower.follow(ayah, intArrayOf(2, 3, 2, 35, 3, 7, 9, 10, 11))
        assertFalse("a word missing a consonant is not heard", 2 in position.heard)
        assertEquals("and it is the word that failed", 2, TakeWindow.failure(ayah, position))
    }

    @Test
    fun aSubstitutedConsonantIsStillConvicted() {
        // Word 2 said as 7 8 29: the last consonant is a different one.
        val position = PhonemeFollower.follow(ayah, intArrayOf(2, 3, 2, 35, 3, 7, 8, 29, 10, 11))
        assertFalse(2 in position.heard)
        assertEquals(2, TakeWindow.failure(ayah, position))
    }

    @Test
    fun twoUnitsShortIsNotHeardAndTheLastWordRuleConvictsIt() {
        // The last word said as its first unit alone: two of three units missing. It is not heard, and the rule that
        // judges the last word convicts it - the same rule that convicts «الضالين» when it is said short.
        val twoWords = AyahUnits(units = intArrayOf(2, 3, 7, 8, 9), wordOf = intArrayOf(0, 0, 1, 1, 1))
        val position = PhonemeFollower.follow(twoWords, intArrayOf(2, 3, 7))
        assertFalse("two units short is not the word", 1 in position.heard)
        assertTrue("and the last word is convicted", TakeWindow.lastWordUnheard(twoWords, position))
    }

    @Test
    fun theExactWordIsHeardAndNotConvicted() {
        val position = PhonemeFollower.follow(ayah, intArrayOf(2, 3, 2, 35, 3, 7, 8, 9, 10, 11))
        assertEquals(setOf(0, 1, 2, 3), position.heard)
        assertNull(TakeWindow.failure(ayah, position))
    }

    @Test
    fun theFailureRuleNeverConvictsAWordTheFollowerAccepted() {
        // The whole point of one definition: for every take, the word the failure rule names must be one the follower did
        // not hear. A second, stricter gate broke this - it convicted a word the follower had already accepted.
        val takes = listOf(
            intArrayOf(2, 3, 2, 3),
            intArrayOf(2, 3, 2, 35, 3, 7, 8, 9),
            intArrayOf(2, 3, 2, 35, 3, 7, 9, 10, 11),
            intArrayOf(2, 3, 2, 35, 3, 7, 8, 29, 10, 11),
            intArrayOf(2, 3, 2, 35, 3, 7, 10, 11),
            intArrayOf(2, 3, 2, 35, 3, 7, 8, 9, 10, 11),
        )
        for (tokens in takes) {
            val position = PhonemeFollower.follow(ayah, tokens)
            val convicted = TakeWindow.failure(ayah, position)
            if (convicted != null) {
                assertFalse(
                    "word $convicted was convicted although the follower heard it: ${tokens.joinToString(" ")}",
                    convicted in position.heard,
                )
            }
            for (w in 0 until ayah.wordCount) {
                if (w !in position.heard) continue
                assertTrue(
                    "word $w was heard by the follower, so the failure rule must read it as heard",
                    PhonemeFollower.wordHeard(ayah, position, w),
                )
            }
        }
    }
}
