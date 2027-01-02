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
 * Starting again after a correction: from the word he stopped at, or from any word before it that he already recited
 * correctly. Never past the word he reached, and the words before the anchor stay matched rather than turning missing.
 */
class ResumeFromPositionTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(listOf(ayah(1, "قل", "هو", "الله", "أحد", "الصمد")))

    private fun status(t: RecitationProgressTracker, word: Int) = t.currentResult().evaluation.words[word].status

    @Test
    fun heMayStartFromTheMiddleOfWhatHeAlreadyRecited() {
        val t = tracker()
        for (word in 0 until 4) t.acceptHeard(0, word)
        t.resumeFrom(0, 2)
        assertTrue("resume at the anchor", t.acceptHeard(0, 2))
        assertTrue("and carry on", t.acceptHeard(0, 3))
        assertEquals(WordStatus.MATCHED, status(t, 0))
        assertEquals(WordStatus.MATCHED, status(t, 1))
    }

    @Test
    fun heMayStartFromTheErrorWordItself() {
        val t = tracker()
        for (word in 0 until 3) t.acceptHeard(0, word)
        t.applyFinding(0, 2, "خطأ", alwaysShow = true)
        t.resumeFrom(0, 2)
        assertTrue(t.acceptHeard(0, 2))
        assertEquals(WordStatus.MATCHED, status(t, 0))
        assertEquals(WordStatus.MATCHED, status(t, 1))
    }

    @Test
    fun heMayStartEarlierThanTheAnchor() {
        val t = tracker()
        for (word in 0 until 4) t.acceptHeard(0, word)
        t.resumeFrom(0, 3)
        assertTrue("from the ayah's start", t.acceptHeard(0, 0))
    }

    @Test
    fun jumpingPastTheWordHeReachedIsRefused() {
        val t = tracker()
        for (word in 0 until 3) t.acceptHeard(0, word)
        t.applyFinding(0, 2, "خطأ", alwaysShow = true)
        t.resumeFrom(0, 2)
        assertFalse("a word he has not reached", t.acceptHeard(0, 4))
    }
}
