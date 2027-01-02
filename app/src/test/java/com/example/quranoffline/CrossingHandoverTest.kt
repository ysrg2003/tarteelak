package com.example.quranoffline

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.WordStatus
import com.example.quranoffline.data.quranlab.AyahUnits
import com.example.quranoffline.data.quranlab.PhonemeFollower
import com.example.quranoffline.data.quranlab.TakeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the crossing hands to the take after it. The word heard in the crossing take keeps its colour; the next take
 * starts above it, so it is not decided again; and the guard does not run there, because there is no lost opening to
 * excuse.
 */
class CrossingHandoverTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(listOf(ayah(1, "قل", "هو"), ayah(2, "الله", "أحد", "الصمد")))

    /** The crossing take hears ayah 2's word 0; the take after it starts at word 1 and leaves that colour alone. */
    @Test
    fun theWordHeardInTheCrossingTakeKeepsItsColour() {
        val t = tracker()
        assertTrue(t.acceptHeard(0, 0))
        assertTrue(t.acceptHeard(0, 1))
        assertTrue("the crossing take hears the next ayah's first word", t.acceptHeard(1, 0))
        assertEquals(WordStatus.MATCHED, t.currentResult().evaluation.words[0].status)
        assertEquals("the tracker is in the next ayah at word 1", 1, t.currentAyah)

        // The next take starts where the tracker reached, so it never touches word 0.
        t.startFreshFrom(1, t.currentWordInAyah)
        val result = t.currentResult()
        assertEquals("the word it earned stays green", WordStatus.MATCHED, result.evaluation.words[0].status)
        assertEquals("and the take resumes at the word after it", 1, result.currentWordInAyah)
        assertTrue("which is then heard normally", t.acceptHeard(1, 1))
    }

    /**
     * His rule, restated: starting again from an earlier word cancels the error AND cancels the waiting for a correction,
     * so the app is never left waiting for a correction that will not come. startFreshFrom resets awaitingResume, the
     * open gap, the active correction key and the anchor; the tracker refuses a new correction while one is active, so
     * raising one after the restart is the proof that the pending one is gone.
     */
    @Test
    fun aRestartClearsAPendingCorrection() {
        val t = tracker()
        assertTrue(t.acceptHeard(0, 0))
        // Word 1 goes red: a correction is pending for it, and the tracker refuses a second one while it is.
        assertNotNull("the mismatch raises a correction", t.applyTextMismatch(0, 1))
        // He starts again from word 0 instead of correcting: the red and the pending correction both go.
        assertTrue("the restart is accepted", t.acceptRewind(0, 0))
        assertEquals("the word he had got wrong is unsaid again", WordStatus.UNCERTAIN, t.currentResult().evaluation.words[1].status)
        assertNotNull("and no correction is pending any more", t.applyTextMismatch(0, 1))
    }

    /**
     * A correction made at or after the word he starts again from belongs to a passage the page is about to show as
     * unsaid: it must not stay in the history or in the exported report.
     */
    @Test
    fun aCorrectionAfterTheRestartPointIsDropped() {
        val t = tracker()
        // Word 1 is convicted wrong, then said correctly: that is a corrected error, recorded against word 1.
        assertTrue(t.acceptHeard(0, 0))
        t.applyTextMismatch(0, 1)
        assertTrue(t.acceptHeard(0, 1))
        assertEquals("the correction is on the record", 1, t.currentResult().correctedErrors.size)
        // He starts again from word 1: the correction is about a word the page now shows as unsaid.
        t.startFreshFrom(0, 1)
        assertEquals("and it goes with the words it described", 0, t.currentResult().correctedErrors.size)
    }

    /** A correction before the restart point is kept: it describes a word that stays as it was. */
    @Test
    fun aCorrectionBeforeTheRestartPointIsKept() {
        val t = tracker()
        assertTrue(t.acceptHeard(0, 0))
        t.applyTextMismatch(0, 1)
        assertTrue(t.acceptHeard(0, 1))
        // A restart further on, in the next ayah, leaves the record of this ayah alone. currentResult() hands the list
        // out once and clears it, so the only read is after the restart.
        t.startFreshFrom(1, 0)
        assertEquals("the correction before the restart point stays", 1, t.currentResult().correctedErrors.size)
    }

    /** A word the crossing take did not hear is never marked by it: the lookahead cannot make a word green. */
    @Test
    fun aWrongWordAtTheBoundaryIsNotMarkedByTheCrossingTake() {
        val first = AyahUnits.from(intArrayOf(2, 3, 1, 4, 5), 2)
        val second = AyahUnits.from(intArrayOf(6, 7, 1, 8, 9), 2)
        val position = PhonemeFollower.follow(first + second, intArrayOf(2, 3, 4, 5, 9, 8))
        val nextHeard = position.heard.filter { it >= first.wordCount }.map { it - first.wordCount }.toSet()
        assertFalse("nothing of the next ayah's first word was heard", 0 in nextHeard)

        // The claim is about what the crossing take publishes, and that is the set above: nothing. A word it did not
        // hear is never handed to the tracker, so it cannot be marked by this take whatever the tracker does next.
        assertTrue("nothing at all is published for the next ayah", nextHeard.isEmpty())
    }

    

    /**
     * The hold: the take does not close on its own last word while the next ayah is in the alignment, because the next
     * ayah's onset is in the audio just after it. It closes on the chunk after that whether or not the onset arrived.
     */
    @Test
    fun theTakeStaysOpenOneChunkAfterItsLastWord() {
        assertEquals(
            "the last word is heard: stay open for the onset",
            TakeWindow.TakeEnd.STAY_OPEN,
            TakeWindow.takeEnd(ownWordsHeard = true, crossed = false, chunksSinceLastWord = 0, lookahead = true),
        )
        assertEquals(
            "one chunk later it closes, onset or not",
            TakeWindow.TakeEnd.CLOSE,
            TakeWindow.takeEnd(ownWordsHeard = true, crossed = false, chunksSinceLastWord = 1, lookahead = true),
        )
    }

    @Test
    fun withoutTheLookaheadNothingIsHeld() {
        assertEquals(
            TakeWindow.TakeEnd.CLOSE,
            TakeWindow.takeEnd(ownWordsHeard = true, crossed = false, chunksSinceLastWord = 0, lookahead = false),
        )
    }

    @Test
    fun aCrossingClosesTheTakeAtOnce() {
        assertEquals(
            TakeWindow.TakeEnd.CLOSE,
            TakeWindow.takeEnd(ownWordsHeard = true, crossed = true, chunksSinceLastWord = 0, lookahead = true),
        )
    }

    @Test
    fun theTakeStaysOpenWhileTheAyahIsNotFinished() {
        assertEquals(
            TakeWindow.TakeEnd.STAY_OPEN,
            TakeWindow.takeEnd(ownWordsHeard = false, crossed = false, chunksSinceLastWord = 5, lookahead = true),
        )
    }

    /** The crossing itself is only a crossing when the alignment actually reached past the ayah. */
    @Test
    fun theCrossingIsRecognisedOnlyWhenTheNextAyahWasReached() {
        val first = AyahUnits.from(intArrayOf(2, 3, 1, 4, 5), 2)
        val second = AyahUnits.from(intArrayOf(6, 7, 1, 8, 9), 2)
        val right = PhonemeFollower.follow(first + second, intArrayOf(2, 3, 4, 5, 6, 7))
        assertTrue(TakeWindow.crossedTheBoundary(right.reachedWord, first.wordCount))
        val wrong = PhonemeFollower.follow(first + second, intArrayOf(2, 3, 4, 5, 9, 8))
        assertFalse("a wrong word does not carry the alignment across", TakeWindow.crossedTheBoundary(wrong.reachedWord, first.wordCount))
    }
}
