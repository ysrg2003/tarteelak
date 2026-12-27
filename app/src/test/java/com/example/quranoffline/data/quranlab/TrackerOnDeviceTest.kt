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

    @Test fun findingNeverMovesTheReciterForward() {
        val t = tracker()
        t.applyFinding(0, 1, "")
        assertFalse(t.acceptHeard(0, 1))
        assertTrue(t.acceptHeard(0, 0))
    }

    @Test fun findingReopensTheBarrierOnThePreviousAyah() {
        val t = tracker()
        t.acceptHeard(0, 0); t.acceptHeard(0, 1)
        assertNotNull(t.applyFinding(0, 1, "vowel_sub"))
        assertFalse(t.acceptHeard(1, 0))
        assertEquals(null, t.applyFinding(0, 0, "x"))
    }
}
