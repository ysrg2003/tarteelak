package com.example.quranoffline.data.quranlab

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.WordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The last word, judged on its own audio, and cleared when he says it right.
 *
 * His screenshot on 113: `W8 A6 base8 front8 hw0 reach0 heard - rule silence u5 h4`. Five units, four tokens placed on
 * the word, and the fifth - its last consonant - left as an insertion because the alignment ends its prefix at the first
 * minimum of the edit distance. So the word was never heard, and the pause convicted it. Every attempt after that opened
 * at the same word and failed in the same place, which is why a wrong first attempt could never be cleared.
 */
class LastWordOwnTokensTest {

    /** One word of five units, all consonants: 2 3 4 5 6. */
    private val oneWord = AyahUnits(units = intArrayOf(2, 3, 4, 5, 6), wordOf = intArrayOf(0, 0, 0, 0, 0))

    private fun position(tokens: IntArray, aligned: IntArray) = PhonemeFollower.Position(
        heard = emptySet(),
        heardWords = 0,
        skippedWord = null,
        reachedWord = 0,
        heardTokens = tokens,
        alignedWord = aligned,
    )

    @Test
    fun aLastWordWhoseFinalConsonantWasLeftAsAnInsertionIsHeard() {
        // Four tokens on the word, the fifth trailing as an insertion: his own audio holds the whole word.
        val p = position(intArrayOf(2, 3, 4, 5, 6), intArrayOf(0, 0, 0, 0, -1))
        assertTrue(
            "the word is heard on its own tokens",
            TakeWindow.heardOnItsOwnTokens(oneWord, p, 0),
        )
        assertFalse("so the pause has nothing to convict", TakeWindow.lastWordUnheard(oneWord, p))
    }

    @Test
    fun aLastWordWithAUnitActuallyMissingIsStillConvicted() {
        // The fifth unit's token is not there at all: the word was not said in full, whatever the pause.
        val p = position(intArrayOf(2, 3, 4, 5), intArrayOf(0, 0, 0, 0))
        assertFalse(TakeWindow.heardOnItsOwnTokens(oneWord, p, 0))
        assertTrue(TakeWindow.lastWordUnheard(oneWord, p))
    }


    // ---- the negatives: folding the trailing tokens in must not excuse a wrong word ----

    @Test
    fun aSubstitutedConsonantIsStillConvicted() {
        // The fifth unit is a different consonant, in its place on the word.
        val p = position(intArrayOf(2, 3, 4, 5, 9), intArrayOf(0, 0, 0, 0, 0))
        assertFalse("a substituted consonant is not the word", TakeWindow.heardOnItsOwnTokens(oneWord, p, 0))
        assertTrue(TakeWindow.lastWordUnheard(oneWord, p))
    }

    @Test
    fun aSubstitutedConsonantLeftAsATrailingInsertionIsStillConvicted() {
        // The same error, with the alignment leaving the wrong consonant trailing: the fold must not rescue it.
        val p = position(intArrayOf(2, 3, 4, 5, 9), intArrayOf(0, 0, 0, 0, -1))
        assertFalse(TakeWindow.heardOnItsOwnTokens(oneWord, p, 0))
        assertTrue(TakeWindow.lastWordUnheard(oneWord, p))
    }

    @Test
    fun aDroppedConsonantThatIsNotTheTrailingOneIsStillConvicted() {
        // 2 3 4 6: the fourth unit is missing and the fifth is there.
        val p = position(intArrayOf(2, 3, 4, 6), intArrayOf(0, 0, 0, 0))
        assertFalse(TakeWindow.heardOnItsOwnTokens(oneWord, p, 0))
        assertTrue(TakeWindow.lastWordUnheard(oneWord, p))
    }

    @Test
    fun twoUnitsShortIsStillConvicted() {
        val p = position(intArrayOf(2, 3, 4), intArrayOf(0, 0, 0))
        assertFalse(TakeWindow.heardOnItsOwnTokens(oneWord, p, 0))
        assertTrue(TakeWindow.lastWordUnheard(oneWord, p))
    }

    @Test
    fun aLastWordHeSaidInFullIsNotJudged() {
        val p = position(intArrayOf(2, 3, 4, 5, 6), intArrayOf(0, 0, 0, 0, 0))
        assertFalse(TakeWindow.lastWordUnheard(oneWord, p))
    }

    @Test
    fun aWrongFirstAttemptIsClearedByACorrectRepeat() {
        // The end-to-end promise, at the tracker: the last word is convicted, then he says it again correctly.
        val ayah = QuranAyah(112, 1, "أ ب ج", "أ ب ج", listOf(QuranWord(0, "أ", "أ"), QuranWord(1, "ب", "ب"), QuranWord(2, "ج", "ج")))
        val t = RecitationProgressTracker(listOf(ayah))
        t.acceptHeard(0, 0)
        t.acceptHeard(0, 1)
        t.applyTextMismatch(0, 2)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, t.currentResult().evaluation.words[2].status)
        assertTrue("the repeat is accepted", t.acceptHeard(0, 2))
        assertEquals("and the word ends green", WordStatus.MATCHED, t.currentResult().evaluation.words[2].status)
    }
}
