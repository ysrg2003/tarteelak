package com.example.quranoffline.data.quranlab

import com.example.quranoffline.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerOnDeviceTest {
    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(listOf(ayah(1, "قل", "هو"), ayah(2, "الله", "الصمد")))

    @Test fun heardWordsAdvanceOnlyInOrder() {
        val t = tracker()
        assertFalse(t.acceptHeard(0, 1))
        assertTrue(t.acceptHeard(0, 0))
        assertTrue(t.acceptHeard(0, 1))
        assertTrue(t.acceptHeard(1, 0))
    }

    /**
     * The owner's rule, restated for the case that used to contradict it: a word that matched is green the moment it
     * is heard and stays that way. A verdict that arrives later about that word adds no mark, moves no cursor, and does
     * not pull the reciter back into an ayah he has already finished.
     */
    @Test fun aFindingNeverReopensAWordHeAlreadyMatched() {
        val t = tracker()
        t.acceptHeard(0, 0); t.acceptHeard(0, 1)
        assertEquals(null, t.applyFinding(0, 1, "vowel_sub"))
        assertEquals(null, t.applyFinding(0, 0, "x"))
        val result = t.currentResult()
        assertEquals(WordStatus.MATCHED, result.evaluation.words[0].status)
        assertEquals(WordStatus.MATCHED, result.evaluation.words[1].status)
        assertEquals("the cursor stays on the ayah the take reached", 1, result.currentAyahIndex)
        assertTrue("the next ayah is still his to recite", t.acceptHeard(1, 0))
    }

    /** The barrier still reopens where it must: on a word he has not recited yet. */
    @Test fun aFindingReopensTheBarrierOnAWordHeHasNotRecited() {
        val t = tracker()
        assertTrue(t.acceptHeard(0, 0))
        val request = t.applyFinding(0, 1, "vowel_sub")
        assertNotNull(request)
        assertEquals(0, request!!.ayahIndex)
        assertEquals(1, request.localWordIndex)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, t.currentResult().evaluation.words[1].status)
    }
}

/**
 * The screen half of the promise, at the level below the screen: a take recited correctly, word by word, through the
 * on-device path, leaves nothing for the screen to mark and nothing to correct.
 */
class CorrectTakeOnDeviceLeavesNothingTest {
    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    @Test
    fun everyWordIsMatchedAndNoCorrectionIsAsked() {
        val ayahs = listOf(ayah(1, "قل", "هو", "الله", "أحد"), ayah(2, "الله", "الصمد"))
        val tracker = RecitationProgressTracker(ayahs)
        var corrections = 0
        for ((index, ayah) in ayahs.withIndex()) {
            for (word in ayah.words.indices) {
                assertTrue("word $word of ayah $index should advance", tracker.acceptHeard(index, word))
                val result = tracker.currentResult()
                if (result.correction != null) corrections++
                // The word just recited is matched, and nothing anywhere is marked wrong. Words not yet reached are
                // uncertain, which is not an accusation: red means missing or unexpected.
                assertEquals(WordStatus.MATCHED, result.evaluation.words[word].status)
                assertTrue(
                    "a correct word must never be marked red",
                    result.evaluation.words.none { it.status == WordStatus.MISSING || it.status == WordStatus.EXTRA_OR_UNEXPECTED },
                )
                assertTrue("a correct take records no corrected errors", result.correctedErrors.isEmpty())
            }
        }
        assertEquals(0, corrections)
    }
}
