package com.example.quranoffline.data.quranlab

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.WordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The user's rule, on the page and on the decision that feeds it: a word whose heard text is the expected text is
 * green, a word whose heard text differs is red at once and its expected word is played, and nothing heard is nothing.
 */
class TextMismatchTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(listOf(ayah(1, "قل", "هو", "الله", "أحد")))

    /** Three words of two units each: word 0 is 2 3, word 1 is 4 5, word 2 is 6 7. */
    private fun threeWords() = AyahUnits(
        intArrayOf(2, 3, 4, 5, 6, 7),
        intArrayOf(0, 0, 1, 1, 2, 2),
    )

    // ---- the page ----

    @Test
    fun aMatchingWordIsGreenAndAsksForNothing() {
        val t = tracker()
        t.acceptHeard(0, 0)
        assertEquals(WordStatus.MATCHED, t.currentResult().evaluation.words[0].status)
        assertNull("a match needs no correction", t.currentResult().correction)
    }

    @Test
    fun aWordThatDoesNotMatchIsRedAndAsksForTheExpectedWord() {
        val t = tracker()
        t.acceptHeard(0, 0)
        val correction = t.applyTextMismatch(0, 1)
        assertNotNull("the expected word is played", correction)
        assertEquals(1, correction!!.localWordIndex)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, t.currentResult().evaluation.words[1].status)
        // The word before it keeps its green.
        assertEquals(WordStatus.MATCHED, t.currentResult().evaluation.words[0].status)
    }

    @Test
    fun aMismatchOnAWordOutsideTheAyahIsIgnored() {
        val t = tracker()
        assertNull(t.applyTextMismatch(0, 9))
        assertNull(t.applyTextMismatch(5, 0))
    }

    // ---- the end of a take does not convict a word that already matched ----

    @Test
    fun stoppingAtAnAcceptedWordLeavesItGreen() {
        val t = tracker()
        assertTrue(t.acceptHeard(0, 0))
        assertTrue(t.acceptHeard(0, 1))
        // He stops on the second word. The take ends and the calibrated check convicts that word.
        assertNull(
            "the end of a take does not convict a word that already matched",
            t.applyFinding(0, 1, "خطأ", alwaysShow = true),
        )
        val words = t.currentResult().evaluation.words
        assertEquals("the first word stays green", WordStatus.MATCHED, words[0].status)
        assertEquals("the word he stopped on stays green", WordStatus.MATCHED, words[1].status)
        assertNull("no correction is asked for, so no missing-timings message either", t.currentResult().correction)
    }

    @Test
    fun aFindingOnAWordThatNeverMatchedStillLands() {
        val t = tracker()
        t.acceptHeard(0, 0)
        t.acceptHeard(0, 1) // the cursor has reached the word the verdict is about
        val correction = t.applyFinding(0, 2, "خطأ", alwaysShow = true)
        assertNotNull("the calibrated check still convicts a word that did not match", correction)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, t.currentResult().evaluation.words[2].status)
    }

    // ---- (أ) the mismatch and the calibrated verdict in the same take ----

    @Test
    fun theTakeReportsTheMismatchBeforeTheCalibratedVerdict() {
        assertEquals(
            listOf(TakeWindow.Verdict.TextMismatch(2), TakeWindow.Verdict.Calibrated),
            TakeWindow.verdicts(2),
        )
        assertEquals(listOf(TakeWindow.Verdict.Calibrated), TakeWindow.verdicts(null))
    }

    @Test
    fun aMismatchAndACalibratedFindingBothReachThePage() {
        val t = tracker()
        t.acceptHeard(0, 0)
        // In the order the take reports them: the mismatch takes the one correction the page can play.
        val correction = t.applyTextMismatch(0, 1)
        assertNotNull("the mismatch is not lost to the calibrated verdict", correction)
        // Then the calibrated verdict arrives for a word ahead of the cursor. Since 91 it is dropped: a red word in
        // front of the page reads as the app losing his place, and the take that judges that word will raise it again
        // when he gets there.
        assertNull(t.applyFinding(0, 2, "خطأ", alwaysShow = true))
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, t.currentResult().evaluation.words[1].status)
        assertEquals(
            "a verdict for a word he has not reached paints nothing",
            WordStatus.UNCERTAIN,
            t.currentResult().evaluation.words[2].status,
        )
    }

    // ---- (ب) a repeated word is not a mismatch ----

    @Test
    fun aRepeatedWordIsNotAMismatch() {
        val expected = threeWords()
        // Word 1 said twice, the way memorising sounds: 2 3 4 5 4 5 6 7.
        val position = PhonemeFollower.follow(expected, intArrayOf(2, 3, 4, 5, 4, 5, 6, 7))
        assertEquals("the repetition does not hide a word", 3, position.heardWords)
        assertNull("nothing failed: the texts match", TakeWindow.failure(expected, position))
    }

    @Test
    fun aRepeatedWordMidAyahIsNotAMismatchEither() {
        val expected = threeWords()
        // Words 0 and 1, then word 1 again: the alignment may reach past word 1, the text of word 1 is still word 1.
        val position = PhonemeFollower.follow(expected, intArrayOf(2, 3, 4, 5, 4, 5))
        assertNull(TakeWindow.failure(expected, position))
    }

    @Test
    fun alignmentMovementAloneIsNotAMismatch() {
        val expected = threeWords()
        // A position where the follower's own signal fires — the alignment reached word 2 while the run stops at 1 —
        // but the text heard for word 1 is exactly word 1. That is a repeat, not a mistake.
        val position = PhonemeFollower.Position(
            heard = setOf(0, 2),
            heardWords = 1,
            skippedWord = null,
            reachedWord = 2,
            heardTokens = intArrayOf(2, 3, 4, 5, 6, 7),
            alignedWord = intArrayOf(0, 0, 1, 1, 2, 2),
        )
        assertTrue("the follower's signal does fire here", TakeWindow.expectedWordFailed(1, 2))
        assertTrue("the tokens on word 1 are word 1", PhonemeFollower.wordHeard(expected, position, 1))
        assertNull("equal texts are not a mismatch, whatever the alignment did", TakeWindow.failure(expected, position))
    }

    @Test
    fun aWordSaidAsSomethingElseIsAMismatch() {
        val expected = threeWords()
        // The same shape, but the text heard for word 1 is 9 5: a different word, so it failed at word 1.
        val position = PhonemeFollower.Position(
            heard = setOf(0, 2),
            heardWords = 1,
            skippedWord = null,
            reachedWord = 2,
            heardTokens = intArrayOf(2, 3, 9, 5, 6, 7),
            alignedWord = intArrayOf(0, 0, 1, 1, 2, 2),
        )
        assertFalse("word 1 was not heard as word 1", PhonemeFollower.wordHeard(expected, position, 1))
        assertEquals(1, TakeWindow.failure(expected, position))
    }

    // ---- (ج) nothing heard ----

    @Test
    fun nothingHeardIsNotAMismatchAndDoesNotCutTheTake() {
        val expected = threeWords()
        val silent = PhonemeFollower.follow(expected, intArrayOf(Tok.BAR, Tok.BLANK))
        assertTrue("no token was heard", silent.heardTokens.isEmpty())
        assertNull("nothing heard sends no signal", TakeWindow.failure(expected, silent))
        // And the first word still being spoken is the beginning of it, not a mistake.
        val starting = PhonemeFollower.follow(expected, intArrayOf(2))
        assertNull("a word being spoken is not a mismatch yet", TakeWindow.failure(expected, starting))
    }

    @Test
    fun theFirstWordSaidAsAnotherWordIsAMismatch() {
        val expected = threeWords()
        // He opens on a word that is not the ayah's first: 9 10 where the first word is 2 3. The alignment drops the
        // tokens, so the comparison is the only thing that can speak, and it must.
        val opened = PhonemeFollower.follow(expected, intArrayOf(9, 10))
        assertEquals(0, TakeWindow.failure(expected, opened))
        // The same tokens when the first word has just been started: nothing to accuse yet.
        val openedShort = PhonemeFollower.follow(expected, intArrayOf(9))
        assertNull(TakeWindow.failure(expected, openedShort))
    }
}
